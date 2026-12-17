package com.mindwave.pro.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MindWaveDao {

    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Query("UPDATE sessions SET rating = :rating WHERE id = :id")
    suspend fun rateSession(id: Long, rating: Int)

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun sessions(): Flow<List<SessionEntity>>

    @Insert
    suspend fun insertResult(result: TrainingResultEntity): Long

    @Query("SELECT * FROM training_results ORDER BY timestamp DESC")
    fun results(): Flow<List<TrainingResultEntity>>

    @Insert
    suspend fun insertSleep(entry: SleepEntryEntity): Long

    @Delete
    suspend fun deleteSleep(entry: SleepEntryEntity)

    @Query("SELECT * FROM sleep_entries ORDER BY timestamp DESC")
    fun sleepEntries(): Flow<List<SleepEntryEntity>>

    @Insert
    suspend fun insertCard(card: CardEntity): Long

    @androidx.room.Update
    suspend fun updateCard(card: CardEntity)

    @Delete
    suspend fun deleteCard(card: CardEntity)

    @Query("SELECT * FROM cards ORDER BY deck, createdAt")
    fun cards(): Flow<List<CardEntity>>

    @Query("DELETE FROM cards WHERE deck = :deck")
    suspend fun deleteDeck(deck: String)

    @Insert
    suspend fun insertCheckIn(c: CheckInEntity): Long

    @Query("SELECT * FROM checkins ORDER BY timestamp DESC")
    fun checkIns(): Flow<List<CheckInEntity>>

    @Query("DELETE FROM cards")
    suspend fun clearCards()

    @Query("DELETE FROM checkins")
    suspend fun clearCheckIns()

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM training_results")
    suspend fun clearResults()

    @Query("DELETE FROM sleep_entries")
    suspend fun clearSleep()
}
