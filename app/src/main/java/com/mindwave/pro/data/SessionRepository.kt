package com.mindwave.pro.data

import kotlinx.coroutines.flow.Flow

class SessionRepository(private val dao: MindWaveDao) {

    val sessions: Flow<List<SessionEntity>> = dao.sessions()
    val results: Flow<List<TrainingResultEntity>> = dao.results()
    val sleepEntries: Flow<List<SleepEntryEntity>> = dao.sleepEntries()
    val cards: Flow<List<CardEntity>> = dao.cards()
    val checkIns: Flow<List<CheckInEntity>> = dao.checkIns()

    suspend fun addCard(c: CardEntity): Long = dao.insertCard(c)
    suspend fun updateCard(c: CardEntity) = dao.updateCard(c)
    suspend fun deleteCard(c: CardEntity) = dao.deleteCard(c)
    suspend fun deleteDeck(deck: String) = dao.deleteDeck(deck)
    suspend fun addCheckIn(c: CheckInEntity): Long = dao.insertCheckIn(c)

    suspend fun addSession(s: SessionEntity): Long = dao.insertSession(s)
    suspend fun rateSession(id: Long, rating: Int) = dao.rateSession(id, rating)
    suspend fun addResult(r: TrainingResultEntity): Long = dao.insertResult(r)
    suspend fun addSleep(e: SleepEntryEntity): Long = dao.insertSleep(e)
    suspend fun deleteSleep(e: SleepEntryEntity) = dao.deleteSleep(e)

    suspend fun clearAll() {
        dao.clearSessions()
        dao.clearResults()
        dao.clearSleep()
        dao.clearCards()
        dao.clearCheckIns()
    }
}
