package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormattingUtils {

  fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0) {
      String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
      String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
  }

  fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
      String.format(Locale.US, "%.1f MB", kb / 1024.0)
    } else {
      String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }
  }

  fun formatDateTime(millis: Long): String {
    val formatter = SimpleDateFormat("yyyy/MM/dd  hh:mm a", Locale("ar"))
    return formatter.format(Date(millis))
  }
}
