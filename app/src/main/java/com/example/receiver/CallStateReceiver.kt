package com.example.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.data.CallDirection
import com.example.data.SettingsManager
import com.example.service.CallRecorderService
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
        wasRinging = true
        if (phoneNumber.isNotBlank()) {
          lastPhoneNumber = phoneNumber
        }
      }
      TelephonyManager.EXTRA_STATE_OFFHOOK -> {
        val direction =
          if (wasRinging) CallDirection.INCOMING else CallDirection.OUTGOING
        val numberToSave =
          phoneNumber.ifBlank { lastPhoneNumber }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
          try {
            val hasMicPermission =
              ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            val autoRecord = SettingsManager(context.applicationContext).isAutoRecordEnabled()
            if (hasMicPermission && autoRecord) {
              CallRecorderService.startRecording(
                context = context.applicationContext,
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
        wasRinging = false
        lastPhoneNumber = ""
        CallRecorderService.stopRecording(context.applicationContext)
      }
    }
  }

  companion object {
    @Volatile private var wasRinging = false
    @Volatile private var lastPhoneNumber = ""
  }
}
