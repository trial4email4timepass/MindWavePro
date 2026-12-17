package com.mindwave.pro.data

import android.content.Context
import com.mindwave.pro.audio.NatureSound
import com.mindwave.pro.audio.NoiseType
import com.mindwave.pro.audio.SoundConfig
import com.mindwave.pro.audio.SoundPreset
import com.mindwave.pro.audio.Evidence
import com.mindwave.pro.audio.ToneMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Small key-value settings plus user-saved presets (stored locally, never uploaded). */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("mindwave_settings", Context.MODE_PRIVATE)

    private val _maxVolume = MutableStateFlow(prefs.getFloat("max_volume", 0.6f))
    val maxVolume: StateFlow<Float> = _maxVolume.asStateFlow()

    private val _safetyAccepted = MutableStateFlow(prefs.getBoolean("safety_accepted", false))
    val safetyAccepted: StateFlow<Boolean> = _safetyAccepted.asStateFlow()

    private val _sessionLimit = MutableStateFlow(prefs.getInt("session_limit_min", 60))
    val sessionLimitMinutes: StateFlow<Int> = _sessionLimit.asStateFlow()

    private val _tvMode = MutableStateFlow(prefs.getBoolean("large_tv_mode", false))
    val largeTvMode: StateFlow<Boolean> = _tvMode.asStateFlow()

    private val _lifeGoals = MutableStateFlow(prefs.getStringSet("life_goals", emptySet())?.toSet() ?: emptySet())
    val lifeGoals: StateFlow<Set<String>> = _lifeGoals.asStateFlow()

    fun toggleLifeGoal(id: String) {
        val next = if (id in _lifeGoals.value) _lifeGoals.value - id else _lifeGoals.value + id
        prefs.edit().putStringSet("life_goals", next).apply()
        _lifeGoals.value = next
    }

    /** Number of runs completed for an experiment, used to rotate conditions. */
    fun experimentRuns(key: String): Int = prefs.getInt("exp_runs_$key", 0)

    fun incrementExperimentRuns(key: String) {
        prefs.edit().putInt("exp_runs_$key", experimentRuns(key) + 1).apply()
    }

    private val _customPresets = MutableStateFlow(loadPresets())
    val customPresets: StateFlow<List<SoundPreset>> = _customPresets.asStateFlow()

    fun setMaxVolume(v: Float) {
        val c = v.coerceIn(0.1f, 1f)
        prefs.edit().putFloat("max_volume", c).apply()
        _maxVolume.value = c
    }

    fun acceptSafety() {
        prefs.edit().putBoolean("safety_accepted", true).apply()
        _safetyAccepted.value = true
    }

    fun setSessionLimit(min: Int) {
        val c = min.coerceIn(10, 240)
        prefs.edit().putInt("session_limit_min", c).apply()
        _sessionLimit.value = c
    }

    fun setLargeTvMode(on: Boolean) {
        prefs.edit().putBoolean("large_tv_mode", on).apply()
        _tvMode.value = on
    }

    fun savePreset(name: String, cfg: SoundConfig) {
        val id = "custom_" + System.currentTimeMillis()
        val list = _customPresets.value + SoundPreset(
            id, name.ifBlank { "My preset" }, "My presets", cfg,
            "Saved by you", Evidence.EXPLORATORY, custom = true
        )
        persist(list)
    }

    fun deletePreset(id: String) = persist(_customPresets.value.filterNot { it.id == id })

    fun clearPresets() = persist(emptyList())

    private fun persist(list: List<SoundPreset>) {
        val arr = JSONArray()
        list.forEach { p ->
            val c = p.config
            arr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name)
                put("mode", c.toneMode.name); put("carrier", c.carrierHz); put("beat", c.beatHz)
                put("sweep", c.sweepToBeatHz ?: -1.0); put("toneVol", c.toneVolume)
                put("noise", c.noiseType.name); put("noiseVol", c.noiseVolume)
                put("nature", c.nature.name); put("natureVol", c.natureVolume)
                put("master", c.masterVolume); put("duration", c.durationMinutes); put("fade", c.fadeSeconds)
            })
        }
        prefs.edit().putString("custom_presets", arr.toString()).apply()
        _customPresets.value = list
    }

    private fun loadPresets(): List<SoundPreset> {
        val raw = prefs.getString("custom_presets", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val sweep = o.optDouble("sweep", -1.0)
                val cfg = SoundConfig(
                    toneMode = ToneMode.valueOf(o.getString("mode")),
                    carrierHz = o.getDouble("carrier"),
                    beatHz = o.getDouble("beat"),
                    sweepToBeatHz = if (sweep > 0) sweep else null,
                    toneVolume = o.getDouble("toneVol"),
                    noiseType = NoiseType.valueOf(o.getString("noise")),
                    noiseVolume = o.getDouble("noiseVol"),
                    nature = NatureSound.valueOf(o.getString("nature")),
                    natureVolume = o.getDouble("natureVol"),
                    masterVolume = o.getDouble("master"),
                    durationMinutes = o.getInt("duration"),
                    fadeSeconds = o.getInt("fade")
                )
                SoundPreset(o.getString("id"), o.getString("name"), "My presets", cfg,
                    "Saved by you", Evidence.EXPLORATORY, custom = true)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
