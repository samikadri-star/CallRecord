package com.example

import com.example.audio.Jump3rMp3Encoder
import com.example.data.AppSettings
import com.example.data.AudioSampleRate
import com.example.data.CallAudioSourceMode
import com.example.data.ExcludedContactEntity
import com.example.data.PhoneNumberUtils
import com.example.data.PinSecurity
import com.example.data.StorageLocation
import com.example.ui.util.FormattingUtils
import java.io.ByteArrayOutputStream
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun pinSecurity_hashesAndVerifiesCorrectly() {
    val salt = PinSecurity.generateSalt()
    val hash = PinSecurity.hashPin("2580", salt)

    assertTrue(PinSecurity.verifyPin("2580", salt, hash))
    assertFalse(PinSecurity.verifyPin("1234", salt, hash))
    assertFalse(PinSecurity.verifyPin("2580", "different_salt", hash))
  }

  @Test
  fun formattingUtils_formatsDurationAndFileSize() {
    assertEquals("00:05", FormattingUtils.formatDuration(5_000L))
    assertEquals("02:15", FormattingUtils.formatDuration(135_000L))
    assertEquals("01:01:05", FormattingUtils.formatDuration(3_665_000L))
    assertEquals("512 KB", FormattingUtils.formatFileSize(512L * 1024L))
    assertEquals("1.5 MB", FormattingUtils.formatFileSize(1_572_864L))
  }

  @Test
  fun phoneNumberUtils_matchesExcludedNumbersAcrossFormats() {
    val excluded =
      listOf(
        ExcludedContactEntity(
          id = 1L,
          displayName = "سامي القادري",
          phoneNumber = "+967 777-484-160",
          normalizedDigits = PhoneNumberUtils.normalizeDigits("+967 777-484-160"),
        )
      )

    assertTrue(PhoneNumberUtils.matchesExcluded("777484160", excluded))
    assertTrue(PhoneNumberUtils.matchesExcluded("00967777484160", excluded))
    assertFalse(PhoneNumberUtils.matchesExcluded("771234567", excluded))
    assertFalse(PhoneNumberUtils.matchesExcluded("", excluded))
  }

  @Test
  fun advancedSettingsEnums_resolveDefaultsSafely() {
    assertEquals(AudioSampleRate.RATE_48000, AudioSampleRate.fromHz(48000))
    assertEquals(AudioSampleRate.RATE_44100, AudioSampleRate.fromHz(99999))
    assertEquals(StorageLocation.CUSTOM_FOLDER, StorageLocation.fromStorage("CUSTOM_FOLDER"))
    assertEquals(StorageLocation.APP_PRIVATE, StorageLocation.fromStorage(null))
    assertEquals(CallAudioSourceMode.VOICE_CALL, CallAudioSourceMode.fromStorage("VOICE_CALL"))
    assertEquals(CallAudioSourceMode.UNPROCESSED, CallAudioSourceMode.fromStorage("UNPROCESSED"))
    assertEquals(CallAudioSourceMode.AUTO_SMART, CallAudioSourceMode.fromStorage("UNKNOWN"))

    val defaults = AppSettings()
    assertEquals(CallAudioSourceMode.AUTO_SMART, defaults.callAudioSource)
    assertTrue(defaults.voiceBoostEnabled)
    assertFalse(defaults.autoSpeakerphoneEnabled)
  }

  @Test
  fun jump3rMp3Encoder_producesValidMp3Frames() {
    val sampleRate = 44100
    val samples = 4410
    val pcmShorts = ShortArray(samples) { i ->
      (sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0).toInt().toShort()
    }
    val pcmIntsScratch = IntArray(samples)
    val mp3Buffer = ByteArray((1.25 * samples + 7200).toInt())

    val encoder = Jump3rMp3Encoder(sampleRateHz = sampleRate, bitrateKbps = 192)
    val out = ByteArrayOutputStream()

    val encoded = encoder.encodeMonoPcm16(pcmShorts, samples, pcmIntsScratch, mp3Buffer)
    assertTrue("Expected non-negative encoded bytes", encoded >= 0)
    if (encoded > 0) out.write(mp3Buffer, 0, encoded)

    val flushed = encoder.flush(mp3Buffer)
    if (flushed > 0) out.write(mp3Buffer, 0, flushed)
    encoder.close()

    val bytes = out.toByteArray()
    assertTrue("Expected MP3 output bytes", bytes.size > 100)
    val b0 = bytes[0].toInt() and 0xFF
    val b1 = bytes[1].toInt() and 0xFF
    assertEquals(0xFF, b0)
    assertEquals(0xE0, b1 and 0xE0)
  }
}
