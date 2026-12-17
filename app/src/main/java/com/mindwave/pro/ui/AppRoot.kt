@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.mindwave.pro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mindwave.pro.training.Domain
import com.mindwave.pro.ui.theme.Background
import com.mindwave.pro.ui.theme.Navy
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import com.mindwave.pro.viewmodel.MindWaveViewModel

@Composable
fun MindWaveRoot(vm: MindWaveViewModel, onKeepScreenOn: (Boolean) -> Unit) {
    val nav = rememberNavController()
    val engineState by vm.engine.state.collectAsStateWithLifecycle()
    val safetyAccepted by vm.settings.safetyAccepted.collectAsStateWithLifecycle()
    val largeMode by vm.settings.largeTvMode.collectAsStateWithLifecycle()
    val lastSession by vm.lastSessionId.collectAsStateWithLifecycle()

    LaunchedEffect(engineState.playing) { onKeepScreenOn(engineState.playing) }

    val density = LocalDensity.current
    val scaled = if (largeMode) Density(density.density * 1.15f, density.fontScale * 1.2f) else density

    CompositionLocalProvider(LocalDensity provides scaled) {
        Scaffold(
            containerColor = Background,
            bottomBar = {
                if (engineState.playing) {
                    NowPlayingBar(
                        label = engineState.label,
                        elapsed = engineState.elapsedSec,
                        total = engineState.totalSec,
                        beat = engineState.currentBeatHz,
                        paused = engineState.paused,
                        onPause = { if (engineState.paused) vm.engine.resume() else vm.engine.pause() },
                        onStop = { vm.stopSound() },
                        onOpen = { nav.navigate("lab") { launchSingleTop = true } }
                    )
                }
            }
        ) { padding ->
            NavHost(nav, startDestination = "home", modifier = Modifier.padding(padding).fillMaxSize()) {
                val back: () -> Unit = { nav.popBackStack() }
                val go: (String) -> Unit = { nav.navigate(it) }
                composable("home") { DashboardScreen(vm, go) }
                composable("lab") { FrequencyScreen(vm, null, back) }
                composable("lab/{presetId}") { FrequencyScreen(vm, it.arguments?.getString("presetId"), back) }
                composable("wellness") { MeditationScreen(vm, go, back) }
                composable("breathing") { BreathingScreen(vm, back) }
                composable("guided/{scriptId}") { GuidedSessionScreen(vm, it.arguments?.getString("scriptId"), back) }
                composable("training") { BrainTrainingScreen(vm, go, back) }
                composable("exercise/{domain}") {
                    val d = Domain.values().firstOrNull { d -> d.name == it.arguments?.getString("domain") } ?: Domain.ATTENTION
                    ExerciseScreen(vm, d, go, back)
                }
                composable("experiment") { ExperimentScreen(vm, go, back) }
                composable("analytics") { AnalyticsScreen(vm, go, back) }
                composable("sleep") { SleepScreen(vm, go, back) }
                composable("science") { ScienceScreen(back) }
                composable("settings") { SettingsScreen(vm, back) }
                composable("learning") { LearningScreen(vm, back) }
                composable("movement") { MovementScreen(vm, back) }
                composable("readiness") { ReadinessScreen(vm, go, back) }
            }
        }

        if (!safetyAccepted) {
            AlertDialog(
                onDismissRequest = {},
                title = { Text("Before you start") },
                text = {
                    Text(
                        "• Keep the volume low. MindWave limits output, but your device volume also matters.\n" +
                            "• Binaural beats need stereo headphones.\n" +
                            "• Stop if you feel discomfort, dizziness or headache.\n" +
                            "• Do not listen while driving or operating machinery.\n" +
                            "• If you have epilepsy, a seizure disorder or a heart condition, ask a doctor first.\n" +
                            "• MindWave is a wellness and practice tool. It does not diagnose or treat any condition " +
                            "and does not guarantee intelligence improvement. Practice scores are not IQ tests.\n" +
                            "• All your data stays on this device."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { vm.settings.acceptSafety() }, modifier = Modifier.focusRing()) {
                        Text("I understand")
                    }
                }
            )
        }

        val sid = lastSession
        if (sid != null && safetyAccepted) {
            AlertDialog(
                onDismissRequest = { vm.dismissRating() },
                title = { Text("How did that session feel?") },
                text = { Text("Rate how relaxed or focused you felt (1 = not at all, 5 = very). This is saved to your progress history.") },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..5).forEach { r ->
                            TextButton(onClick = { vm.rateSession(sid, r) }, modifier = Modifier.focusRing()) {
                                Text("$r", fontSize = 18.sp)
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { vm.dismissRating() }, modifier = Modifier.focusRing()) { Text("Skip") }
                }
            )
        }
    }
}

@Composable
private fun NowPlayingBar(
    label: String,
    elapsed: Int,
    total: Int,
    beat: Double,
    paused: Boolean,
    onPause: () -> Unit,
    onStop: () -> Unit,
    onOpen: () -> Unit
) {
    Column(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (total > 0) ProgressBar(elapsed.toFloat() / total, color = Purple)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(label, color = TextMain, fontWeight = FontWeight.SemiBold, maxLines = 1)
                val time = if (total > 0) "${formatTime(elapsed)} / ${formatTime(total)}" else formatTime(elapsed)
                Text("$time · beat %.1f Hz".format(beat), color = TextDim, fontSize = 12.sp)
            }
            TextButton(onClick = onOpen, modifier = Modifier.focusRing()) { Text("Lab") }
            Spacer(Modifier.width(4.dp))
            TextButton(onClick = onPause, modifier = Modifier.focusRing()) { Text(if (paused) "Resume" else "Pause") }
            TextButton(onClick = onStop, modifier = Modifier.focusRing()) { Text("Stop") }
        }
    }
}
