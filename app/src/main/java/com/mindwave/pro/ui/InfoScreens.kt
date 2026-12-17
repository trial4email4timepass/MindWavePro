@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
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
import com.mindwave.pro.audio.Presets
import com.mindwave.pro.training.Domain
import com.mindwave.pro.training.Experiments
import com.mindwave.pro.training.Verdict
import com.mindwave.pro.ui.theme.Bad
import com.mindwave.pro.ui.theme.Cyan
import com.mindwave.pro.ui.theme.Good
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import com.mindwave.pro.ui.theme.Warn
import com.mindwave.pro.viewmodel.MindWaveViewModel

// ================================================================ Personal experiment engine

@Composable
fun ExperimentScreen(vm: MindWaveViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val results by vm.results.collectAsStateWithLifecycle()
    var expKey by remember { mutableStateOf(Experiments.SOUND.key) }
    var domain by remember { mutableStateOf(Domain.ATTENTION) }
    var presetId by remember { mutableStateOf("focus") }
    val def = Experiments.all.first { it.key == expKey }
    val runsKey = def.key + "_" + domain.name
    val runs = vm.settings.experimentRuns(runsKey)
    val next = Experiments.conditionFor(def, runs)
    val measurable = Domain.values().filter { !it.selfReported }

    ScreenScaffold("Personal experiments", onBack, "Find out what actually works for you") {
        Text("Each run alternates the condition automatically, so practice effects and time of day are spread across conditions. " +
            "This is a personal exploratory experiment, not a clinical trial.", color = TextDim, fontSize = 13.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Experiments.all.forEach { e -> ChipButton(e.title, e.key == expKey, { expKey = e.key }) }
        }
        Text(def.description, color = TextMain)
        Text("Test with", color = TextDim)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            measurable.forEach { d -> ChipButton(d.title, d == domain, { domain = d }) }
        }
        if (def == Experiments.SOUND) {
            Text("Sound programme to test", color = TextDim)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("focus", "relaxation", "memory", "gamma", "tone_432", "brown").forEach { id ->
                    Presets.byId(id)?.let { p -> ChipButton(p.name, presetId == id, { presetId = id }) }
                }
            }
        }

        InfoCard {
            Text("Run ${runs + 1} · next condition", color = TextDim)
            Text(def.conditionLabels[next] ?: next, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Cyan)
            when (next) {
                "sound" -> Text("The sound starts now. Listen for about 2 minutes with headphones, then begin the test. It keeps playing during the test.", color = TextMain)
                "neutral" -> Text("Neutral pink noise starts now as the control condition.", color = TextMain)
                "silence" -> Text("No sound. Any playing sound will be stopped.", color = TextMain)
                "breath" -> Text("Do the 2-minute breathing exercise first, then come back and start the test.", color = TextMain)
                else -> Text("Start the test straight away.", color = TextMain)
            }
            if (next == "breath") BigButton("Open breathing (2 min)", { go("breathing") }, Modifier.fillMaxWidth(), color = Good)
            BigButton("Start this run", {
                when (next) {
                    "sound" -> Presets.byId(presetId)?.let { vm.playPreset(it, 20) }
                    "neutral" -> Presets.byId("silence_control")?.let { vm.playPreset(it, 20) }
                    "silence" -> vm.stopSound()
                }
                vm.pendingCondition = if (next == "sound") "sound:" + (Presets.byId(presetId)?.name ?: presetId) else next
                vm.pendingExperimentKey = def.key
                go("exercise/${domain.name}")
            }, Modifier.fillMaxWidth())
        }

        SectionTitle("Results for ${domain.title}")
        val mine = results.filter { it.domain == domain.name && it.condition.isNotEmpty() }
        val groups = mine.groupBy { if (it.condition.startsWith("sound:")) "sound" else it.condition }
        val control = if (def == Experiments.SOUND) "silence" else "nobreath"
        val controlAcc = groups[control].orEmpty().map { it.accuracy }
        val controlStats = Experiments.stats(control, controlAcc, groups[control].orEmpty().map { it.avgReactionMs })
        InfoCard {
            def.conditions.forEach { c ->
                val list = groups[c].orEmpty()
                val st = Experiments.stats(c, list.map { it.accuracy }, list.map { it.avgReactionMs })
                Text("${def.conditionLabels[c]}: " + if (st.n == 0) "no runs yet" else
                    "${(st.meanAccuracy * 100).toInt()}% accuracy, ${st.meanReactionMs.toInt()} ms (n=${st.n})", color = TextMain)
            }
            def.conditions.filter { it != control }.forEach { c ->
                val list = groups[c].orEmpty()
                val testStats = Experiments.stats(c, list.map { it.accuracy }, list.map { it.avgReactionMs })
                val r = Experiments.compare(testStats, list.map { it.accuracy }, controlStats, controlAcc)
                Text("${def.conditionLabels[c]} vs ${def.conditionLabels[control]}: ${r.verdict.label}" +
                    if (r.verdict != Verdict.INSUFFICIENT) " (effect size %.2f)".format(r.effectSize) else "",
                    fontWeight = FontWeight.SemiBold,
                    color = when (r.verdict) { Verdict.HELPS -> Good; Verdict.HURTS -> Bad; Verdict.NO_DIFFERENCE -> Cyan; else -> Warn })
            }
            Disclaimer("Needs at least 3 runs per condition. Effect size ≥ 0.5 is labelled as a difference. Small samples can mislead – " +
                "keep alternating and check again after more runs.")
        }
    }
}

