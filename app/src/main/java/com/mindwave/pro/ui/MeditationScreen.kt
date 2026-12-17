@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindwave.pro.audio.Presets
import com.mindwave.pro.ui.theme.Bad
import com.mindwave.pro.ui.theme.Blue
import com.mindwave.pro.ui.theme.Cyan
import com.mindwave.pro.ui.theme.Good
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import com.mindwave.pro.viewmodel.MindWaveViewModel
import com.mindwave.pro.wellness.BreathPatterns
import com.mindwave.pro.wellness.Narrator
import com.mindwave.pro.wellness.Scripts
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun MeditationScreen(vm: MindWaveViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val localPlaying by vm.localPlaying.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var name = "Local audio"
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) name = c.getString(idx)
                }
            } catch (_: Exception) {
            }
            if (!vm.playLocalAudio(uri, name)) {
                Toast.makeText(context, "This file could not be played", Toast.LENGTH_SHORT).show()
            }
        }
    }

    ScreenScaffold("Meditation & Relaxation", onBack, "Guided sessions with offline voice narration") {
        SectionTitle("Breathing")
        NavTile("Breathing exercises", "Box, 4-7-8, coherent and calming patterns", Good, { go("breathing") }, Modifier.fillMaxWidth())

        SectionTitle("Guided sessions")
        Scripts.all.forEach { s ->
            NavTile(s.title, "${s.category} · about ${s.approxMinutes} min · ${s.description}", Purple,
                { go("guided/${s.id}") }, Modifier.fillMaxWidth())
        }

        SectionTitle("Your own audio")
        InfoCard {
            Text("Play a meditation track, music or recording stored on this device.", color = TextDim)
            if (localPlaying != null) {
                Text("Playing: $localPlaying", color = TextMain)
                BigButton("Stop", { vm.stopLocalAudio() }, Modifier.fillMaxWidth(), color = Bad)
            } else {
                BigButton("Choose audio file", {
                    try {
                        picker.launch(arrayOf("audio/*"))
                    } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No file picker available on this device", Toast.LENGTH_LONG).show()
                    }
                }, Modifier.fillMaxWidth())
            }
        }
        Disclaimer(
            "Mindfulness meditation has relatively strong evidence for small-to-moderate improvements in attention and " +
                "executive function. Self-hypnosis-style scripts here are relaxation exercises, not clinical hypnotherapy."
        )
    }
}

@Composable
fun BreathingScreen(vm: MindWaveViewModel, onBack: () -> Unit) {
    var patternIndex by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var phaseLabel by remember { mutableStateOf("Ready") }
    var secondsLeft by remember { mutableIntStateOf(0) }
    var cycles by remember { mutableIntStateOf(0) }
    var targetMinutes by remember { mutableIntStateOf(3) }
    var withSound by remember { mutableStateOf(false) }
    var startedAt by remember { mutableLongStateOf(0L) }
    val scale = remember { Animatable(0.4f) }
    val pattern = BreathPatterns.all[patternIndex]

    fun finish() {
        if (startedAt > 0) {
            vm.logActivity("Breathing", pattern.name, ((System.currentTimeMillis() - startedAt) / 1000).toInt())
            startedAt = 0
        }
        running = false
        phaseLabel = "Done"
    }

    LaunchedEffect(running, patternIndex) {
        if (!running) return@LaunchedEffect
        startedAt = System.currentTimeMillis()
        cycles = 0
        val endAt = System.currentTimeMillis() + targetMinutes * 60_000L
        while (isActive && System.currentTimeMillis() < endAt) {
            for ((label, secs) in pattern.phases) {
                phaseLabel = label
                val target = when {
                    label.startsWith("Breathe in") -> 1f
                    label.startsWith("Breathe out") -> 0.4f
                    else -> scale.value
                }
                secondsLeft = secs
                coroutineScope {
                    launch {
                        for (s in secs downTo 1) { secondsLeft = s; delay(1000) }
                    }
                    scale.animateTo(target, tween(secs * 1000, easing = LinearEasing))
                }
            }
            cycles++
        }
        finish()
    }

    DisposableEffect(Unit) { onDispose { if (running) finish() } }

    ScreenScaffold("Breathing", onBack, pattern.description) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BreathPatterns.all.forEachIndexed { i, p ->
                ChipButton(p.name, i == patternIndex, { if (!running) patternIndex = i })
            }
        }
        Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxWidth().height(280.dp)) {
                val r = size.minDimension / 2 * scale.value
                drawCircle(Brush.radialGradient(listOf(Purple, Blue.copy(alpha = 0.2f)), center, r.coerceAtLeast(1f)), r, center)
                drawCircle(Cyan.copy(alpha = 0.6f), size.minDimension / 2, center, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
            }
            androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(phaseLabel, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = TextMain, textAlign = TextAlign.Center)
                if (running) Text("$secondsLeft", fontSize = 40.sp, color = TextMain)
            }
        }
        Text("Cycles completed: $cycles", color = TextDim)
        Text("Duration", color = TextDim)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 3, 5, 10).forEach { m -> ChipButton("$m min", targetMinutes == m, { if (!running) targetMinutes = m }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Play calm background sound", color = TextDim, modifier = Modifier.weight(1f))
            Switch(checked = withSound, onCheckedChange = { withSound = it }, modifier = Modifier.focusRing())
        }
        if (!running) {
            BigButton("Start", {
                if (withSound) Presets.byId("stress_relief")?.let { vm.playPreset(it, targetMinutes + 1) }
                running = true
            }, Modifier.fillMaxWidth())
        } else {
            BigButton("Stop", {
                finish()
                if (withSound) vm.stopSound()
            }, Modifier.fillMaxWidth(), color = Bad)
        }
        Disclaimer("Slow breathing with a longer exhale is a well-studied relaxation technique. Stop if you feel light-headed.")
    }
}

