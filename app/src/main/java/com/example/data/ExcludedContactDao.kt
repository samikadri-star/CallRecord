package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ExcludedContactDao {
  @Query("SELECT * FROM excluded_contacts ORDER BY createdAtMillis DESC")
  fun observeAll(): Flow<List<ExcludedContactEntity>>

  @Query("SELECT * FROM excluded_contacts")
  suspend fun getAllNow(): List<ExcludedContactEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insert(contact: ExcludedContactEntity): Long

  @Query("DELETE FROM excluded_contacts WHERE id = :id")
  suspend fun deleteById(id: Long)
}
