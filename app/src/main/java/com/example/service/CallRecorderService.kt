package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.audio.Mp3AudioRecorder
import com.example.audio.RecordingTarget
import com.example.data.AppDatabase
import com.example.data.CallDirection
import com.example.data.CallRecordingEntity
import com.example.data.CallRecordingRepository
import com.example.data.SettingsManager
import com.example.data.StorageLocation
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LiveRecordingStatus(
  val isRecording: Boolean = false,
  val title: String = "",
  val callDirection: CallDirection = CallDirection.MANUAL,
  val elapsedMs: Long = 0L,
  val amplitude: Float = 0f,
)

object RecordingSessionMonitor {
  private val _status = MutableStateFlow(LiveRecordingStatus())
  val status: StateFlow<LiveRecordingStatus> = _status.asStateFlow()

  fun update(status: LiveRecordingStatus) {
    _status.value = status
  }

  fun clear() {
    _status.value = LiveRecordingStatus()
  }
}

class CallRecorderService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var recorder: Mp3AudioRecorder
  private lateinit var repository: CallRecordingRepository
  private lateinit var settingsManager: SettingsManager

  private var monitorJob: Job? = null
  private var activeTitle: String = ""
  private var activePhoneNumber: String = ""
  private var activeDirection: CallDirection = CallDirection.MANUAL
  private var isCurrentlyRecording = false

  override fun onCreate() {
    super.onCreate()
    recorder = Mp3AudioRecorder(applicationContext)
    val db = AppDatabase.getInstance(applicationContext)
    repository =
      CallRecordingRepository(
        dao = db.callRecordingDao(),
        excludedContactDao = db.excludedContactDao(),
        context = applicationContext,
      )
    settingsManager = SettingsManager(applicationContext)
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_START_RECORDING -> {
        val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()
        val directionName =
          intent.getStringExtra(EXTRA_DIRECTION) ?: CallDirection.INCOMING.storageValue
        val direction = CallDirection.fromStorage(directionName)
        if (!startForegroundWithNotification()) {
          RecordingSessionMonitor.clear()
          stopSelf()
          return START_NOT_STICKY
        }
        beginRecording(phoneNumber, direction)
      }
      ACTION_STOP_RECORDING -> {
        if (isCurrentlyRecording) {
          stopAndSaveRecording()
        } else {
          RecordingSessionMonitor.clear()
          stopSelf()
        }
      }
      else -> {
        if (!isCurrentlyRecording) {
          stopSelf()
        }
      }
    }
    return START_NOT_STICKY
  }

  private fun beginRecording(phoneNumber: String, direction: CallDirection) {
    if (isCurrentlyRecording) return

    serviceScope.launch {
      val settings = settingsManager.getCurrentSettings()
      val timeLabel = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
      val fileName = "REC_${timeLabel}.mp3"

      val fallbackDir = repository.internalRecordingsDirectory()
      val target =
        when {
          settings.storageLocation == StorageLocation.CUSTOM_FOLDER &&
            settings.customStorageUri.isNotBlank() ->
            RecordingTarget.SafTree(Uri.parse(settings.customStorageUri), fileName)
          settings.storageLocation == StorageLocation.APP_EXTERNAL ->
            RecordingTarget.LocalFile(File(repository.externalAppRecordingsDirectory(), fileName))
          else -> RecordingTarget.LocalFile(File(fallbackDir, fileName))
        }

      val title =
        when {
          phoneNumber.isNotBlank() -> phoneNumber
          direction == CallDirection.INCOMING -> "مكالمة واردة مسجلة"
          direction == CallDirection.OUTGOING -> "مكالمة صادرة مسجلة"
          else -> "تسجيل صوتي مباشر"
        }

      val started =
        recorder.start(
          target = target,
          bitrateKbps = settings.audioQuality.bitrateKbps,
          sampleRateHz = settings.sampleRate.hz,
          preferVoiceCallSource = direction != CallDirection.MANUAL,
          fallbackDir = fallbackDir,
          fallbackFileName = fileName,
        )

      if (!started) {
        RecordingSessionMonitor.clear()
        stopForegroundCompat()
        stopSelf()
        return@launch
      }

      isCurrentlyRecording = true
      activeTitle = title
      activePhoneNumber = phoneNumber
      activeDirection = direction

      monitorJob?.cancel()
      monitorJob =
        serviceScope.launch {
          launch {
            recorder.elapsedMs.collect { elapsed ->
              RecordingSessionMonitor.update(
                RecordingSessionMonitor.status.value.copy(
                  isRecording = true,
                  title = activeTitle,
                  callDirection = activeDirection,
                  elapsedMs = elapsed,
                )
              )
            }
          }
          launch {
            recorder.amplitude.collect { amp ->
              RecordingSessionMonitor.update(
                RecordingSessionMonitor.status.value.copy(
                  isRecording = true,
                  title = activeTitle,
                  callDirection = activeDirection,
                  amplitude = amp,
                )
              )
            }
          }
        }
    }
  }

  private fun stopAndSaveRecording() {
    serviceScope.launch {
      monitorJob?.cancel()
      monitorJob = null

      if (isCurrentlyRecording) {
        isCurrentlyRecording = false
        val outcome = recorder.stop()
        if (outcome != null) {
          repository.saveRecording(
            CallRecordingEntity(
              title = activeTitle,
              phoneNumber = activePhoneNumber,
              callType = activeDirection.storageValue,
              filePath = outcome.pathOrUri,
              durationMs = outcome.durationMs,
              fileSizeBytes = outcome.fileSizeBytes,
              bitrateKbps = outcome.bitrateKbps,
              sampleRateHz = outcome.sampleRateHz,
              createdAtMillis = System.currentTimeMillis(),
            )
          )
        }
      }

      RecordingSessionMonitor.clear()
      stopForegroundCompat()
      stopSelf()
    }
  }

  private fun startForegroundWithNotification(): Boolean {
    val notification = buildNotification()
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        startForeground(
          NOTIFICATION_ID,
          notification,
          ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
        )
      } else {
        startForeground(NOTIFICATION_ID, notification)
      }
      true
    } catch (_: SecurityException) {
      false
    } catch (_: IllegalStateException) {
      false
    }
  }

  private fun stopForegroundCompat() {
    stopForeground(STOP_FOREGROUND_REMOVE)
  }

  private fun buildNotification(): Notification {
    val openAppIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val pendingOpen =
      PendingIntent.getActivity(
        this,
        0,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val stopIntent =
      Intent(this, CallRecorderService::class.java).apply {
        action = ACTION_STOP_RECORDING
      }
    val pendingStop =
      PendingIntent.getService(
        this,
        1,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_call_record)
      .setContentTitle(getString(R.string.notification_recording_title))
      .setContentText(getString(R.string.notification_recording_text))
      .setOngoing(true)
      .setPriority(NotificationCompat.PRIORITY_HIGH)
      .setContentIntent(pendingOpen)
      .addAction(0, "إيقاف وحفظ", pendingStop)
      .build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.notification_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = getString(R.string.notification_channel_desc)
        }
      val manager = getSystemService(NotificationManager::class.java)
      manager?.createNotificationChannel(channel)
    }
  }

  override fun onDestroy() {
    monitorJob?.cancel()
    serviceScope.cancel()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  companion object {
    const val ACTION_START_RECORDING = "com.example.action.START_RECORDING"
    const val ACTION_STOP_RECORDING = "com.example.action.STOP_RECORDING"
    const val EXTRA_PHONE_NUMBER = "extra_phone_number"
    const val EXTRA_DIRECTION = "extra_direction"

    private const val CHANNEL_ID = "call_recorder_channel"
    private const val NOTIFICATION_ID = 4091

    fun startRecording(context: Context, phoneNumber: String, direction: CallDirection) {
      val intent =
        Intent(context, CallRecorderService::class.java).apply {
          action = ACTION_START_RECORDING
          putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
          putExtra(EXTRA_DIRECTION, direction.storageValue)
        }
      ContextCompat.startForegroundService(context, intent)
    }

    fun stopRecording(context: Context) {
      val intent =
        Intent(context, CallRecorderService::class.java).apply {
          action = ACTION_STOP_RECORDING
        }
      try {
        context.startService(intent)
      } catch (_: IllegalStateException) {
        // Service is not running and background start is disallowed
      }
    }
  }
}
