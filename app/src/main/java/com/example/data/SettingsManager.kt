package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "call_recorder_settings")

enum class StorageLocation(
  val storageValue: String,
  val arabicTitle: String,
  val arabicSubtitle: String,
) {
  APP_PRIVATE(
    storageValue = "APP_PRIVATE",
    arabicTitle = "الذاكرة الداخلية الآمنة للتطبيق",
    arabicSubtitle = "مجلد خاص محمي داخل التطبيق (الافتراضي)",
  ),
  APP_EXTERNAL(
    storageValue = "APP_EXTERNAL",
    arabicTitle = "مجلد الصوتيات الخارجي للتطبيق",
    arabicSubtitle = "Android/data/.../Music/CallRecordings",
  ),
  CUSTOM_FOLDER(
    storageValue = "CUSTOM_FOLDER",
    arabicTitle = "مسار تخزين مخصص",
    arabicSubtitle = "اختر أي مجلد على جهازك أو بطاقة الذاكرة",
  );

  companion object {
    fun fromStorage(value: String?): StorageLocation =
      entries.firstOrNull { it.storageValue == value } ?: APP_PRIVATE
  }
}

enum class AudioSampleRate(
  val hz: Int,
  val arabicLabel: String,
) {
  RATE_22050(22050, "22.05 kHz (صوت مكالمات قياسي)"),
  RATE_44100(44100, "44.1 kHz (جودة CD عالية)"),
  RATE_48000(48000, "48.0 kHz (جودة استوديو)");

  companion object {
    fun fromHz(hz: Int): AudioSampleRate =
      entries.firstOrNull { it.hz == hz } ?: RATE_44100
  }
}

enum class CallAudioSourceMode(
  val storageValue: String,
  val arabicTitle: String,
  val arabicSubtitle: String,
) {
  AUTO_SMART(
    storageValue = "AUTO_SMART",
    arabicTitle = "تلقائي ذكي للطرفين (موصى به)",
    arabicSubtitle = "يجرّب خط المكالمة المباشر أولاً ثم ينتقل تلقائياً لأفضل مصدر غير صامت",
  ),
  VOICE_CALL(
    storageValue = "VOICE_CALL",
    arabicTitle = "خط المكالمة المباشر (VOICE_CALL)",
    arabicSubtitle = "يلتقط صوت المتصل والمستقبل داخلياً على الأجهزة الداعمة",
  ),
  VOICE_RECOGNITION(
    storageValue = "VOICE_RECOGNITION",
    arabicTitle = "ميكروفون عالي الحساسية (VOICE_RECOGNITION)",
    arabicSubtitle = "حساسية أعلى لصوت الطرفين بدون كتم تصفية المكالمات",
  ),
  UNPROCESSED(
    storageValue = "UNPROCESSED",
    arabicTitle = "صوت خام بدون إلغاء الصدى (UNPROCESSED)",
    arabicSubtitle = "يمنع فلتر النظام من حذف صوت الطرف الآخر عند تشغيل السماعة",
  ),
  MIC(
    storageValue = "MIC",
    arabicTitle = "الميكروفون القياسي (MIC)",
    arabicSubtitle = "تسجيل مباشر عبر ميكروفون الجهاز مع تضخيم الصوت",
  ),
  VOICE_COMMUNICATION(
    storageValue = "VOICE_COMMUNICATION",
    arabicTitle = "اتصال صوتي (VOICE_COMMUNICATION)",
    arabicSubtitle = "مناسب لمكالمات الإنترنت والتطبيقات الصوتية",
  );

  companion object {
    fun fromStorage(value: String?): CallAudioSourceMode =
      entries.firstOrNull { it.storageValue == value } ?: AUTO_SMART
  }
}

data class AppSettings(
  val autoRecordEnabled: Boolean = true,
  val audioQuality: AudioQuality = AudioQuality.HIGH_192,
  val sampleRate: AudioSampleRate = AudioSampleRate.RATE_44100,
  val callAudioSource: CallAudioSourceMode = CallAudioSourceMode.AUTO_SMART,
  val voiceBoostEnabled: Boolean = true,
  val autoSpeakerphoneEnabled: Boolean = false,
  val storageLocation: StorageLocation = StorageLocation.APP_PRIVATE,
  val customStorageUri: String = "",
  val customStorageLabel: String = "",
  val isPinLockEnabled: Boolean = false,
  val hasPinConfigured: Boolean = false,
)

class SettingsManager(private val context: Context) {

