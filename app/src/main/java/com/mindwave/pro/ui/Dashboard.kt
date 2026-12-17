@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindwave.pro.audio.Presets
import com.mindwave.pro.audio.ToneMode
import com.mindwave.pro.audio.brainwaveBand
import com.mindwave.pro.training.BrainCoach
import com.mindwave.pro.training.DailyPlan
import com.mindwave.pro.training.LifeGoals
import com.mindwave.pro.training.PlanInputs
import com.mindwave.pro.training.Levels
import com.mindwave.pro.ui.theme.Bad
import com.mindwave.pro.ui.theme.Blue
import com.mindwave.pro.ui.theme.Cyan
import com.mindwave.pro.ui.theme.Good
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.SurfaceHigh
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import com.mindwave.pro.ui.theme.Warn
import com.mindwave.pro.viewmodel.MindWaveViewModel
import java.time.LocalDate
import java.time.ZoneId

private data class Tile(val title: String, val subtitle: String, val route: String, val color: Color)

private val tiles = listOf(
    Tile("Learning Engine", "Spaced retrieval + teach it back", "learning", Cyan),
    Tile("Readiness Check", "60-second push or recover check", "readiness", Good),
    Tile("Movement Snacks", "In-bed, seated or standing routines", "movement", Good),
    Tile("Meditation", "Guided sessions, mindfulness, own audio", "wellness", Purple),
    Tile("Focus", "Beta concentration programme", "lab/focus", Blue),
    Tile("Memory", "Digit span & N-back training", "exercise/WORKING_MEMORY", Cyan),
    Tile("Reasoning", "Number-pattern problems", "exercise/REASONING", Blue),
    Tile("Creativity", "Alternative-uses challenge", "exercise/CREATIVITY", Purple),
    Tile("Stress Relief", "Paced breathing exercises", "breathing", Good),
    Tile("Sleep", "Timer, routine, diary", "sleep", Purple),
    Tile("Self Hypnosis", "Deep-relaxation script", "guided/self_hypnosis", Cyan),
    Tile("Frequency Lab", "Binaural, isochronic, noise, mixer", "lab", Blue),
    Tile("Performance", "Scores, graphs, reports", "analytics", Warn),
    Tile("Brain Training", "All 10 cognitive domains", "training", Good),
    Tile("Sound Experiment", "Test sound vs silence on you", "experiment", Bad),
    Tile("Science & Safety", "Evidence and references", "science", TextDim),
    Tile("Settings", "Volume limit, TV mode, data", "settings", TextDim)
)

