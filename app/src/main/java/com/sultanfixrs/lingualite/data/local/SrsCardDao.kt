package com.sultanfixrs.lingualite.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SrsCardDao {
    @Query("SELECT * FROM srs_cards WHERE dueEpochMs <= :nowEpochMs ORDER BY dueEpochMs ASC LIMIT :limit")
    fun observeDueCards(nowEpochMs: Long, limit: Int = 20): Flow<List<SrsCardEntity>>

    @Query("SELECT COUNT(*) FROM srs_cards WHERE dueEpochMs <= :nowEpochMs")
    fun observeDueCount(nowEpochMs: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM srs_cards")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(cards: List<SrsCardEntity>)

    @Update
    suspend fun update(card: SrsCardEntity)
}