  private object Keys {
    val AUTO_RECORD_ENABLED = booleanPreferencesKey("auto_record_enabled")
    val BITRATE_KBPS = intPreferencesKey("bitrate_kbps")
    val SAMPLE_RATE_HZ = intPreferencesKey("sample_rate_hz")
    val CALL_AUDIO_SOURCE = stringPreferencesKey("call_audio_source")
    val VOICE_BOOST_ENABLED = booleanPreferencesKey("voice_boost_enabled")
    val AUTO_SPEAKERPHONE_ENABLED = booleanPreferencesKey("auto_speakerphone_enabled")
    val STORAGE_LOCATION = stringPreferencesKey("storage_location")
    val CUSTOM_STORAGE_URI = stringPreferencesKey("custom_storage_uri")
    val CUSTOM_STORAGE_LABEL = stringPreferencesKey("custom_storage_label")
    val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
    val PIN_HASH = stringPreferencesKey("pin_hash")
    val PIN_SALT = stringPreferencesKey("pin_salt")
  }

  val settingsFlow: Flow<AppSettings> =
    context.settingsDataStore.data.map { prefs ->
      AppSettings(
        autoRecordEnabled = prefs[Keys.AUTO_RECORD_ENABLED] ?: true,
        audioQuality =
          AudioQuality.fromBitrate(prefs[Keys.BITRATE_KBPS] ?: AudioQuality.HIGH_192.bitrateKbps),
        sampleRate =
          AudioSampleRate.fromHz(prefs[Keys.SAMPLE_RATE_HZ] ?: AudioSampleRate.RATE_44100.hz),
        callAudioSource = CallAudioSourceMode.fromStorage(prefs[Keys.CALL_AUDIO_SOURCE]),
        voiceBoostEnabled = prefs[Keys.VOICE_BOOST_ENABLED] ?: true,
        autoSpeakerphoneEnabled = prefs[Keys.AUTO_SPEAKERPHONE_ENABLED] ?: false,
        storageLocation = StorageLocation.fromStorage(prefs[Keys.STORAGE_LOCATION]),
        customStorageUri = prefs[Keys.CUSTOM_STORAGE_URI].orEmpty(),
        customStorageLabel = prefs[Keys.CUSTOM_STORAGE_LABEL].orEmpty(),
        isPinLockEnabled =
          (prefs[Keys.PIN_LOCK_ENABLED] ?: false) && !prefs[Keys.PIN_HASH].isNullOrEmpty(),
        hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrEmpty(),
      )
    }

  suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

  suspend fun isAutoRecordEnabled(): Boolean = settingsFlow.first().autoRecordEnabled

  suspend fun currentAudioQuality(): AudioQuality = settingsFlow.first().audioQuality

  suspend fun setAutoRecordEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.AUTO_RECORD_ENABLED] = enabled
    }
  }

  suspend fun setAudioQuality(quality: AudioQuality) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.BITRATE_KBPS] = quality.bitrateKbps
    }
  }

  suspend fun setAudioSampleRate(sampleRate: AudioSampleRate) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.SAMPLE_RATE_HZ] = sampleRate.hz
    }
  }

  suspend fun setCallAudioSource(source: CallAudioSourceMode) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.CALL_AUDIO_SOURCE] = source.storageValue
    }
  }

  suspend fun setVoiceBoostEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.VOICE_BOOST_ENABLED] = enabled
    }
  }

  suspend fun setAutoSpeakerphoneEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.AUTO_SPEAKERPHONE_ENABLED] = enabled
    }
  }

  suspend fun setStorageLocation(location: StorageLocation) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.STORAGE_LOCATION] = location.storageValue
    }
  }

  suspend fun setCustomStorage(uriString: String, displayLabel: String) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.STORAGE_LOCATION] = StorageLocation.CUSTOM_FOLDER.storageValue
      prefs[Keys.CUSTOM_STORAGE_URI] = uriString
      prefs[Keys.CUSTOM_STORAGE_LABEL] = displayLabel
    }
  }

  suspend fun setPin(pin: String) {
    val salt = PinSecurity.generateSalt()
    val hash = PinSecurity.hashPin(pin, salt)
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.PIN_SALT] = salt
      prefs[Keys.PIN_HASH] = hash
      prefs[Keys.PIN_LOCK_ENABLED] = true
    }
  }

  suspend fun disablePin() {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.PIN_LOCK_ENABLED] = false
      prefs.remove(Keys.PIN_HASH)
      prefs.remove(Keys.PIN_SALT)
    }
  }

  suspend fun verifyPin(candidate: String): Boolean {
    val prefs = context.settingsDataStore.data.first()
    val storedHash = prefs[Keys.PIN_HASH] ?: return false
    val salt = prefs[Keys.PIN_SALT] ?: return false
    return PinSecurity.verifyPin(candidate, salt, storedHash)
  }
}

object PinSecurity {
  fun generateSalt(): String {
    val bytes = ByteArray(16)
    SecureRandom().nextBytes(bytes)
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun hashPin(pin: String, salt: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
    return digest.digest(input).joinToString("") { "%02x".format(it) }
  }

  fun verifyPin(candidate: String, salt: String, expectedHash: String): Boolean {
    val candidateHash = hashPin(candidate, salt)
    return MessageDigest.isEqual(
      candidateHash.toByteArray(Charsets.UTF_8),
      expectedHash.toByteArray(Charsets.UTF_8),
    )
  }
}
