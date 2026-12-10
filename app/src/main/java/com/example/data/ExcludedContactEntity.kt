package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "excluded_contacts")
data class ExcludedContactEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val displayName: String,
  val phoneNumber: String,
  val normalizedDigits: String,
  val createdAtMillis: Long = System.currentTimeMillis(),
)

object PhoneNumberUtils {
  fun normalizeDigits(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return if (digits.length > 9) digits.takeLast(9) else digits
  }

  fun matchesExcluded(incomingRaw: String, excludedList: List<ExcludedContactEntity>): Boolean {
    val incoming = normalizeDigits(incomingRaw)
    if (incoming.isBlank()) return false
    return excludedList.any { contact ->
      val target = contact.normalizedDigits
      target.isNotBlank() && (incoming == target || incoming.endsWith(target) || target.endsWith(incoming))
    }
  }
}