@Composable
fun DashboardScreen(vm: MindWaveViewModel, go: (String) -> Unit) {
    val engineState by vm.engine.state.collectAsStateWithLifecycle()
    val results by vm.resultsLite.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val checkIns by vm.checkIns.collectAsStateWithLifecycle()
    val sleep by vm.sleepEntries.collectAsStateWithLifecycle()
    val cards by vm.cards.collectAsStateWithLifecycle()
    val reviewed by vm.reviewsToday.collectAsStateWithLifecycle()
    val goals by vm.settings.lifeGoals.collectAsStateWithLifecycle()

    var goalId by rememberSaveable { mutableStateOf(Presets.goals.first().id) }
    var minutes by rememberSaveable { mutableIntStateOf(Presets.goals.first().suggestedMinutes) }
    val goal = Presets.goals.first { it.id == goalId }
    val preset = Presets.byId(goal.presetId)

    val now = remember(results) { System.currentTimeMillis() }
    val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val todayCheck = checkIns.firstOrNull { it.timestamp >= todayStart }
    val tips = remember(results, goals, todayCheck) {
        BrainCoach.recommend(results, now, 2, LifeGoals.focusDomains(goals), todayCheck?.label)
    }
    val todaySessions = sessions.filter { it.startedAt >= todayStart }
    val plan = DailyPlan.build(
        PlanInputs(
            checkedInToday = todayCheck != null,
            readinessLabel = todayCheck?.label,
            sleepLoggedToday = sleep.any { it.date == LocalDate.now().toString() },
            movementMinutesToday = todaySessions.filter { it.type == "Movement" }.sumOf { it.durationSec } / 60,
            calmMinutesToday = todaySessions.filter { it.type == "Breathing" || it.type == "Guided" }.sumOf { it.durationSec } / 60,
            trainingToday = results.count { it.timestamp >= todayStart },
            dueCards = cards.count { it.dueAt <= System.currentTimeMillis() },
            reviewedToday = reviewed,
            coachDomain = tips.firstOrNull()?.domain
        )
    )
    val todayMinutes = sessions.filter { it.startedAt >= todayStart }.sumOf { it.durationSec } / 60
    val todayExercises = results.count { it.timestamp >= todayStart }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {

        Column {
            Text("MINDWAVE PRO", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9DB8FF), letterSpacing = 3.sp)
            Text("Sound • Mind • Performance", color = TextDim)
        }
        WaveformView(engineState.playing && !engineState.paused,
            if (engineState.playing) engineState.currentBeatHz else 6.0)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatBox("Minutes today", "$todayMinutes", Modifier.weight(1f))
            StatBox("Exercises today", "$todayExercises", Modifier.weight(1f))
            StatBox("Total sessions", "${sessions.size}", Modifier.weight(1f))
        }

        // ---------------- Daily plan
        InfoCard {
            Row {
                Text("Today's plan", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = TextMain, modifier = Modifier.weight(1f))
                Text("${plan.count { it.done }}/${plan.size}", color = Cyan, fontSize = 17.sp)
            }
            if (todayCheck != null) {
                Text("Readiness ${todayCheck.readiness}/100 · ${todayCheck.label}",
                    color = when (todayCheck.label) { "Push" -> Good; "Normal" -> Cyan; else -> Warn }, fontSize = 13.sp)
            }
            ProgressBar(plan.count { it.done }.toFloat() / plan.size)
            plan.forEach { item ->
                NavTile((if (item.done) "✓ " else "○ ") + item.title, item.detail,
                    if (item.done) Good else Blue, { go(item.route) }, Modifier.fillMaxWidth())
            }
            Disclaimer("A daily mix of sleep, movement, mindfulness, learning and training – the combination with the strongest evidence.")
        }

        // ---------------- Goal selector
        InfoCard(color = SurfaceHigh) {
            Text("What do you want to achieve?", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Presets.goals.forEach { g ->
                    ChipButton(g.title, g.id == goalId, {
                        goalId = g.id
                        minutes = g.suggestedMinutes
                    })
                }
            }
            if (preset != null) {
                Spacer(Modifier.padding(2.dp))
                Text("Recommended experimental session", color = Cyan, fontSize = 13.sp)
                val beatText = if (preset.config.toneMode == ToneMode.PURE_TONE) "%.0f Hz tone".format(preset.config.carrierHz)
                else {
                    val sweep = preset.config.sweepToBeatHz
                    if (sweep != null) "%.0f → %.0f Hz beat".format(preset.config.beatHz, sweep)
                    else "%.1f Hz beat · %s".format(preset.config.beatHz, brainwaveBand(preset.config.beatHz))
                }
                Text(preset.name, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TextMain)
                Text("$beatText · ${preset.config.toneMode.label}", color = TextDim)
                Text(preset.description, color = TextDim, fontSize = 13.sp)
                Text("Listening: " + if (preset.headphonesRequired) "stereo headphones required" else "headphones or speakers",
                    color = TextDim, fontSize = 13.sp)
                Text("Session duration", color = TextDim, fontSize = 13.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10, 20, 30, 45).forEach { m -> ChipButton("$m min", minutes == m, { minutes = m }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("Start sound", { vm.playPreset(preset, minutes) }, Modifier.weight(1f))
                    BigButton(goal.activityLabel, { go(goal.activityRoute) }, Modifier.weight(1f), color = Purple)
                }
                Disclaimer("These are exploratory presets, not validated treatments. ${preset.evidence.label}.")
            }
        }

        // ---------------- Coach
        if (tips.isNotEmpty()) {
            InfoCard {
                Text("Adaptive Brain Coach", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Cyan)
                tips.forEach { tip ->
                    Text("${tip.title} · ${Levels.name(tip.level)}", color = TextMain, fontWeight = FontWeight.SemiBold)
                    Text(tip.reason, color = TextDim, fontSize = 13.sp)
                }
                BigButton("Start: ${tips.first().domain.title}", { go("exercise/${tips.first().domain.name}") },
                    Modifier.fillMaxWidth(), color = Purple)
                Disclaimer("Recommendations are based on your own practice scores. They are not a diagnosis and do not guarantee improvement.")
            }
        }

        // ---------------- Programme tiles
        SectionTitle("Programmes")
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val cols = (maxWidth.value / 230f).toInt().coerceIn(1, 4)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { t -> NavTile(t.title, t.subtitle, t.color, { go(t.route) }, Modifier.weight(1f)) }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Disclaimer("Experimental sound settings. Not a proven intelligence treatment. Practice scores are not IQ tests.")
    }
}