// ================================================================ Science & safety

private data class Evidence(val title: String, val level: String, val text: String)

private val evidence = listOf(
    Evidence("Binaural beats & brainwave entrainment", "Mixed / inconsistent",
        "A 2023 systematic review of 14 EEG studies found inconsistent support for brainwave entrainment. A meta-analysis " +
            "(Garcia-Argibay et al., 2019) reported small overall effects on cognition, anxiety and pain, with large differences " +
            "between studies. A large 2023 study even found worse fluid-reasoning performance with beats under its conditions. " +
            "In MindWave, sound is optional and you can test it on yourself."),
    Evidence("40 Hz gamma stimulation", "Experimental",
        "40 Hz light-and-sound stimulation can produce measurable EEG responses during exposure, but a controlled single-session " +
            "study found no significant improvement in attention or memory. Offered as a research mode only."),
    Evidence("432 Hz and 528 Hz", "Alternative – not established",
        "There is no reliable evidence that these frequencies improve health or intelligence. They are offered as listening options."),
    Evidence("Mindfulness meditation", "Relatively strong",
        "A 2023 meta-analysis of 111 randomised trials reported small-to-moderate improvements in executive attention, working-memory " +
            "accuracy, inhibitory control and cognitive flexibility, but not in processing speed or episodic memory."),
    Evidence("Cognitive training", "Specific benefits",
        "The ACTIVE trial found improvements in the abilities people trained, some lasting years. Meta-analyses of working-memory " +
            "training (e.g. Melby-Lervåg et al., 2016) found little transfer to general intelligence. Hence MindWave trains specific skills " +
            "and links them to your real-life goals."),
    Evidence("Retrieval practice & spacing", "Strong",
        "Self-testing (e.g. Roediger & Karpicke, 2006) and spaced review are among the most consistently supported learning methods. " +
            "This is the Learning engine."),
    Evidence("Physical activity", "Moderate",
        "Meta-analyses link regular aerobic and mixed exercise to small improvements in executive function across ages. " +
            "This is why Movement snacks are in the daily plan."),
    Evidence("Multidomain lifestyle programmes", "Promising",
        "The FINGER trial (Lancet, 2015) found that combining exercise, cognitive training, diet and health monitoring improved " +
            "cognition in at-risk older adults. The Daily Plan combines several of these elements."),
    Evidence("Sleep", "Strong",
        "Sleep restriction impairs attention, executive function and memory encoding and consolidation (meta-analyses 2023–2024)."),
    Evidence("Metacognition", "Emerging",
        "Confidence calibration can improve with feedback. MindWave measures it in Reasoning and Verbal exercises."),
    Evidence("Slow breathing", "Moderate",
        "Slow, paced breathing (about 6 breaths per minute) is associated with increased relaxation and reduced arousal (Zaccaro et al., 2018).")
)

