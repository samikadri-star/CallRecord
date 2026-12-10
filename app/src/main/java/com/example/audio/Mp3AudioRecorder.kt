package com.example.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AutomaticGainControl
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import com.example.data.CallAudioSourceMode
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.abs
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
  private var agc: AutomaticGainControl? = null

  @Volatile private var isRecordingFlag = false
  private var resolvedPathOrUri: String? = null
  private var resolvedFileSizeBytes: Long = 0L
  private var startTimeMillis: Long = 0L
  private var activeBitrateKbps: Int = 192
  private var activeSampleRateHz: Int = 44100
  private var smoothBoostGain: Float = 1.0f

  private val _amplitude = MutableStateFlow(0f)
  val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

  private val _elapsedMs = MutableStateFlow(0L)
  val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

  fun start(
    target: RecordingTarget,
    bitrateKbps: Int,
    sampleRateHz: Int,
    preferVoiceCallSource: Boolean,
    callAudioSourceMode: CallAudioSourceMode = CallAudioSourceMode.AUTO_SMART,
    voiceBoostEnabled: Boolean = true,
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

    val candidateSources = buildSourceCandidates(preferVoiceCallSource, callAudioSourceMode)
    val sampleRates = buildSampleRateCandidates(sampleRateHz, preferVoiceCallSource)

    val selected =
      selectWorkingRecorder(
        sources = candidateSources,
        sampleRates = sampleRates,
        probeNonSilence = preferVoiceCallSource,
      ) ?: return false

    val recorder = selected.recorder
    val effectiveSampleRate = selected.sampleRateHz
    val bufferSizeBytes = selected.bufferSizeBytes
    val prebufferedChunks = selected.initialChunks

    val openedOutput = openTargetOutput(target, fallbackDir, fallbackFileName)
    if (openedOutput == null) {
      cleanupAudioRecordInstance(recorder)
      return false
    }

    if (voiceBoostEnabled) {
      attachAgcSafely(recorder.audioSessionId)
    }

    audioRecord = recorder
    resolvedPathOrUri = openedOutput.first
    resolvedFileSizeBytes = 0L
    activeBitrateKbps = bitrateKbps
    activeSampleRateHz = effectiveSampleRate
    smoothBoostGain = 1.0f
    startTimeMillis = System.currentTimeMillis()
    _elapsedMs.value = 0L
    _amplitude.value = 0f
    isRecordingFlag = true

    recordingJob =
      scope.launch {
        encodeLoop(
          recorder = recorder,
          outputStream = openedOutput.second,
          bitrateKbps = bitrateKbps,
          sampleRateHz = effectiveSampleRate,
          bufferSizeShorts = (bufferSizeBytes / 2).coerceAtLeast(1024),
          voiceBoostEnabled = voiceBoostEnabled,
          initialChunks = prebufferedChunks,
        )
      }
    return true
  }

  private data class SelectedRecorder(
    val recorder: AudioRecord,
    val sampleRateHz: Int,
    val bufferSizeBytes: Int,
    val initialChunks: List<ShortArray>,
  )

  private fun buildSourceCandidates(
    preferVoiceCallSource: Boolean,
    mode: CallAudioSourceMode,
  ): List<Int> {
    if (!preferVoiceCallSource) {
      return listOf(
        MediaRecorder.AudioSource.MIC,
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
        MediaRecorder.AudioSource.DEFAULT,
      )
    }
    return when (mode) {
      CallAudioSourceMode.AUTO_SMART ->
        listOf(
          MediaRecorder.AudioSource.VOICE_CALL,
          MediaRecorder.AudioSource.VOICE_RECOGNITION,
          MediaRecorder.AudioSource.MIC,
          MediaRecorder.AudioSource.DEFAULT,
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        )
      CallAudioSourceMode.VOICE_CALL ->
        listOf(
          MediaRecorder.AudioSource.VOICE_CALL,
          MediaRecorder.AudioSource.VOICE_RECOGNITION,
          MediaRecorder.AudioSource.MIC,
        )
      CallAudioSourceMode.VOICE_RECOGNITION ->
        listOf(
          MediaRecorder.AudioSource.VOICE_RECOGNITION,
          MediaRecorder.AudioSource.MIC,
          MediaRecorder.AudioSource.DEFAULT,
        )
      CallAudioSourceMode.MIC ->
        listOf(
          MediaRecorder.AudioSource.MIC,
          MediaRecorder.AudioSource.VOICE_RECOGNITION,
          MediaRecorder.AudioSource.DEFAULT,
        )
      CallAudioSourceMode.VOICE_COMMUNICATION ->
        listOf(
          MediaRecorder.AudioSource.VOICE_COMMUNICATION,
          MediaRecorder.AudioSource.VOICE_RECOGNITION,
          MediaRecorder.AudioSource.MIC,
        )
    }.distinct()
  }

  private fun buildSampleRateCandidates(requestedHz: Int, preferVoiceCallSource: Boolean): List<Int> {
    val list = mutableListOf(requestedHz)
    if (preferVoiceCallSource) {
      list.add(16000)
      list.add(8000)
    }
    list.add(44100)
    return list.distinct()
  }

  private fun selectWorkingRecorder(
    sources: List<Int>,
    sampleRates: List<Int>,
    probeNonSilence: Boolean,
  ): SelectedRecorder? {
    var fallbackZeroSilenceCandidate: SelectedRecorder? = null

    for (source in sources) {
      for (rate in sampleRates) {
        val minBufferBytes =
          AudioRecord.getMinBufferSize(
            rate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        if (minBufferBytes <= 0) continue

        val bufferSizeBytes = maxOf(minBufferBytes * 2, rate / 5 * 2)
        val candidate =
          try {
            AudioRecord(
              source,
              rate,
              AudioFormat.CHANNEL_IN_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
              bufferSizeBytes,
            )
          } catch (_: SecurityException) {
            null
          } catch (_: IllegalArgumentException) {
            null
          } ?: continue

        if (candidate.state != AudioRecord.STATE_INITIALIZED) {
          candidate.release()
          continue
        }

        try {
          candidate.startRecording()
        } catch (_: IllegalStateException) {
          cleanupAudioRecordInstance(candidate)
          continue
        } catch (_: SecurityException) {
          cleanupAudioRecordInstance(candidate)
          continue
        }

        val probeChunkSize = (rate / 25).coerceIn(320, bufferSizeBytes / 2)
        val probeReads = if (probeNonSilence) 3 else 1
        val capturedChunks = mutableListOf<ShortArray>()
        var readFailed = false
        var hasNonZeroSample = false

        val scratch = ShortArray(probeChunkSize)
        for (attempt in 0 until probeReads) {
          val read =
            try {
              candidate.read(scratch, 0, scratch.size)
            } catch (_: Exception) {
              -1
            }
          if (read < 0) {
            readFailed = true
            break
          }
          if (read > 0) {
            val copy = scratch.copyOf(read)
            capturedChunks.add(copy)
            if (!hasNonZeroSample) {
              for (i in 0 until read) {
                if (abs(copy[i].toInt()) > 4) {
                  hasNonZeroSample = true
                  break
                }
              }
            }
            if (hasNonZeroSample) break
          }
        }

        if (readFailed) {
          cleanupAudioRecordInstance(candidate)
          continue
        }

        // If source reads all zeros during call mode (common when OEM mutes VOICE_CALL),
        // keep it only as last resort and keep testing fallback sources.
        if (probeNonSilence && !hasNonZeroSample) {
          if (fallbackZeroSilenceCandidate == null) {
            fallbackZeroSilenceCandidate =
              SelectedRecorder(candidate, rate, bufferSizeBytes, capturedChunks)
          } else {
            cleanupAudioRecordInstance(candidate)
          }
          break
        }

        // Found an active non-silent recorder; release any silent backup we held.
        fallbackZeroSilenceCandidate?.let { cleanupAudioRecordInstance(it.recorder) }
        return SelectedRecorder(candidate, rate, bufferSizeBytes, capturedChunks)
      }
    }

    return fallbackZeroSilenceCandidate
  }

  private fun attachAgcSafely(audioSessionId: Int) {
    try {
      if (AutomaticGainControl.isAvailable()) {
        agc =
          AutomaticGainControl.create(audioSessionId)?.apply {
            enabled = true
          }
      }
    } catch (_: Exception) {
      agc = null
    }
  }

  private fun openTargetOutput(
    target: RecordingTarget,
    fallbackDir: File,
    fallbackFileName: String,
  ): Pair<String, OutputStream>? {
    if (target is RecordingTarget.SafTree) {
      val candidateNames =
        listOf(
          target.fileName,
          appendUniqueSuffixToFileName(target.fileName, "${(1000..9999).random()}"),
        )
      for (docName in candidateNames) {
        try {
          val treeDocId = DocumentsContract.getTreeDocumentId(target.treeUri)
          val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(target.treeUri, treeDocId)
          val createdUri =
            DocumentsContract.createDocument(
              context.contentResolver,
              parentDocUri,
              "audio/mpeg",
              docName,
            )
          if (createdUri != null) {
            val stream = context.contentResolver.openOutputStream(createdUri)
            if (stream != null) {
              return createdUri.toString() to stream
            }
          }
        } catch (_: Exception) {
          // Retry with unique name or fall back to internal app directory
        }
      }
    }

    val requestedFile =
      if (target is RecordingTarget.LocalFile) target.file
      else File(fallbackDir, fallbackFileName)
    val uniqueFile = resolveUniqueLocalFile(requestedFile)
    uniqueFile.parentFile?.mkdirs()
    return try {
      uniqueFile.absolutePath to FileOutputStream(uniqueFile)
    } catch (_: Exception) {
      null
    }
  }

  private fun resolveUniqueLocalFile(requested: File): File {
    if (!requested.exists()) return requested
    val parent = requested.parentFile
    val name = requested.name
    val dotIdx = name.lastIndexOf('.')
    val stem = if (dotIdx > 0) name.substring(0, dotIdx) else name
    val ext = if (dotIdx > 0) name.substring(dotIdx) else ""
    var counter = 1
    while (counter < 10_000) {
      val candidate = File(parent, "${stem}_${counter}${ext}")
      if (!candidate.exists()) return candidate
      counter++
    }
    return File(parent, "${stem}_${System.nanoTime()}${ext}")
  }

  private fun appendUniqueSuffixToFileName(fileName: String, suffix: String): String {
    val dotIdx = fileName.lastIndexOf('.')
    return if (dotIdx > 0) {
      "${fileName.substring(0, dotIdx)}_${suffix}${fileName.substring(dotIdx)}"
    } else {
      "${fileName}_${suffix}"
    }
  }

  private fun encodeLoop(
    recorder: AudioRecord,
    outputStream: OutputStream,
    bitrateKbps: Int,
    sampleRateHz: Int,
    bufferSizeShorts: Int,
    voiceBoostEnabled: Boolean,
    initialChunks: List<ShortArray>,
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

    try {
      outputStream.use { os ->
        for (chunk in initialChunks) {
          val len = chunk.size.coerceAtMost(pcmShorts.size)
          if (len > 0) {
            System.arraycopy(chunk, 0, pcmShorts, 0, len)
            if (voiceBoostEnabled) {
              applyAdaptiveVoiceBoost(pcmShorts, len)
            }
            updateAmplitudeAndTime(pcmShorts, len)
            val encodedBytes = encoder.encodeMonoPcm16(pcmShorts, len, pcmInts, mp3Buffer)
            if (encodedBytes > 0) {
              os.write(mp3Buffer, 0, encodedBytes)
              bytesWrittenTotal += encodedBytes
            }
          }
        }

        while (isRecordingFlag && scope.isActive) {
          val readCount = recorder.read(pcmShorts, 0, pcmShorts.size)
          if (readCount > 0) {
            if (voiceBoostEnabled) {
              applyAdaptiveVoiceBoost(pcmShorts, readCount)
            }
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
    } finally {
      resolvedFileSizeBytes = bytesWrittenTotal
      encoder.close()
    }
  }

  private fun applyAdaptiveVoiceBoost(samples: ShortArray, count: Int) {
    if (count <= 0) return
    var peak = 0
    for (i in 0 until count) {
      val v = abs(samples[i].toInt())
      if (v > peak) peak = v
    }
    // Skip boosting pure background noise floor; gently lift quiet voice (e.g. caller from earpiece)
    val desiredGain =
      when {
        peak < 60 -> 1.0f
        peak < 4500 -> (14000f / peak.toFloat()).coerceIn(1.0f, 5.5f)
        peak > 24000 -> (26000f / peak.toFloat()).coerceIn(0.6f, 1.0f)
        else -> 1.25f
      }
    smoothBoostGain = smoothBoostGain * 0.7f + desiredGain * 0.3f

    if (smoothBoostGain > 1.02f || smoothBoostGain < 0.98f) {
      for (i in 0 until count) {
        val scaled = (samples[i] * smoothBoostGain).toInt()
        samples[i] = scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
      }
    }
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
      deleteOrphanOutput(pathOrUri)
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

  private fun deleteOrphanOutput(pathOrUri: String?) {
    if (pathOrUri.isNullOrBlank()) return
    try {
      if (pathOrUri.startsWith("content://")) {
        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(pathOrUri))
      } else {
        File(pathOrUri).takeIf { it.exists() }?.delete()
      }
    } catch (_: Exception) {
    }
  }

  private fun cleanupAudioRecordInstance(record: AudioRecord) {
    try {
      record.stop()
    } catch (_: Exception) {
    }
    try {
      record.release()
    } catch (_: Exception) {
    }
  }

  private fun cleanupRecorder() {
    try {
      agc?.release()
    } catch (_: Exception) {
    }
    agc = null
    try {
      audioRecord?.release()
    } catch (_: Exception) {
    }
    audioRecord = null
  }
}
