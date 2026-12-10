package com.example.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.CallRecordingEntity
import java.io.File

object ShareUtils {
  fun shareRecording(context: Context, recording: CallRecordingEntity): Boolean {
    val uri: Uri =
      if (recording.filePath.startsWith("content://")) {
        Uri.parse(recording.filePath)
      } else {
        val file = File(recording.filePath)
        if (!file.exists()) return false
        val authority = "${context.packageName}.fileprovider"
        FileProvider.getUriForFile(context, authority, file)
      }

    val shareIntent =
      Intent(Intent.ACTION_SEND).apply {
        type = "audio/mpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, recording.title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }

    val chooser =
      Intent.createChooser(shareIntent, context.getString(R.string.share_recording_title)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(chooser)
    return true
  }
}