@Composable
fun ScienceScreen(onBack: () -> Unit) {
    ScreenScaffold("Science & Safety", onBack, "What the evidence does and does not show") {
        InfoCard {
            Text("The honest summary", fontWeight = FontWeight.Bold, color = TextMain, fontSize = 18.sp)
            Text("No app has been shown to reliably raise general intelligence (IQ), and no sound frequency has been proven to make " +
                "you smarter. What the evidence does support: practising specific skills, learning with retrieval and spacing, " +
                "regular movement, good sleep and mindfulness. MindWave combines these and measures your own results.", color = TextMain)
        }
        evidence.forEach { e ->
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(e.title, fontWeight = FontWeight.SemiBold, color = TextMain, modifier = Modifier.weight(1f))
                    Text(e.level, color = Cyan, fontSize = 12.sp)
                }
                Text(e.text, color = TextDim, fontSize = 14.sp)
            }
        }
        SectionTitle("Safety")
        InfoCard {
            Text("• Output volume is capped; set your own limit in Settings.\n" +
                "• Stop if you feel discomfort, dizziness or headache.\n" +
                "• Do not use while driving or operating machinery.\n" +
                "• Ask a doctor first if you have epilepsy, a seizure disorder or a heart condition.\n" +
                "• MindWave does not diagnose or treat any medical or mental-health condition.\n" +
                "• It does not read brainwaves – that would need EEG hardware.", color = TextMain)
        }
        SectionTitle("Key references")
        Text("Garcia-Argibay M. et al. (2019) Psychological Research 83:357–372 · Ingendoh R. et al. (2023) PLOS ONE · " +
            "Mindfulness & cognition meta-analysis (2023, 111 RCTs) · Rebok G. et al. (2014) ACTIVE 10-year follow-up, JAGS · " +
            "Melby-Lervåg M., Redick T., Hulme C. (2016) Perspectives on Psychological Science · Roediger H. & Karpicke J. (2006) " +
            "Psychological Science · Ngandu T. et al. (2015) FINGER, Lancet · Zaccaro A. et al. (2018) Frontiers in Human Neuroscience · " +
            "National Institute on Aging: Cognitive health resources.", color = TextDim, fontSize = 12.sp)
    }
}

// ================================================================ Settings

@Composable
fun SettingsScreen(vm: MindWaveViewModel, onBack: () -> Unit) {
    val maxVol by vm.settings.maxVolume.collectAsStateWithLifecycle()
    val large by vm.settings.largeTvMode.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    ScreenScaffold("Settings", onBack) {
        SectionTitle("Safety")
        InfoCard {
            SliderRow("Maximum output volume", "${(maxVol * 100).toInt()}%", maxVol, 0.1f..1f, 0.05f, { vm.settings.setMaxVolume(it) })
            Disclaimer("This caps MindWave's own output. Your device volume still applies on top. Lower is safer.")
        }
        SectionTitle("Display")
        InfoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column2("Large TV mode", "Bigger text and controls for TVs and TV boxes", Modifier.weight(1f))
                Switch(checked = large, onCheckedChange = { vm.settings.setLargeTvMode(it) }, modifier = Modifier.focusRing())
            }
        }
        SectionTitle("Your data")
        InfoCard {
            Text("Everything is stored only on this device. Nothing is uploaded. No account is needed.", color = TextMain)
            BigButton("Delete all my data", { confirmDelete = true }, Modifier.fillMaxWidth(), color = Bad)
        }
        SectionTitle("About")
        Text("MindWave Pro 1.0 · works offline", color = TextDim)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete all data?") },
            text = { Text("This permanently removes all sessions, scores, sleep diary, check-ins, learning cards and saved presets. It cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { vm.clearAllData(); confirmDelete = false }, modifier = Modifier.focusRing()) {
                    Text("Delete everything", color = Bad)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }, modifier = Modifier.focusRing()) { Text("Cancel") } }
        )
    }
}

@Composable
private fun Column2(title: String, sub: String, modifier: Modifier) {
    androidx.compose.foundation.layout.Column(modifier) {
        Text(title, color = TextMain)
        Text(sub, color = TextDim, fontSize = 12.sp)
    }
}
