@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindwave.pro.training.AdaptiveDifficulty
import com.mindwave.pro.training.BrainCoach
import com.mindwave.pro.training.Domain
import com.mindwave.pro.training.ExerciseOutcome
import com.mindwave.pro.training.Levels
import com.mindwave.pro.training.LifeGoals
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

@Composable
fun BrainTrainingScreen(vm: MindWaveViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val results by vm.resultsLite.collectAsStateWithLifecycle()
    val goals by vm.settings.lifeGoals.collectAsStateWithLifecycle()
    val stats = remember(results) { BrainCoach.stats(results) }
    val focus = LifeGoals.focusDomains(goals)

    ScreenScaffold("Brain Training", onBack, "10 domains · adaptive difficulty · practice scores, not IQ") {
        SectionTitle("What do you want to get better at in real life?")
        Text("Training mainly improves the skill you practise, so pick goals and the coach will favour closely related exercises.",
            color = TextDim, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LifeGoals.all.forEach { g -> ChipButton(g.title, g.id in goals, { vm.settings.toggleLifeGoal(g.id) }) }
        }
        if (LifeGoals.all.any { it.id in goals && it.usesLearning }) {
            NavTile("Learning cards", "Your goals include learning – spaced retrieval practice is the best-evidenced method",
                Cyan, { go("learning") }, Modifier.fillMaxWidth())
        }

        SectionTitle("Domains")
        Domain.values().forEach { d ->
            val s = stats.first { it.domain == d }
            val level = AdaptiveDifficulty.recommendLevel(results.filter { it.domain == d.name })
            val sub = buildString {
                append(d.variants.joinToString(" · "))
                append(" · ")
                append(if (s.count == 0) "no baseline yet" else "recent ${s.recentAverage?.toInt()} · best ${s.best} · ${s.count} sessions")
                append(" · next: ${Levels.name(level)}")
                if (d in focus) append(" · ★ your goal")
            }
            NavTile(d.title, sub, if (d in focus) Warn else if (d.selfReported) Purple else Blue,
                { go("exercise/${d.name}") }, Modifier.fillMaxWidth())
        }
        Disclaimer("Gains from brain training are mostly specific to the trained task. Scores are app practice metrics and " +
            "are not validated psychological or IQ tests.")
    }
}

