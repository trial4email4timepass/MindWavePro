package com.mindwave.pro.viewmodel

import android.app.Application
import android.media.MediaPlayer
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mindwave.pro.MindWaveApplication
import com.mindwave.pro.audio.SoundConfig
import com.mindwave.pro.audio.SoundPreset
import com.mindwave.pro.data.CardEntity
import com.mindwave.pro.data.CheckInEntity
import com.mindwave.pro.data.CsvExport
import com.mindwave.pro.data.SessionEntity
import com.mindwave.pro.data.SleepEntryEntity
import com.mindwave.pro.data.TrainingResultEntity
import com.mindwave.pro.training.Domain
import com.mindwave.pro.training.ExerciseOutcome
import com.mindwave.pro.training.CardState
import com.mindwave.pro.training.Grade
import com.mindwave.pro.training.ResultLite
import com.mindwave.pro.training.SpacedRepetition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MindWaveViewModel(app: Application) : AndroidViewModel(app) {

    private val mw = app as MindWaveApplication
    val engine = mw.audioEngine
    val settings = mw.settings
    private val repo = mw.repository

    val sessions: StateFlow<List<SessionEntity>> =
        repo.sessions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val results: StateFlow<List<TrainingResultEntity>> =
        repo.results.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val sleepEntries: StateFlow<List<SleepEntryEntity>> =
        repo.sleepEntries.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val resultsLite: StateFlow<List<ResultLite>> = repo.results.map { list ->
        list.map { ResultLite(it.domain, it.level, it.score, it.accuracy, it.timestamp, it.withSound) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val lastSessionId: StateFlow<Long?> = mw.lastSessionId

    val cards: StateFlow<List<CardEntity>> =
        repo.cards.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val checkIns: StateFlow<List<CheckInEntity>> =
        repo.checkIns.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ------------------------------------------------------------ Experiments

    /** Condition tag applied to the next saved training result (set by the experiment screen). */
    @Volatile
    var pendingCondition: String = ""
    var pendingExperimentKey: String = ""

    // ------------------------------------------------------------ Learning cards

    fun addCard(deck: String, front: String, back: String) {
        if (front.isBlank() || back.isBlank()) return
        viewModelScope.launch {
            repo.addCard(CardEntity(deck = deck.ifBlank { "My deck" }.trim(), front = front.trim(), back = back.trim()))
        }
    }

    /** Adds one card per line in the form "front | back". Returns the number of cards added. */
    fun addCardsBulk(deck: String, text: String): Int {
        val pairs = text.lines().mapNotNull { line ->
            val parts = line.split("|", limit = 2)
            if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) parts[0].trim() to parts[1].trim() else null
        }
        viewModelScope.launch {
            pairs.forEach { (f, b) -> repo.addCard(CardEntity(deck = deck.ifBlank { "My deck" }.trim(), front = f, back = b)) }
        }
        return pairs.size
    }

    fun gradeCard(card: CardEntity, grade: Grade) {
        val now = System.currentTimeMillis()
        val next = SpacedRepetition.next(CardState(card.ease, card.intervalDays, card.reps, card.lapses), grade)
        viewModelScope.launch {
            repo.updateCard(card.copy(ease = next.ease, intervalDays = next.intervalDays, reps = next.reps,
                lapses = next.lapses, dueAt = SpacedRepetition.dueAt(now, next.intervalDays)))
        }
        reviewsToday.value = reviewsToday.value + 1
    }

    val reviewsToday = MutableStateFlow(0)

    fun deleteCard(card: CardEntity) { viewModelScope.launch { repo.deleteCard(card) } }
    fun deleteDeck(deck: String) { viewModelScope.launch { repo.deleteDeck(deck) } }

    // ------------------------------------------------------------ Check-ins

    fun saveCheckIn(c: CheckInEntity) { viewModelScope.launch { repo.addCheckIn(c) } }

    // ------------------------------------------------------------ Sound

    fun play(cfg: SoundConfig, label: String) {
        stopLocalAudio()
        engine.start(cfg, label)
    }

    fun playPreset(p: SoundPreset, minutes: Int? = null) =
        play(if (minutes != null) p.config.copy(durationMinutes = minutes) else p.config, p.name)

    fun stopSound() = engine.stop()

    fun rateSession(id: Long, rating: Int) {
        viewModelScope.launch { repo.rateSession(id, rating) }
        mw.clearLastSession()
    }

    fun dismissRating() = mw.clearLastSession()

    // ------------------------------------------------------------ Local audio files

    private var player: MediaPlayer? = null
    private var localStart = 0L
    private val _localPlaying = MutableStateFlow<String?>(null)
    val localPlaying: StateFlow<String?> = _localPlaying.asStateFlow()

    fun playLocalAudio(uri: Uri, name: String): Boolean {
        stopLocalAudio()
        engine.stop()
        return try {
            val p = MediaPlayer()
            p.setDataSource(getApplication(), uri)
            p.setOnCompletionListener { stopLocalAudio() }
            p.prepare()
            p.start()
            player = p
            localStart = System.currentTimeMillis()
            _localPlaying.value = name
            true
        } catch (_: Exception) {
            player = null
            false
        }
    }

    fun stopLocalAudio() {
        val p = player ?: return
        player = null
        val name = _localPlaying.value ?: "Local audio"
        _localPlaying.value = null
        try { p.stop() } catch (_: Exception) {}
        p.release()
        val secs = ((System.currentTimeMillis() - localStart) / 1000).toInt()
        logActivity("Local audio", name, secs)
    }

    // ------------------------------------------------------------ Records

    fun logActivity(type: String, name: String, seconds: Int) {
        if (seconds < 15) return
        viewModelScope.launch {
            repo.addSession(
                SessionEntity(
                    type = type, name = name,
                    startedAt = System.currentTimeMillis() - seconds * 1000L,
                    durationSec = seconds
                )
            )
        }
    }

    fun saveResult(domain: Domain, level: Int, outcome: ExerciseOutcome, calibration: Double = -1.0) {
        val st = engine.state.value
        val condition = pendingCondition
        if (condition.isNotEmpty()) {
            settings.incrementExperimentRuns(pendingExperimentKey + "_" + domain.name)
            pendingCondition = ""
        }
        val withSound = st.playing && !st.paused
        viewModelScope.launch {
            repo.addResult(
                TrainingResultEntity(
                    domain = domain.name,
                    level = level,
                    score = outcome.score,
                    accuracy = outcome.accuracy,
                    avgReactionMs = outcome.avgReactionMs,
                    timestamp = System.currentTimeMillis(),
                    withSound = withSound,
                    soundLabel = if (withSound) st.label else "Silence",
                    detail = outcome.detail,
                    condition = condition,
                    calibration = calibration
                )
            )
        }
    }

    fun saveSleep(date: String, bed: String, wake: String, quality: Int, notes: String) {
        viewModelScope.launch {
            repo.addSleep(SleepEntryEntity(date = date, bedtime = bed, wakeTime = wake,
                quality = quality, notes = notes, timestamp = System.currentTimeMillis()))
        }
    }

    fun deleteSleep(e: SleepEntryEntity) {
        viewModelScope.launch { repo.deleteSleep(e) }
    }

    fun clearAllData() {
        engine.stop()
        viewModelScope.launch { repo.clearAll() }
        settings.clearPresets()
    }

    fun exportCsv(): String = CsvExport.build(sessions.value, results.value, sleepEntries.value, checkIns.value, cards.value)

    override fun onCleared() {
        stopLocalAudio()
        super.onCleared()
    }
}
