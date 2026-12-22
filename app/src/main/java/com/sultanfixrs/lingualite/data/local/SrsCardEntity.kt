package com.sultanfixrs.lingualite.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "srs_cards")
data class SrsCardEntity(
    @PrimaryKey val id: String,
    val languageCode: String,
    val term: String,
    val meaning: String,
    val ipaHint: String,
    val repetitions: Int = 0,
    val intervalDays: Int = 0,
    val easeFactor: Float = 2.5f,
    val dueEpochMs: Long = 0L,
    val lastReviewedEpochMs: Long? = null
)