@Composable
fun ExerciseScreen(vm: MindWaveViewModel, domain: Domain, go: (String) -> Unit, onBack: () -> Unit) {
    val results by vm.resultsLite.collectAsStateWithLifecycle()
    val checkIns by vm.checkIns.collectAsStateWithLifecycle()
    val engineState by vm.engine.state.collectAsStateWithLifecycle()
    val domainResults = results.filter { it.domain == domain.name }
    val todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val todayCheckIn = checkIns.firstOrNull { it.timestamp >= todayStart }
    val recover = todayCheckIn?.label == "Recover"

    val recommended = remember(domainResults.size) {
        val l = AdaptiveDifficulty.recommendLevel(domainResults)
        if (recover) maxOf(1, l - 1) else l
    }
    var level by remember(domain) { mutableIntStateOf(recommended) }
    var variant by remember(domain) { mutableIntStateOf(domainResults.size % domain.variants.size) }
    var phase by remember(domain) { mutableStateOf("intro") }
    var runKey by remember { mutableIntStateOf(0) }
    var outcome by remember { mutableStateOf<ExerciseOutcome?>(null) }
    var calibration by remember { mutableStateOf(-1.0) }
    val previousBest = domainResults.maxOfOrNull { it.score }

    ScreenScaffold(domain.title, {
        if (phase == "running") phase = "intro" else onBack()
    }, if (phase == "running") "${domain.variants[variant]} · ${Levels.name(level)}" else null) {
        when (phase) {
            "intro" -> {
                InfoCard {
                    Text(domain.description, color = TextMain, fontSize = 16.sp)
                    if (domain.variants.size > 1) {
                        Text("Exercise version (rotates automatically to reduce memorising)", color = TextDim, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            domain.variants.forEachIndexed { i, v -> ChipButton(v, i == variant, { variant = i }) }
                        }
                    }
                    Text("Level (recommended: ${Levels.name(recommended)})", color = TextDim, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..3).forEach { l -> ChipButton(Levels.name(l), l == level, { level = l }) }
                    }
                    if (domainResults.isEmpty()) Text("This first attempt sets your baseline.", color = Cyan)
                    if (engineState.playing) Text("Sound playing: ${engineState.label} – this run will be tagged 'with sound'.",
                        color = Warn, fontSize = 13.sp)
                    if (vm.pendingCondition.isNotEmpty()) Text("Experiment run · condition: ${vm.pendingCondition}", color = Warn)
                }
                if (todayCheckIn != null && todayCheckIn.stress >= 7) {
                    InfoCard(color = SurfaceHigh) {
                        Text("Your stress was high at today's check-in (${todayCheckIn.stress}/10).", color = Warn)
                        Text("Stress can lower performance. A two-minute breathing reset first may help.", color = TextDim, fontSize = 13.sp)
                        BigButton("2-minute breathing reset", { go("breathing") }, Modifier.fillMaxWidth(), color = Good)
                    }
                }
                if (recover) Disclaimer("Readiness was low today, so an easier level is suggested.")
                BigButton("Start", {
                    outcome = null
                    calibration = -1.0
                    runKey++
                    phase = "running"
                }, Modifier.fillMaxWidth())
            }
            "running" -> {
                val finish: (ExerciseOutcome, Double) -> Unit = { o, c ->
                    outcome = o
                    calibration = c
                    vm.saveResult(domain, level, o, c)
                    phase = "result"
                }
                androidx.compose.runtime.key(runKey) {
                    when (domain) {
                        Domain.ATTENTION -> AttentionExercise(level, finish)
                        Domain.WORKING_MEMORY -> if (variant == 0) DigitSpanExercise(level, finish) else NBackExercise(level, finish)
                        Domain.EXECUTIVE -> if (variant == 0) StroopExercise(level, finish) else TaskSwitchExercise(level, finish)
                        Domain.SPEED -> SpeedExercise(level, finish)
                        Domain.MEMORY -> WordRecallExercise(level, finish)
                        Domain.CREATIVITY -> CreativityExercise(level, finish)
                        Domain.REASONING -> ReasoningExercise(level, finish)
                        Domain.EMOTIONAL -> EmotionalExercise(level, finish)
                        Domain.VERBAL -> VerbalExercise(level, finish)
                        Domain.SPATIAL -> if (variant == 0) RotationExercise(level, finish) else SpatialSequenceExercise(level, finish)
                    }
                }
            }
            else -> {
                val o = outcome
                if (o != null) {
                    InfoCard {
                        Text("Practice score", color = TextDim)
                        Text("${o.score}", fontSize = 56.sp, fontWeight = FontWeight.Bold, color = TextMain)
                        if (previousBest != null) {
                            val delta = o.score - previousBest
                            Text(if (delta > 0) "New personal best (+$delta)" else "Personal best: $previousBest",
                                color = if (delta > 0) Good else TextDim)
                        }
                        if (!domain.selfReported) Text("Accuracy ${(o.accuracy * 100).toInt()}%", color = TextMain)
                        if (o.avgReactionMs > 0) Text("Average response time ${o.avgReactionMs} ms", color = TextMain)
                        if (calibration >= 0) {
                            Text("Confidence calibration ${(calibration * 100).toInt()}/100", color = Cyan)
                            Text("How well your confidence matched your accuracy. Knowing what you know is a trainable skill.",
                                color = TextDim, fontSize = 12.sp)
                        }
                        Text(o.detail, color = TextDim)
                    }
                    Disclaimer("Practice score for tracking your own progress – not a validated psychological or IQ test." +
                        if (domain.selfReported) " This domain is self-reported." else "")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("Play again", {
                        variant = (variant + 1) % domain.variants.size
                        phase = "intro"
                    }, Modifier.weight(1f))
                    BigButton("Progress", { go("analytics") }, Modifier.weight(1f), color = Purple)
                }
                BigButton("Done", onBack, Modifier.fillMaxWidth(), color = SurfaceHigh)
            }
        }
    }

}
