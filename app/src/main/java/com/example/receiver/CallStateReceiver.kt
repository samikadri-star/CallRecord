package com.example.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.AppDatabase
import com.example.data.CallDirection
import com.example.data.CallRecordingRepository
import com.example.data.SettingsManager
import com.example.service.CallRecorderService
import com.example.service.RecordingSessionMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallStateReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

    val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
    @Suppress("DEPRECATION")
    val phoneNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER).orEmpty()

    when (state) {
      TelephonyManager.EXTRA_STATE_RINGING -> {
        RecordingSessionMonitor.wasRingingState = true
        if (phoneNumber.isNotBlank()) {
          RecordingSessionMonitor.lastKnownIncomingNumber = phoneNumber
        }
      }
      TelephonyManager.EXTRA_STATE_OFFHOOK -> {
        val direction =
          if (RecordingSessionMonitor.wasRingingState) CallDirection.INCOMING
          else CallDirection.OUTGOING
        val numberToSave = phoneNumber.ifBlank { RecordingSessionMonitor.lastKnownIncomingNumber }

        // If already recording via CallRecorderService's active telephony observer, avoid duplicate start
        if (RecordingSessionMonitor.status.value.isRecording) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
          try {
            val appCtx = context.applicationContext
            val hasMicPermission =
              ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            val autoRecord = SettingsManager(appCtx).isAutoRecordEnabled()

            val db = AppDatabase.getInstance(appCtx)
            val repository =
              CallRecordingRepository(
                dao = db.callRecordingDao(),
                excludedContactDao = db.excludedContactDao(),
                context = appCtx,
              )
            val isExcluded =
              numberToSave.isNotBlank() && repository.isNumberExcluded(numberToSave)

            if (hasMicPermission && autoRecord && !isExcluded && !RecordingSessionMonitor.status.value.isRecording) {
              CallRecorderService.startRecording(
                context = appCtx,
                phoneNumber = numberToSave,
                direction = direction,
              )
            }
          } finally {
            pendingResult.finish()
          }
        }
      }
      TelephonyManager.EXTRA_STATE_IDLE -> {
        RecordingSessionMonitor.wasRingingState = false
        RecordingSessionMonitor.lastKnownIncomingNumber = ""
        if (RecordingSessionMonitor.status.value.isRecording) {
          CallRecorderService.stopRecording(context.applicationContext)
        }
      }
    }
  }
}
