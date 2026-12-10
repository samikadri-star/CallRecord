package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CallRecordingDao {
  @Query("SELECT * FROM call_recordings ORDER BY createdAtMillis DESC")
  fun observeAllRecordings(): Flow<List<CallRecordingEntity>>

  @Query("SELECT * FROM call_recordings WHERE id = :id LIMIT 1")
  suspend fun getById(id: Long): CallRecordingEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(recording: CallRecordingEntity): Long

  @Update
  suspend fun update(recording: CallRecordingEntity)

  @Query("UPDATE call_recordings SET isFavorite = :isFavorite WHERE id = :id")
  suspend fun setFavorite(id: Long, isFavorite: Boolean)

  @Query("UPDATE call_recordings SET isProtected = :isProtected WHERE id = :id")
  suspend fun setProtected(id: Long, isProtected: Boolean)

  @Query("UPDATE call_recordings SET title = :title WHERE id = :id")
  suspend fun renameRecording(id: Long, title: String)

  @Query("DELETE FROM call_recordings WHERE id = :id")
  suspend fun deleteById(id: Long)
}
