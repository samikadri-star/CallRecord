package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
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
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class LiveRecordingStatus(
  val isRecording: Boolean = false,
  val isMonitoringActive: Boolean = false,
  val title: String = "",
  val callDirection: CallDirection = CallDirection.MANUAL,
  val elapsedMs: Long = 0L,
  val amplitude: Float = 0f,
  val errorMessage: String? = null,
)

object RecordingSessionMonitor {
  private val _status = MutableStateFlow(LiveRecordingStatus())
  val status: StateFlow<LiveRecordingStatus> = _status.asStateFlow()

  @Volatile var lastKnownIncomingNumber: String = ""
  @Volatile var wasRingingState: Boolean = false

  fun update(status: LiveRecordingStatus) {
    _status.value = status
  }

  fun clearRecordingOnly(keepMonitoring: Boolean = _status.value.isMonitoringActive, error: String? = null) {
    _status.value = LiveRecordingStatus(
      isRecording = false,
      isMonitoringActive = keepMonitoring,
      errorMessage = error,
    )
  }

  fun clearError() {
    _status.value = _status.value.copy(errorMessage = null)
  }
}

class CallRecorderService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val recordingMutex = Mutex()

  private lateinit var recorder: Mp3AudioRecorder
  private lateinit var repository: CallRecordingRepository
  private lateinit var settingsManager: SettingsManager

  private var monitorJob: Job? = null
  private var activeTitle: String = ""
  private var activePhoneNumber: String = ""
  private var activeDirection: CallDirection = CallDirection.MANUAL
  @Volatile private var isCurrentlyRecording = false
  @Volatile private var isMonitoringActive = false

  private var savedPreviousSpeakerState: Boolean? = null
  private var telephonyManager: TelephonyManager? = null
  private var telephonyCallbackApi31: Any? = null
  @Suppress("DEPRECATION")
  private var legacyPhoneListener: PhoneStateListener? = null
  @Volatile private var lastObservedCallState: Int = TelephonyManager.CALL_STATE_IDLE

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
    createNotificationChannels()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_START_MONITORING -> {
        isMonitoringActive = true
        if (!isCurrentlyRecording) {
          if (!startForegroundSafe(buildStandbyNotification())) {
            isMonitoringActive = false
            RecordingSessionMonitor.clearRecordingOnly(keepMonitoring = false)
            stopSelf()
            return START_NOT_STICKY
          }
          RecordingSessionMonitor.update(
            RecordingSessionMonitor.status.value.copy(isMonitoringActive = true)
          )
        }
        registerCallStateObserverIfNeeded()
        return START_STICKY
      }

      ACTION_STOP_MONITORING -> {
        isMonitoringActive = false
        unregisterCallStateObserver()
        if (!isCurrentlyRecording) {
          RecordingSessionMonitor.clearRecordingOnly(keepMonitoring = false)
          stopForegroundCompat()
          stopSelf()
        } else {
          RecordingSessionMonitor.update(
            RecordingSessionMonitor.status.value.copy(isMonitoringActive = false)
          )
        }
        return START_NOT_STICKY
      }

      ACTION_PAUSE_MONITORING_FROM_NOTIFICATION -> {
        isMonitoringActive = false
        unregisterCallStateObserver()
        serviceScope.launch {
          settingsManager.setAutoRecordEnabled(false)
          if (isCurrentlyRecording) {
            stopAndSaveRecordingInternal()
          }
          RecordingSessionMonitor.clearRecordingOnly(keepMonitoring = false)
          stopForegroundCompat()
          stopSelf()
        }
        return START_NOT_STICKY
      }

      ACTION_START_RECORDING -> {
        val phoneNumber = intent.getStringExtra(EXTRA_PHONE_NUMBER).orEmpty()
        val directionName =
          intent.getStringExtra(EXTRA_DIRECTION) ?: CallDirection.INCOMING.storageValue
        val direction = CallDirection.fromStorage(directionName)
        if (!startForegroundSafe(buildRecordingNotification())) {
          RecordingSessionMonitor.clearRecordingOnly(
            keepMonitoring = isMonitoringActive,
            error = "تعذر بدء خدمة التسجيل بالخلفية — يرجى تفعيل وضع المراقبة من التطبيق",
          )
          if (!isMonitoringActive) {
            stopSelf()
          }
          return if (isMonitoringActive) START_STICKY else START_NOT_STICKY
        }
        beginRecording(phoneNumber, direction)
        return if (isMonitoringActive) START_STICKY else START_NOT_STICKY
      }

      ACTION_STOP_RECORDING -> {
        serviceScope.launch {
          recordingMutex.withLock {
            if (isCurrentlyRecording) {
              stopAndSaveRecordingInternal()
            }
          }
          if (isMonitoringActive) {
            startForegroundSafe(buildStandbyNotification())
          } else {
            RecordingSessionMonitor.clearRecordingOnly(keepMonitoring = false)
            stopForegroundCompat()
            stopSelf()
          }
        }
        return if (isMonitoringActive) START_STICKY else START_NOT_STICKY
      }

      else -> {
        // Service restarted by START_STICKY after system kill
        serviceScope.launch {
          val settings = settingsManager.getCurrentSettings()
          val hasMic =
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.RECORD_AUDIO) ==
              PackageManager.PERMISSION_GRANTED
          val hasPhone =
            ContextCompat.checkSelfPermission(
              applicationContext,
              Manifest.permission.READ_PHONE_STATE,
            ) == PackageManager.PERMISSION_GRANTED
          if (settings.autoRecordEnabled && hasMic && hasPhone) {
            isMonitoringActive = true
            if (startForegroundSafe(buildStandbyNotification())) {
              registerCallStateObserverIfNeeded()
              RecordingSessionMonitor.update(
                RecordingSessionMonitor.status.value.copy(isMonitoringActive = true)
              )
            } else {
              isMonitoringActive = false
              stopSelf()
            }
          } else {
            stopSelf()
          }
        }
        return START_STICKY
      }
    }
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    super.onTaskRemoved(rootIntent)
    if (isMonitoringActive) {
      val restartIntent =
        Intent(applicationContext, CallRecorderService::class.java).apply {
          action = ACTION_START_MONITORING
        }
      try {
        ContextCompat.startForegroundService(applicationContext, restartIntent)
      } catch (_: Exception) {
      }
    }
  }

  private fun registerCallStateObserverIfNeeded() {
    val hasPhonePermission =
      ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasPhonePermission) return
    val tm =
      telephonyManager
        ?: (getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager).also {
          telephonyManager = it
        }
        ?: return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      if (telephonyCallbackApi31 != null) return
      val callback =
        object : TelephonyCallback(), TelephonyCallback.CallStateListener {
          override fun onCallStateChanged(state: Int) {
            handleCallStateTransition(state)
          }
        }
      try {
        tm.registerTelephonyCallback(mainExecutor, callback)
        telephonyCallbackApi31 = callback
      } catch (_: SecurityException) {
      }
    } else {
      if (legacyPhoneListener != null) return
      @Suppress("DEPRECATION")
      val listener =
        object : PhoneStateListener() {
          @Deprecated("Deprecated in Java")
          override fun onCallStateChanged(state: Int, phoneNumber: String?) {
            if (!phoneNumber.isNullOrBlank()) {
              RecordingSessionMonitor.lastKnownIncomingNumber = phoneNumber
            }
            handleCallStateTransition(state)
          }
        }
      try {
        @Suppress("DEPRECATION")
        tm.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        legacyPhoneListener = listener
      } catch (_: SecurityException) {
      }
    }
  }

  private fun unregisterCallStateObserver() {
    val tm = telephonyManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val cb = telephonyCallbackApi31 as? TelephonyCallback
      if (cb != null) {
        try {
          tm.unregisterTelephonyCallback(cb)
        } catch (_: Exception) {
        }
      }
      telephonyCallbackApi31 = null
    } else {
      @Suppress("DEPRECATION")
      val listener = legacyPhoneListener
      if (listener != null) {
        try {
          @Suppress("DEPRECATION")
          tm.listen(listener, PhoneStateListener.LISTEN_NONE)
        } catch (_: Exception) {
        }
      }
      legacyPhoneListener = null
    }
  }

  private fun handleCallStateTransition(state: Int) {
    val previousState = lastObservedCallState
    lastObservedCallState = state

    when (state) {
      TelephonyManager.CALL_STATE_RINGING -> {
        RecordingSessionMonitor.wasRingingState = true
      }
      TelephonyManager.CALL_STATE_OFFHOOK -> {
        val direction =
          if (RecordingSessionMonitor.wasRingingState) CallDirection.INCOMING
          else CallDirection.OUTGOING
        val phoneNumber = RecordingSessionMonitor.lastKnownIncomingNumber
        serviceScope.launch {
          val settings = settingsManager.getCurrentSettings()
          val hasMic =
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.RECORD_AUDIO) ==
              PackageManager.PERMISSION_GRANTED
          val excluded =
            phoneNumber.isNotBlank() && repository.isNumberExcluded(phoneNumber)
          if (settings.autoRecordEnabled && hasMic && !excluded && !isCurrentlyRecording) {
            startForegroundSafe(buildRecordingNotification())
            beginRecording(phoneNumber, direction)
          }
        }
      }
      TelephonyManager.CALL_STATE_IDLE -> {
        RecordingSessionMonitor.wasRingingState = false
        RecordingSessionMonitor.lastKnownIncomingNumber = ""
        if (previousState == TelephonyManager.CALL_STATE_IDLE) {
          return
        }
        serviceScope.launch {
          recordingMutex.withLock {
            if (isCurrentlyRecording && activeDirection != CallDirection.MANUAL) {
              stopAndSaveRecordingInternal()
            }
          }
          if (!isCurrentlyRecording) {
            if (isMonitoringActive) {
              startForegroundSafe(buildStandbyNotification())
            } else {
              RecordingSessionMonitor.clearRecordingOnly(keepMonitoring = false)
              stopForegroundCompat()
              stopSelf()
            }
          }
        }
      }
    }
  }

  private fun beginRecording(phoneNumber: String, direction: CallDirection) {
    serviceScope.launch {
      if (direction != CallDirection.MANUAL) {
        kotlinx.coroutines.delay(350L)
      }
      recordingMutex.withLock {
        if (isCurrentlyRecording) return@withLock
        if (direction != CallDirection.MANUAL && lastObservedCallState == TelephonyManager.CALL_STATE_IDLE) {
          if (isMonitoringActive) {
            startForegroundSafe(buildStandbyNotification())
          } else {
            stopForegroundCompat()
            stopSelf()
          }
          return@withLock
        }

        val settings = settingsManager.getCurrentSettings()
        val now = Date()
        val timeLabel = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(now)
        val clockLabel = SimpleDateFormat("HH:mm:ss", Locale.US).format(now)
        val seq = fileSequence.incrementAndGet()
        val fileName = "REC_${timeLabel}_${seq}.mp3"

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
            direction == CallDirection.INCOMING -> "مكالمة واردة • $clockLabel"
            direction == CallDirection.OUTGOING -> "مكالمة صادرة • $clockLabel"
            else -> "تسجيل صوتي مباشر • $clockLabel"
          }

        if (settings.autoSpeakerphoneEnabled && direction != CallDirection.MANUAL) {
          applySpeakerphoneRouting(enable = true)
        }

        val started =
          recorder.start(
            target = target,
            bitrateKbps = settings.audioQuality.bitrateKbps,
            sampleRateHz = settings.sampleRate.hz,
            preferVoiceCallSource = direction != CallDirection.MANUAL,
            callAudioSourceMode = settings.callAudioSource,
            voiceBoostEnabled = settings.voiceBoostEnabled,
            fallbackDir = fallbackDir,
            fallbackFileName = fileName,
          )

        if (!started) {
          restoreSpeakerphoneRouting()
          RecordingSessionMonitor.clearRecordingOnly(
            keepMonitoring = isMonitoringActive,
            error = "تعذر تشغيل الميكروفون للتسجيل، تأكد من الصلاحيات",
          )
          if (isMonitoringActive) {
            startForegroundSafe(buildStandbyNotification())
          } else {
            stopForegroundCompat()
            stopSelf()
          }
          return@withLock
        }

        isCurrentlyRecording = true
        activeTitle = title
        activePhoneNumber = phoneNumber
        activeDirection = direction

        RecordingSessionMonitor.update(
          LiveRecordingStatus(
            isRecording = true,
            isMonitoringActive = isMonitoringActive,
            title = activeTitle,
            callDirection = activeDirection,
            elapsedMs = 0L,
            amplitude = 0f,
          )
        )

        monitorJob?.cancel()
        monitorJob =
          serviceScope.launch {
            launch {
              recorder.elapsedMs.collect { elapsed ->
                RecordingSessionMonitor.update(
                  RecordingSessionMonitor.status.value.copy(
                    isRecording = true,
                    isMonitoringActive = isMonitoringActive,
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
                    isMonitoringActive = isMonitoringActive,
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
  }

  private suspend fun stopAndSaveRecordingInternal() {
    monitorJob?.cancel()
    monitorJob = null

    if (isCurrentlyRecording) {
      isCurrentlyRecording = false
      val outcome = recorder.stop()
      restoreSpeakerphoneRouting()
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

    RecordingSessionMonitor.clearRecordingOnly(keepMonitoring = isMonitoringActive)
  }

  private fun applySpeakerphoneRouting(enable: Boolean) {
    try {
      val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (enable) {
          val wasSpeaker =
            audioManager.communicationDevice?.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
          savedPreviousSpeakerState = wasSpeaker
          val speakerDevice =
            audioManager.availableCommunicationDevices.firstOrNull {
              it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            }
          if (speakerDevice != null) {
            audioManager.setCommunicationDevice(speakerDevice)
          }
        }
      } else {
        @Suppress("DEPRECATION")
        if (enable) {
          savedPreviousSpeakerState = audioManager.isSpeakerphoneOn
          audioManager.isSpeakerphoneOn = true
        }
      }
    } catch (_: Exception) {
    }
  }

  private fun restoreSpeakerphoneRouting() {
    val previous = savedPreviousSpeakerState ?: return
    savedPreviousSpeakerState = null
    try {
      val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (!previous) {
          audioManager.clearCommunicationDevice()
        }
      } else {
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = previous
      }
    } catch (_: Exception) {
    }
  }

  private fun startForegroundSafe(notification: Notification): Boolean {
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

  private fun buildRecordingNotification(): Notification {
    val pendingOpen = createOpenAppPendingIntent()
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

  private fun buildStandbyNotification(): Notification {
    val pendingOpen = createOpenAppPendingIntent()
    val pauseIntent =
      Intent(this, CallRecorderService::class.java).apply {
        action = ACTION_PAUSE_MONITORING_FROM_NOTIFICATION
      }
    val pendingPause =
      PendingIntent.getService(
        this,
        2,
        pauseIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_MONITOR_ID)
      .setSmallIcon(R.drawable.ic_stat_call_record)
      .setContentTitle(getString(R.string.notification_standby_title))
      .setContentText(getString(R.string.notification_standby_text))
      .setOngoing(true)
      .setSilent(true)
      .setPriority(NotificationCompat.PRIORITY_MIN)
      .setContentIntent(pendingOpen)
      .addAction(0, "إيقاف المراقبة", pendingPause)
      .build()
  }

  private fun createOpenAppPendingIntent(): PendingIntent {
    val openAppIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    return PendingIntent.getActivity(
      this,
      0,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }

  private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      val recordingChannel =
        NotificationChannel(
          CHANNEL_ID,
          getString(R.string.notification_channel_name),
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = getString(R.string.notification_channel_desc)
        }
      val monitorChannel =
        NotificationChannel(
          CHANNEL_MONITOR_ID,
          getString(R.string.notification_monitor_channel_name),
          NotificationManager.IMPORTANCE_MIN,
        ).apply {
          description = getString(R.string.notification_monitor_channel_desc)
          setShowBadge(false)
        }
      manager.createNotificationChannel(recordingChannel)
      manager.createNotificationChannel(monitorChannel)
    }
  }

  override fun onDestroy() {
    restoreSpeakerphoneRouting()
    unregisterCallStateObserver()
    monitorJob?.cancel()
    serviceScope.cancel()
    RecordingSessionMonitor.clearRecordingOnly(keepMonitoring = false)
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null

  companion object {
    const val ACTION_START_RECORDING = "com.example.action.START_RECORDING"
    const val ACTION_STOP_RECORDING = "com.example.action.STOP_RECORDING"
    const val ACTION_START_MONITORING = "com.example.action.START_MONITORING"
    const val ACTION_STOP_MONITORING = "com.example.action.STOP_MONITORING"
    const val ACTION_PAUSE_MONITORING_FROM_NOTIFICATION =
      "com.example.action.PAUSE_MONITORING_FROM_NOTIFICATION"
    const val EXTRA_PHONE_NUMBER = "extra_phone_number"
    const val EXTRA_DIRECTION = "extra_direction"

    private const val CHANNEL_ID = "call_recorder_channel"
    private const val CHANNEL_MONITOR_ID = "call_recorder_monitor_channel"
    private const val NOTIFICATION_ID = 4091
    private val fileSequence = AtomicInteger(0)

    fun startMonitoring(context: Context) {
      val intent =
        Intent(context, CallRecorderService::class.java).apply {
          action = ACTION_START_MONITORING
        }
      try {
        ContextCompat.startForegroundService(context, intent)
      } catch (_: Exception) {
      }
    }

    fun stopMonitoring(context: Context) {
      val intent =
        Intent(context, CallRecorderService::class.java).apply {
          action = ACTION_STOP_MONITORING
        }
      try {
        context.startService(intent)
      } catch (_: Exception) {
      }
    }

    fun startRecording(context: Context, phoneNumber: String, direction: CallDirection) {
      val intent =
        Intent(context, CallRecorderService::class.java).apply {
          action = ACTION_START_RECORDING
          putExtra(EXTRA_PHONE_NUMBER, phoneNumber)
          putExtra(EXTRA_DIRECTION, direction.storageValue)
        }
      try {
        ContextCompat.startForegroundService(context, intent)
      } catch (_: Exception) {
      }
    }

    fun stopRecording(context: Context) {
      val intent =
        Intent(context, CallRecorderService::class.java).apply {
          action = ACTION_STOP_RECORDING
        }
      try {
        context.startService(intent)
      } catch (_: Exception) {
      }
    }
  }
}
