@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindwave.pro.audio.NatureSound
import com.mindwave.pro.audio.NoiseType
import com.mindwave.pro.audio.Presets
import com.mindwave.pro.audio.SoundConfig
import com.mindwave.pro.audio.SoundPreset
import com.mindwave.pro.audio.ToneMode
import com.mindwave.pro.audio.brainwaveBand
import com.mindwave.pro.ui.theme.Bad
import com.mindwave.pro.ui.theme.Cyan
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import com.mindwave.pro.viewmodel.MindWaveViewModel

@Composable
fun FrequencyScreen(vm: MindWaveViewModel, presetId: String?, onBack: () -> Unit) {
    val engineState by vm.engine.state.collectAsStateWithLifecycle()
    val maxVol by vm.settings.maxVolume.collectAsStateWithLifecycle()
    val customPresets by vm.settings.customPresets.collectAsStateWithLifecycle()

    val initial = remember(presetId) {
        when {
            engineState.playing && presetId == null -> engineState.config
            else -> (Presets.byId(presetId) ?: customPresets.firstOrNull { it.id == presetId })?.config ?: SoundConfig()
        }
    }
    var cfg by remember(presetId) { mutableStateOf(initial) }
    var label by remember(presetId) {
        mutableStateOf(
            if (engineState.playing && presetId == null) engineState.label
            else Presets.byId(presetId)?.name ?: customPresets.firstOrNull { it.id == presetId }?.name ?: "Custom session"
        )
    }
    var category by remember { mutableStateOf(Presets.byId(presetId)?.category ?: "Alpha") }
    var showSave by remember { mutableStateOf(false) }
    var manualRight by remember { mutableStateOf(false) }

    val playing = engineState.playing

    fun update(new: SoundConfig) {
        cfg = new
        if (playing) vm.engine.update(new)
    }

    fun load(p: SoundPreset) {
        cfg = p.config
        label = p.name
        if (playing) vm.play(p.config, p.name)
    }

    ScreenScaffold("Frequency Laboratory", onBack, "Real-time stereo sound generator") {
        WaveformView(playing && !engineState.paused, if (playing) engineState.currentBeatHz else cfg.beatHz)

        // ---------------- Transport
        InfoCard {
            Text(label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            if (playing) {
                val t = if (engineState.totalSec > 0) "${formatTime(engineState.elapsedSec)} / ${formatTime(engineState.totalSec)}"
                else formatTime(engineState.elapsedSec)
                Text("$t · current beat %.2f Hz".format(engineState.currentBeatHz), color = TextDim)
                if (engineState.totalSec > 0) ProgressBar(engineState.elapsedSec.toFloat() / engineState.totalSec)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!playing) {
                    BigButton("START SOUND", { vm.play(cfg, label) }, Modifier.weight(1f))
                } else {
                    BigButton(if (engineState.paused) "RESUME" else "PAUSE",
                        { if (engineState.paused) vm.engine.resume() else vm.engine.pause() }, Modifier.weight(1f), color = Purple)
                    BigButton("STOP", { vm.stopSound() }, Modifier.weight(1f), color = Bad)
                }
            }
            BigButton("Save as my preset", { showSave = true }, Modifier.fillMaxWidth(), color = com.mindwave.pro.ui.theme.SurfaceHigh)
        }

        // ---------------- Presets
        SectionTitle("Programmes (${Presets.all.size}) & my presets")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (Presets.categories + if (customPresets.isNotEmpty()) listOf("My presets") else emptyList()).forEach { c ->
                ChipButton(c, c == category, { category = c })
            }
        }
        val list = if (category == "My presets") customPresets else Presets.all.filter { it.category == category }
        list.forEach { p ->
            NavTile(p.name, p.description + " · " + p.evidence.label, if (p.custom) Cyan else Purple, { load(p) },
                Modifier.fillMaxWidth())
            if (p.custom) {
                TextButton(onClick = { vm.settings.deletePreset(p.id) }, modifier = Modifier.focusRing()) {
                    Text("Delete “${p.name}”", color = Bad)
                }
            }
        }

        // ---------------- Tone
        SectionTitle("Tone generator")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToneMode.values().forEach { m -> ChipButton(m.label, cfg.toneMode == m, { update(cfg.copy(toneMode = m)) }) }
        }
        InfoCard {
            when (cfg.toneMode) {
                ToneMode.BINAURAL -> {
                    Text("Left ear %.1f Hz · Right ear %.1f Hz".format(cfg.leftHz, cfg.rightHz), color = TextMain)
                    Text("Difference %.1f Hz (%s). Stereo headphones required.".format(cfg.beatHz, brainwaveBand(cfg.beatHz)),
                        color = TextDim, fontSize = 13.sp)
                }
                ToneMode.ISOCHRONIC -> Text("%.0f Hz tone pulsing %.1f times per second (%s). Works on speakers.".format(
                    cfg.carrierHz, cfg.beatHz, brainwaveBand(cfg.beatHz)), color = TextMain)
                ToneMode.PURE_TONE -> Text("Steady %.1f Hz sine tone".format(cfg.carrierHz), color = TextMain)
                ToneMode.OFF -> Text("Tone off – noise and nature layers only", color = TextMain)
            }
            if (cfg.toneMode != ToneMode.OFF) {
                SliderRow(if (cfg.toneMode == ToneMode.BINAURAL) "Left / carrier frequency" else "Tone frequency",
                    "%.0f Hz".format(cfg.carrierHz), cfg.carrierHz.toFloat(), 40f..1000f, 1f,
                    { update(cfg.copy(carrierHz = it.toDouble())) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(136.1, 200.0, 432.0, 528.0).forEach { hz ->
                        ChipButton("%.0f".format(hz), cfg.carrierHz == hz, { update(cfg.copy(carrierHz = hz)) })
                    }
                }
            }
            if (cfg.toneMode == ToneMode.BINAURAL) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Set right ear directly", color = TextDim, modifier = Modifier.weight(1f))
                    Switch(checked = manualRight, onCheckedChange = { manualRight = it }, modifier = Modifier.focusRing())
                }
                if (manualRight) {
                    SliderRow("Right ear frequency", "%.1f Hz".format(cfg.rightHz), cfg.rightHz.toFloat(),
                        (cfg.carrierHz + 0.5).toFloat()..(cfg.carrierHz + 40).toFloat(), 0.5f,
                        { update(cfg.copy(beatHz = it - cfg.carrierHz)) })
                }
            }
            if (cfg.toneMode == ToneMode.BINAURAL || cfg.toneMode == ToneMode.ISOCHRONIC) {
                SliderRow(if (cfg.toneMode == ToneMode.BINAURAL) "Beat difference" else "Pulse rate",
                    "%.1f Hz".format(cfg.beatHz), cfg.beatHz.toFloat(), 0.5f..40f, 0.5f,
                    { update(cfg.copy(beatHz = it.toDouble())) })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Frequency sweep over the session", color = TextDim, modifier = Modifier.weight(1f))
                    Switch(
                        checked = cfg.sweepToBeatHz != null,
                        onCheckedChange = { on -> update(cfg.copy(sweepToBeatHz = if (on) (cfg.beatHz / 2).coerceAtLeast(0.5) else null)) },
                        modifier = Modifier.focusRing()
                    )
                }
                val sweep = cfg.sweepToBeatHz
                if (sweep != null) {
                    SliderRow("Sweep to", "%.1f Hz".format(sweep), sweep.toFloat(), 0.5f..40f, 0.5f,
                        { update(cfg.copy(sweepToBeatHz = it.toDouble())) })
                }
            }
            if (cfg.toneMode != ToneMode.OFF) {
                SliderRow("Tone level", "${(cfg.toneVolume * 100).toInt()}%", cfg.toneVolume.toFloat(), 0f..1f, 0.05f,
                    { update(cfg.copy(toneVolume = it.toDouble())) })
            }
        }

        // ---------------- Mixer
        SectionTitle("Sound mixer")
        InfoCard {
            Text("Noise colour", color = TextDim)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NoiseType.values().forEach { n -> ChipButton(n.label, cfg.noiseType == n, { update(cfg.copy(noiseType = n)) }) }
            }
            if (cfg.noiseType != NoiseType.NONE) {
                SliderRow("Noise level", "${(cfg.noiseVolume * 100).toInt()}%", cfg.noiseVolume.toFloat(), 0f..1f, 0.05f,
                    { update(cfg.copy(noiseVolume = it.toDouble())) })
            }
            Text("Nature sounds", color = TextDim)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NatureSound.values().forEach { n -> ChipButton(n.label, cfg.nature == n, { update(cfg.copy(nature = n)) }) }
            }
            if (cfg.nature != NatureSound.NONE) {
                SliderRow("Nature level", "${(cfg.natureVolume * 100).toInt()}%", cfg.natureVolume.toFloat(), 0f..1f, 0.05f,
                    { update(cfg.copy(natureVolume = it.toDouble())) })
            }
        }

        // ---------------- Volume, timer, fades
        SectionTitle("Volume & timer")
        InfoCard {
            SliderRow("Master volume (limit ${(maxVol * 100).toInt()}%)",
                "${(minOf(cfg.masterVolume, maxVol.toDouble()) * 100).toInt()}%",
                minOf(cfg.masterVolume.toFloat(), maxVol), 0f..maxVol, 0.05f,
                { update(cfg.copy(masterVolume = it.toDouble())) })
            Text("Session length (stops automatically)", color = TextDim)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 20, 30, 45, 60, 90).forEach { m ->
                    ChipButton("$m min", cfg.durationMinutes == m, { cfg = cfg.copy(durationMinutes = m) })
                }
            }
            Text("Fade in / out", color = TextDim)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 5, 10, 30, 60).forEach { s ->
                    ChipButton(if (s == 0) "None" else "${s}s", cfg.fadeSeconds == s, { update(cfg.copy(fadeSeconds = s)) })
                }
            }
            if (playing) Disclaimer("Length changes apply next time you press Start.")
        }

        Disclaimer(
            "A 10 Hz binaural beat is not a 10 Hz sound: it is two audible tones (e.g. 200 Hz and 210 Hz) in separate ears. " +
                "Evidence for brainwave entrainment is mixed. 432 Hz and 528 Hz are alternative-tuning listening options, " +
                "not proven treatments. Keep the volume low and stop if you feel any discomfort."
        )
    }

    if (showSave) {
        var name by remember { mutableStateOf(label) }
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text("Save preset") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    vm.settings.savePreset(name, cfg)
                    label = name
                    showSave = false
                }, modifier = Modifier.focusRing()) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSave = false }, modifier = Modifier.focusRing()) { Text("Cancel") } }
        )
    }
}
