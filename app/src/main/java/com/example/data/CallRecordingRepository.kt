package com.example.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class CallRecordingRepository(
  private val dao: CallRecordingDao,
  private val excludedContactDao: ExcludedContactDao,
  private val context: Context,
) {
  val recordings: Flow<List<CallRecordingEntity>> = dao.observeAllRecordings()
  val excludedContacts: Flow<List<ExcludedContactEntity>> = excludedContactDao.observeAll()

  fun internalRecordingsDirectory(): File {
    val dir = File(context.filesDir, "recordings")
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  fun externalAppRecordingsDirectory(): File {
    val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
    val dir = File(base, "CallRecordings")
    if (!dir.exists()) dir.mkdirs()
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
      if (recording.filePath.startsWith("content://")) {
        try {
          DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(recording.filePath))
        } catch (_: Exception) {
          // Ignore if document was already removed by the user
        }
      } else {
        val file = File(recording.filePath)
        if (file.exists()) {
          file.delete()
        }
      }
      dao.deleteById(recording.id)
    }

  suspend fun addExcludedContact(displayName: String, phoneNumber: String): Boolean =
    withContext(Dispatchers.IO) {
      val normalized = PhoneNumberUtils.normalizeDigits(phoneNumber)
      if (normalized.isBlank()) return@withContext false
      val existing = excludedContactDao.getAllNow()
      if (existing.any { it.normalizedDigits == normalized }) return@withContext false
      excludedContactDao.insert(
        ExcludedContactEntity(
          displayName = displayName.trim().ifBlank { phoneNumber.trim() },
          phoneNumber = phoneNumber.trim(),
          normalizedDigits = normalized,
        )
      )
      true
    }

  suspend fun removeExcludedContact(id: Long) =
    withContext(Dispatchers.IO) { excludedContactDao.deleteById(id) }

  suspend fun isNumberExcluded(phoneNumber: String): Boolean =
    withContext(Dispatchers.IO) {
      val list = excludedContactDao.getAllNow()
      PhoneNumberUtils.matchesExcluded(phoneNumber, list)
    }
}
