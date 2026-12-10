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

data class AppSettings(
  val autoRecordEnabled: Boolean = true,
  val audioQuality: AudioQuality = AudioQuality.HIGH_192,
  val isPinLockEnabled: Boolean = false,
  val hasPinConfigured: Boolean = false,
)

class SettingsManager(private val context: Context) {

  private object Keys {
    val AUTO_RECORD_ENABLED = booleanPreferencesKey("auto_record_enabled")
    val BITRATE_KBPS = intPreferencesKey("bitrate_kbps")
    val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
    val PIN_HASH = stringPreferencesKey("pin_hash")
    val PIN_SALT = stringPreferencesKey("pin_salt")
  }

  val settingsFlow: Flow<AppSettings> =
    context.settingsDataStore.data.map { prefs ->
      AppSettings(
        autoRecordEnabled = prefs[Keys.AUTO_RECORD_ENABLED] ?: true,
        audioQuality = AudioQuality.fromBitrate(prefs[Keys.BITRATE_KBPS] ?: AudioQuality.HIGH_192.bitrateKbps),
        isPinLockEnabled = (prefs[Keys.PIN_LOCK_ENABLED] ?: false) && !prefs[Keys.PIN_HASH].isNullOrEmpty(),
        hasPinConfigured = !prefs[Keys.PIN_HASH].isNullOrEmpty(),
      )
    }

  suspend fun isAutoRecordEnabled(): Boolean =
    settingsFlow.first().autoRecordEnabled

  suspend fun currentAudioQuality(): AudioQuality =
    settingsFlow.first().audioQuality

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
