package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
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

sealed interface RecordingTarget {
  data class LocalFile(val file: File) : RecordingTarget
  data class SafTree(val treeUri: Uri, val fileName: String) : RecordingTarget
}

data class RecordingOutcome(
  val pathOrUri: String,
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
  private var resolvedPathOrUri: String? = null
  private var resolvedFileSizeBytes: Long = 0L
  private var startTimeMillis: Long = 0L
  private var activeBitrateKbps: Int = 192
  private var activeSampleRateHz: Int = 44100

  private val _amplitude = MutableStateFlow(0f)
  val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

  private val _elapsedMs = MutableStateFlow(0L)
  val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

  fun start(
    target: RecordingTarget,
    bitrateKbps: Int,
    sampleRateHz: Int,
    preferVoiceCallSource: Boolean,
    fallbackDir: File,
    fallbackFileName: String,
  ): Boolean {
    if (isRecordingFlag) return false
    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      return false
    }

    val minBufferBytes =
      AudioRecord.getMinBufferSize(
        sampleRateHz,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    if (minBufferBytes <= 0) return false

    val bufferSizeBytes = maxOf(minBufferBytes * 2, sampleRateHz / 5 * 2)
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
            sampleRateHz,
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
    val openedOutput = openTargetOutput(target, fallbackDir, fallbackFileName)
    if (openedOutput == null) {
      recorder.release()
      return false
    }

    audioRecord = recorder
    resolvedPathOrUri = openedOutput.first
    resolvedFileSizeBytes = 0L
    activeBitrateKbps = bitrateKbps
    activeSampleRateHz = sampleRateHz
    startTimeMillis = System.currentTimeMillis()
    _elapsedMs.value = 0L
    _amplitude.value = 0f
    isRecordingFlag = true

    try {
      recorder.startRecording()
    } catch (_: IllegalStateException) {
      try {
        openedOutput.second.close()
      } catch (_: Exception) {
      }
      cleanupRecorder()
      isRecordingFlag = false
      return false
    }

    recordingJob =
      scope.launch {
        encodeLoop(
          recorder = recorder,
          outputStream = openedOutput.second,
          bitrateKbps = bitrateKbps,
          sampleRateHz = sampleRateHz,
          bufferSizeShorts = bufferSizeBytes / 2,
        )
      }
    return true
  }

  private fun openTargetOutput(
    target: RecordingTarget,
    fallbackDir: File,
    fallbackFileName: String,
  ): Pair<String, OutputStream>? {
    if (target is RecordingTarget.SafTree) {
      try {
        val treeDocId = DocumentsContract.getTreeDocumentId(target.treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(target.treeUri, treeDocId)
        val createdUri =
          DocumentsContract.createDocument(
            context.contentResolver,
            parentDocUri,
            "audio/mpeg",
            target.fileName,
          )
        if (createdUri != null) {
          val stream = context.contentResolver.openOutputStream(createdUri)
          if (stream != null) {
            return createdUri.toString() to stream
          }
        }
      } catch (_: Exception) {
        // Fall back to internal app directory if SAF folder permission is unavailable
      }
    }

    val localFile =
      if (target is RecordingTarget.LocalFile) target.file
      else File(fallbackDir, fallbackFileName)
    localFile.parentFile?.mkdirs()
    return localFile.absolutePath to FileOutputStream(localFile)
  }

  private fun encodeLoop(
    recorder: AudioRecord,
    outputStream: OutputStream,
    bitrateKbps: Int,
    sampleRateHz: Int,
    bufferSizeShorts: Int,
  ) {
    val encoder =
      Jump3rMp3Encoder(
        sampleRateHz = sampleRateHz,
        bitrateKbps = bitrateKbps,
      )

    val pcmShorts = ShortArray(bufferSizeShorts)
    val pcmInts = IntArray(bufferSizeShorts)
    val mp3Buffer = ByteArray((1.25 * bufferSizeShorts + 7200).toInt())
    var bytesWrittenTotal = 0L

    outputStream.use { os ->
      while (isRecordingFlag && scope.isActive) {
        val readCount = recorder.read(pcmShorts, 0, pcmShorts.size)
        if (readCount > 0) {
          updateAmplitudeAndTime(pcmShorts, readCount)
          val encodedBytes = encoder.encodeMonoPcm16(pcmShorts, readCount, pcmInts, mp3Buffer)
          if (encodedBytes > 0) {
            os.write(mp3Buffer, 0, encodedBytes)
            bytesWrittenTotal += encodedBytes
          }
        }
      }
      val flushedBytes = encoder.flush(mp3Buffer)
      if (flushedBytes > 0) {
        os.write(mp3Buffer, 0, flushedBytes)
        bytesWrittenTotal += flushedBytes
      }
      os.flush()
    }

    resolvedFileSizeBytes = bytesWrittenTotal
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

    val pathOrUri = resolvedPathOrUri
    val duration = (System.currentTimeMillis() - startTimeMillis).coerceAtLeast(500L)
    _amplitude.value = 0f
    _elapsedMs.value = 0L

    if (pathOrUri.isNullOrBlank() || resolvedFileSizeBytes <= 0L) {
      return null
    }
    val finalSize =
      if (!pathOrUri.startsWith("content://")) {
        File(pathOrUri).takeIf { it.exists() }?.length() ?: resolvedFileSizeBytes
      } else {
        resolvedFileSizeBytes
      }

    return RecordingOutcome(
      pathOrUri = pathOrUri,
      durationMs = duration,
      fileSizeBytes = finalSize,
      bitrateKbps = activeBitrateKbps,
      sampleRateHz = activeSampleRateHz,
    )
  }

  private fun cleanupRecorder() {
    try {
      audioRecord?.release()
    } catch (_: Exception) {
    }
    audioRecord = null
  }
}
