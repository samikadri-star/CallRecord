package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.example.data.AudioQuality
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RecordingOutcome(
  val file: File,
  val durationMs: Long,
  val fileSizeBytes: Long,
  val bitrateKbps: Int,
  val sampleRateHz: Int,
)

class Mp3AudioRecorder(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private var recordingJob: Job? = null
  private var audioRecord: AudioRecord? = null

  @Volatile private var isRecordingFlag = false
  private var currentFile: File? = null
  private var startTimeMillis: Long = 0L
  private var activeQuality: AudioQuality = AudioQuality.HIGH_192

  private val _amplitude = MutableStateFlow(0f)
  val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

  private val _elapsedMs = MutableStateFlow(0L)
  val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

  fun start(outputFile: File, quality: AudioQuality, preferVoiceCallSource: Boolean): Boolean {
    if (isRecordingFlag) return false
    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      return false
    }

    val sampleRate = quality.sampleRateHz
    val minBufferBytes =
      AudioRecord.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    if (minBufferBytes <= 0) return false

    val bufferSizeBytes = maxOf(minBufferBytes * 2, sampleRate / 5 * 2)
    val sources =
      if (preferVoiceCallSource) {
        listOf(
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
          MediaRecorder.AudioSource.VOICE_RECOGNITION,
          MediaRecorder.AudioSource.MIC,
        )
      } else {
        listOf(MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.DEFAULT)
      }

    var initializedRecord: AudioRecord? = null
    for (source in sources) {
      try {
        val candidate =
          AudioRecord(
            source,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSizeBytes,
          )
        if (candidate.state == AudioRecord.STATE_INITIALIZED) {
          initializedRecord = candidate
          break
        } else {
          candidate.release()
        }
      } catch (_: SecurityException) {
        return false
      } catch (_: IllegalArgumentException) {
        // Try next audio source
      }
    }

    val recorder = initializedRecord ?: return false
    audioRecord = recorder
    currentFile = outputFile
    activeQuality = quality
    startTimeMillis = System.currentTimeMillis()
    _elapsedMs.value = 0L
    _amplitude.value = 0f
    isRecordingFlag = true

    try {
      recorder.startRecording()
    } catch (_: IllegalStateException) {
      cleanupRecorder()
      isRecordingFlag = false
      return false
    }

    recordingJob =
      scope.launch {
        encodeLoop(
          recorder = recorder,
          outputFile = outputFile,
          quality = quality,
          bufferSizeShorts = bufferSizeBytes / 2,
        )
      }
    return true
  }

  private fun encodeLoop(
    recorder: AudioRecord,
    outputFile: File,
    quality: AudioQuality,
    bufferSizeShorts: Int,
  ) {
    val encoder =
      Jump3rMp3Encoder(
        sampleRateHz = quality.sampleRateHz,
        bitrateKbps = quality.bitrateKbps,
      )

    val pcmShorts = ShortArray(bufferSizeShorts)
    val pcmInts = IntArray(bufferSizeShorts)
    val mp3Buffer = ByteArray((1.25 * bufferSizeShorts + 7200).toInt())

    outputFile.parentFile?.mkdirs()

    FileOutputStream(outputFile).use { fos ->
      while (isRecordingFlag && scope.isActive) {
        val readCount = recorder.read(pcmShorts, 0, pcmShorts.size)
        if (readCount > 0) {
          updateAmplitudeAndTime(pcmShorts, readCount)
          val encodedBytes = encoder.encodeMonoPcm16(pcmShorts, readCount, pcmInts, mp3Buffer)
          if (encodedBytes > 0) {
            fos.write(mp3Buffer, 0, encodedBytes)
          }
        }
      }
      val flushedBytes = encoder.flush(mp3Buffer)
      if (flushedBytes > 0) {
        fos.write(mp3Buffer, 0, flushedBytes)
      }
      fos.flush()
    }

    encoder.close()
  }

  private fun updateAmplitudeAndTime(samples: ShortArray, count: Int) {
    var sumSquares = 0.0
    for (i in 0 until count) {
      val s = samples[i].toDouble()
      sumSquares += s * s
    }
    val rms = sqrt(sumSquares / count.coerceAtLeast(1))
    val normalized = (rms / 12000.0).toFloat().coerceIn(0f, 1f)
    _amplitude.value = normalized
    _elapsedMs.value = (System.currentTimeMillis() - startTimeMillis).coerceAtLeast(0L)
  }

  suspend fun stop(): RecordingOutcome? {
    if (!isRecordingFlag) return null
    isRecordingFlag = false
    try {
      audioRecord?.stop()
    } catch (_: IllegalStateException) {
      // Ignore if already stopped
    }
    recordingJob?.join()
    recordingJob = null
    cleanupRecorder()

    val file = currentFile
    val duration = (System.currentTimeMillis() - startTimeMillis).coerceAtLeast(500L)
    _amplitude.value = 0f
    _elapsedMs.value = 0L

    if (file == null || !file.exists() || file.length() == 0L) {
      return null
    }
    return RecordingOutcome(
      file = file,
      durationMs = duration,
      fileSizeBytes = file.length(),
      bitrateKbps = activeQuality.bitrateKbps,
      sampleRateHz = activeQuality.sampleRateHz,
    )
  }

  private fun cleanupRecorder() {
    try {
      audioRecord?.release()
    } catch (_: Exception) {
      // Ignore cleanup errors
    }
    audioRecord = null
  }
}