@Composable
fun GuidedSessionScreen(vm: MindWaveViewModel, scriptId: String?, onBack: () -> Unit) {
    val script = Scripts.byId(scriptId) ?: Scripts.all.first()
    val context = LocalContext.current
    val narrator = remember { Narrator(context) }
    var running by remember { mutableStateOf(false) }
    var lineIndex by remember { mutableIntStateOf(-1) }
    var withSound by remember { mutableStateOf(script.backgroundPresetId != null) }
    var voiceOn by remember { mutableStateOf(true) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var finished by remember { mutableStateOf(false) }

    fun log() {
        if (startedAt > 0) {
            vm.logActivity("Guided", script.title, ((System.currentTimeMillis() - startedAt) / 1000).toInt())
            startedAt = 0
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            log()
            narrator.shutdown()
        }
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        startedAt = System.currentTimeMillis()
        finished = false
        delay(800)
        for ((i, line) in script.lines.withIndex()) {
            lineIndex = i
            if (voiceOn) narrator.speak(line.text) else delay(1500L + line.text.length * 55L)
            delay(line.pauseSec * 1000L)
        }
        log()
        finished = true
        running = false
        if (withSound) vm.stopSound()
    }

    ScreenScaffold(script.title, onBack, "${script.category} · about ${script.approxMinutes} min") {
        Text(script.description, color = TextDim)
        WaveformView(running, 6.0, height = 70.dp)
        InfoCard {
            val text = when {
                finished -> "Session complete. Take a moment before getting up."
                lineIndex >= 0 -> script.lines[lineIndex].text
                else -> "Press Start when you are comfortable."
            }
            Text(text, fontSize = 22.sp, color = TextMain, lineHeight = 30.sp)
            if (running) ProgressBar((lineIndex + 1f) / script.lines.size)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Voice narration (text-to-speech)", color = TextDim, modifier = Modifier.weight(1f))
            Switch(checked = voiceOn, onCheckedChange = { if (!running) voiceOn = it }, modifier = Modifier.focusRing())
        }
        if (script.backgroundPresetId != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Background sound: ${Presets.byId(script.backgroundPresetId)?.name}", color = TextDim, modifier = Modifier.weight(1f))
                Switch(checked = withSound, onCheckedChange = { if (!running) withSound = it }, modifier = Modifier.focusRing())
            }
        }
        if (!running) {
            BigButton(if (finished) "Start again" else "Start", {
                if (withSound) Presets.byId(script.backgroundPresetId)?.let {
                    vm.play(it.config.copy(durationMinutes = script.approxMinutes + 2, masterVolume = it.config.masterVolume * 0.6), it.name)
                }
                lineIndex = -1
                running = true
            }, Modifier.fillMaxWidth())
        } else {
            BigButton("Stop", {
                narrator.stop()
                running = false
                log()
                if (withSound) vm.stopSound()
            }, Modifier.fillMaxWidth(), color = Bad)
        }
        Disclaimer("Narration uses your device's offline text-to-speech voice. You stay aware and in control throughout.")
    }
}
