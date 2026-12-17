package com.mindwave.pro

import android.app.Application
import com.mindwave.pro.audio.AudioEngine
import com.mindwave.pro.data.AppDatabase
import com.mindwave.pro.data.SessionEntity
import com.mindwave.pro.data.SessionRepository
import com.mindwave.pro.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MindWaveApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database by lazy { AppDatabase.get(this) }
    val repository by lazy { SessionRepository(database.dao()) }
    val settings by lazy { SettingsStore(this) }
    val audioEngine = AudioEngine()

    /** Id of the most recent finished sound session, so the UI can ask for a rating. */
    private val _lastSessionId = MutableStateFlow<Long?>(null)
    val lastSessionId: StateFlow<Long?> = _lastSessionId.asStateFlow()

    fun clearLastSession() { _lastSessionId.value = null }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            settings.maxVolume.collect { audioEngine.maxMasterVolume = it.toDouble() }
        }
        audioEngine.onSessionFinished = { label, cfg, seconds ->
            if (seconds >= 15) {
                appScope.launch {
                    val id = repository.addSession(
                        SessionEntity(
                            type = "Sound",
                            name = label,
                            startedAt = System.currentTimeMillis() - seconds * 1000L,
                            durationSec = seconds,
                            carrierHz = cfg.carrierHz,
                            beatHz = cfg.beatHz,
                            toneMode = cfg.toneMode.label
                        )
                    )
                    if (seconds >= 60) _lastSessionId.value = id
                }
            }
        }
    }
}
