package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CallDirection(val storageValue: String, val arabicLabel: String) {
  INCOMING("INCOMING", "مكالمة واردة"),
  OUTGOING("OUTGOING", "مكالمة صادرة"),
  MANUAL("MANUAL", "تسجيل مباشر");

  companion object {
    fun fromStorage(value: String): CallDirection =
      entries.firstOrNull { it.storageValue == value } ?: INCOMING
  }
}

enum class AudioQuality(
  val bitrateKbps: Int,
  val sampleRateHz: Int,
  val arabicTitle: String,
  val subtitle: String,
) {
  STANDARD_128(128, 44100, "جودة قياسية (128 kbps)", "حجم ملف صغير ووضوح ممتاز"),
  HIGH_192(192, 44100, "جودة عالية (192 kbps)", "توازن مثالي بين النقاء والحجم"),
  ULTRA_320(320, 44100, "جودة فائقة (320 kbps)", "أعلى نقاء صوتي بصيغة MP3");

  companion object {
    fun fromBitrate(bitrate: Int): AudioQuality =
      entries.firstOrNull { it.bitrateKbps == bitrate } ?: HIGH_192
  }
}

@Entity(tableName = "call_recordings")
data class CallRecordingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val phoneNumber: String,
  val callType: String,
  val filePath: String,
  val durationMs: Long,
  val fileSizeBytes: Long,
  val bitrateKbps: Int,
  val sampleRateHz: Int,
  val createdAtMillis: Long,
  val isFavorite: Boolean = false,
  val isProtected: Boolean = false,
)
