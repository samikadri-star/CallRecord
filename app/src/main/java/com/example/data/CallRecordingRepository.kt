package com.example.data

import android.content.Context
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CallRecordingRepository(
  private val dao: CallRecordingDao,
  private val context: Context,
) {
  val recordings: Flow<List<CallRecordingEntity>> = dao.observeAllRecordings()

  fun recordingsDirectory(): File {
    val dir = File(context.filesDir, "recordings")
    if (!dir.exists()) {
      dir.mkdirs()
    }
    return dir
  }

  suspend fun saveRecording(recording: CallRecordingEntity): Long =
    withContext(Dispatchers.IO) { dao.insert(recording) }

  suspend fun toggleFavorite(recording: CallRecordingEntity) =
    withContext(Dispatchers.IO) { dao.setFavorite(recording.id, !recording.isFavorite) }

  suspend fun toggleProtected(recording: CallRecordingEntity) =
    withContext(Dispatchers.IO) { dao.setProtected(recording.id, !recording.isProtected) }

  suspend fun renameRecording(id: Long, newTitle: String) =
    withContext(Dispatchers.IO) { dao.renameRecording(id, newTitle.trim()) }

  suspend fun deleteRecording(recording: CallRecordingEntity) =
    withContext(Dispatchers.IO) {
      val file = File(recording.filePath)
      if (file.exists()) {
        file.delete()
      }
      dao.deleteById(recording.id)
    }
}
