package com.example.audio

import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackState(
  val activeRecordingId: Long? = null,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val errorMessage: String? = null,
)

class RecordingPlayer {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var mediaPlayer: MediaPlayer? = null
  private var tickerJob: Job? = null

  private val _state = MutableStateFlow(PlaybackState())
  val state: StateFlow<PlaybackState> = _state.asStateFlow()

  fun playOrToggle(recordingId: Long, filePath: String) {
    val current = _state.value
    if (current.activeRecordingId == recordingId && mediaPlayer != null) {
      if (current.isPlaying) {
        pause()
      } else {
        resume()
      }
      return
    }

    stop()
    try {
      val player =
        MediaPlayer().apply {
          setDataSource(filePath)
          prepare()
          setOnCompletionListener {
            tickerJob?.cancel()
            _state.value =
              _state.value.copy(
                isPlaying = false,
                positionMs = 0L,
              )
            seekTo(0)
          }
          start()
        }
      mediaPlayer = player
      _state.value =
        PlaybackState(
          activeRecordingId = recordingId,
          isPlaying = true,
          positionMs = 0L,
          durationMs = player.duration.toLong().coerceAtLeast(0L),
        )
      startTicker()
    } catch (e: Exception) {
      _state.value =
        PlaybackState(
          activeRecordingId = null,
          isPlaying = false,
          errorMessage = "تعذر تشغيل الملف الصوتي",
        )
    }
  }

  fun pause() {
    mediaPlayer?.let { player ->
      if (player.isPlaying) {
        player.pause()
      }
    }
    tickerJob?.cancel()
    _state.value = _state.value.copy(isPlaying = false)
  }

  fun resume() {
    mediaPlayer?.let { player ->
      player.start()
      _state.value = _state.value.copy(isPlaying = true)
      startTicker()
    }
  }

  fun seekTo(positionMs: Long) {
    mediaPlayer?.let { player ->
      val clamped = positionMs.toInt().coerceIn(0, player.duration.coerceAtLeast(0))
      player.seekTo(clamped)
      _state.value = _state.value.copy(positionMs = clamped.toLong())
    }
  }

  fun stop() {
    tickerJob?.cancel()
    tickerJob = null
    try {
      mediaPlayer?.stop()
    } catch (_: Exception) {
      // Ignore stop error if not started
    }
    try {
      mediaPlayer?.release()
    } catch (_: Exception) {
      // Ignore release error
    }
    mediaPlayer = null
    _state.value = PlaybackState()
  }

  private fun startTicker() {
    tickerJob?.cancel()
    tickerJob =
      scope.launch {
        while (isActive) {
          val player = mediaPlayer
          if (player != null && player.isPlaying) {
            _state.value =
              _state.value.copy(
                positionMs = player.currentPosition.toLong(),
                durationMs = player.duration.toLong().coerceAtLeast(1L),
              )
          }
          delay(120L)
        }
      }
  }
}
