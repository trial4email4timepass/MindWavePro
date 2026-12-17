@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mindwave.pro.data.CardEntity
import com.mindwave.pro.data.CheckInEntity
import com.mindwave.pro.training.Grade
import com.mindwave.pro.training.Readiness
import com.mindwave.pro.training.ReadinessInput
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
import com.mindwave.pro.wellness.MovementRoutines
import com.mindwave.pro.wellness.Narrator
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

// ================================================================ Readiness check

@Composable
fun ReadinessScreen(vm: MindWaveViewModel, go: (String) -> Unit, onBack: () -> Unit) {
    val checkIns by vm.checkIns.collectAsStateWithLifecycle()
    val sleep by vm.sleepEntries.collectAsStateWithLifecycle()
    var step by remember { mutableIntStateOf(0) }
    var mood by remember { mutableIntStateOf(3) }
    var stress by remember { mutableIntStateOf(4) }
    var sleepQ by remember { mutableIntStateOf(sleep.firstOrNull { it.date == LocalDate.now().toString() }?.quality ?: 0) }
    val rts = remember { mutableStateListOf<Long>() }
    var falseStarts by remember { mutableIntStateOf(0) }
    var waiting by remember { mutableStateOf(true) }
    var goAt by remember { mutableLongStateOf(0L) }
    var trialKey by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<CheckInEntity?>(null) }
    val trials = 8

    ScreenScaffold("Readiness check", onBack, "About 60 seconds · decides whether today is a push or recover day") {
        when (step) {
            0 -> {
                InfoCard {
                    Text("Mood right now", color = TextDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1 Low", "2", "3 OK", "4", "5 Great").forEachIndexed { i, l -> ChipButton(l, mood == i + 1, { mood = i + 1 }) }
                    }
                    SliderRow("Stress (0–10)", "$stress", stress.toFloat(), 0f..10f, 1f, { stress = it.toInt() })
                    Text("Last night's sleep quality", color = TextDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { q -> ChipButton("$q", sleepQ == q, { sleepQ = q }) }
                    }
                }
                BigButton("Next: reaction test", { step = 1 }, Modifier.fillMaxWidth())
            }
            1 -> {
                LaunchedEffect(trialKey) {
                    waiting = true
                    delay(Random.nextLong(1500, 3800))
                    waiting = false
                    goAt = System.currentTimeMillis()
                }
                Text("Tap as soon as the button turns green. ${rts.size}/$trials", color = TextDim)
                BigButton(if (waiting) "Wait…" else "TAP!", {
                    if (waiting) {
                        falseStarts++
                        trialKey++
                    } else {
                        rts.add(System.currentTimeMillis() - goAt)
                        if (rts.size >= trials) {
                            val baseline = checkIns.map { it.reactionMs }.filter { it > 0 }.take(10)
                            val med = Readiness.median(rts.toList())
                            val score = Readiness.score(ReadinessInput(mood, stress, sleepQ, med, falseStarts,
                                if (baseline.size >= 3) Readiness.median(baseline) else null))
                            val label = Readiness.label(score)
                            val c = CheckInEntity(timestamp = System.currentTimeMillis(), mood = mood, stress = stress,
                                sleepQuality = sleepQ, reactionMs = med, falseStarts = falseStarts, readiness = score, label = label)
                            vm.saveCheckIn(c)
                            result = c
                            step = 2
                        } else trialKey++
                    }
                }, Modifier.fillMaxWidth().height(180.dp), color = if (waiting) SurfaceHigh else Good)
                Text("False starts: $falseStarts", color = TextDim)
            }
            else -> {
                val r = result
                if (r != null) {
                    InfoCard {
                        Text("Readiness ${r.readiness}/100", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TextMain)
                        Text(r.label.uppercase(), fontSize = 22.sp, fontWeight = FontWeight.Bold,
                            color = when (r.label) { "Push" -> Good; "Normal" -> Cyan; else -> Warn })
                        Text(Readiness.advice(r.label), color = TextMain)
                        Text("Median reaction ${r.reactionMs} ms · false starts ${r.falseStarts}", color = TextDim)
                        if (checkIns.count { it.reactionMs > 0 } < 4)
                            Text("Your personal reaction-time baseline builds over the first few check-ins.", color = TextDim, fontSize = 12.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        BigButton("Today's plan", { go("home") }, Modifier.weight(1f))
                        BigButton(if (r.label == "Recover") "Breathing" else "Train", {
                            go(if (r.label == "Recover") "breathing" else "training")
                        }, Modifier.weight(1f), color = Purple)
                    }
                }
                Disclaimer("A quick self-check, not a medical or psychological assessment.")
            }
        }
    }
}

// ================================================================ Movement snacks

@Composable
fun MovementScreen(vm: MindWaveViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val narrator = remember { Narrator(context) }
    var routineId by remember { mutableStateOf<String?>(null) }
    var moveIndex by remember { mutableIntStateOf(0) }
    var remaining by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var voice by remember { mutableStateOf(true) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var done by remember { mutableStateOf(false) }

    fun log() {
        val r = MovementRoutines.byId(routineId)
        if (startedAt > 0 && r != null) {
            vm.logActivity("Movement", r.title, ((System.currentTimeMillis() - startedAt) / 1000).toInt())
        }
        startedAt = 0
    }

    DisposableEffect(Unit) { onDispose { log(); narrator.shutdown() } }

    val routine = MovementRoutines.byId(routineId)
    LaunchedEffect(routineId) {
        val r = MovementRoutines.byId(routineId) ?: return@LaunchedEffect
        startedAt = System.currentTimeMillis()
        done = false
        for ((i, m) in r.moves.withIndex()) {
            moveIndex = i
            remaining = m.seconds
            if (voice) narrator.speak("${m.name}. ${m.cue}")
            while (remaining > 0) {
                delay(1000)
                if (!paused) remaining--
            }
        }
        if (voice) narrator.speak("Well done. Routine complete.")
        log()
        done = true
    }

    ScreenScaffold("Movement snacks", {
        if (routineId != null) { log(); routineId = null } else onBack()
    }, "Short activity breaks – regular movement supports executive function") {
        if (routine == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Voice coaching", color = TextDim, modifier = Modifier.weight(1f))
                Switch(checked = voice, onCheckedChange = { voice = it }, modifier = Modifier.focusRing())
            }
            MovementRoutines.all.forEach { r ->
                NavTile(r.title, "${r.position} · ${r.totalSeconds / 60} min · ${r.description}", Good,
                    { paused = false; routineId = r.id }, Modifier.fillMaxWidth())
            }
            Disclaimer("Move only within a comfortable, pain-free range. If you have a medical condition or limited mobility, " +
                "check with your doctor or physiotherapist which movements are right for you.")
        } else {
            val m = routine.moves[moveIndex]
            InfoCard {
                Text(if (done) "Routine complete" else "Move ${moveIndex + 1} / ${routine.moves.size}", color = TextDim)
                Text(if (done) "Well done!" else m.name, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = TextMain)
                if (!done) {
                    Text(m.cue, color = TextMain, fontSize = 18.sp)
                    Text("$remaining s", fontSize = 48.sp, color = Cyan, fontWeight = FontWeight.Bold)
                    ProgressBar(1f - remaining.toFloat() / m.seconds)
                }
            }
            if (!done) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(if (paused) "Resume" else "Pause", { paused = !paused }, Modifier.weight(1f), color = Purple)
                    BigButton("Skip move", { remaining = 0 }, Modifier.weight(1f), color = SurfaceHigh)
                }
                BigButton("Stop", { narrator.stop(); log(); routineId = null }, Modifier.fillMaxWidth(), color = Bad)
            } else {
                BigButton("Back to routines", { routineId = null }, Modifier.fillMaxWidth())
            }
        }
    }
}

// ================================================================ Learning engine (spaced retrieval) + teach-back

private val starterDeck = listOf(
    "What is retrieval practice?" to "Recalling information from memory (self-testing) instead of re-reading. One of the best-supported ways to remember more.",
    "What is spaced practice?" to "Spreading reviews out over days instead of cramming. Each review just before forgetting strengthens memory.",
    "What is interleaving?" to "Mixing different types of problems in one session, which improves telling them apart.",
    "Why does sleep matter for learning?" to "Sleep supports memory consolidation; sleep loss impairs both learning new material and recall.",
    "What is elaboration?" to "Explaining how and why ideas connect, in your own words and with examples.",
    "What is the protégé effect?" to "Explaining or teaching material to someone else deepens your own understanding."
)

@Composable
fun LearningScreen(vm: MindWaveViewModel, onBack: () -> Unit) {
    val cards by vm.cards.collectAsStateWithLifecycle()
    val reviewedToday by vm.reviewsToday.collectAsStateWithLifecycle()
    var mode by remember { mutableStateOf("home") }
    var reviewDeck by remember { mutableStateOf<String?>(null) }
    val now = System.currentTimeMillis()
    val decks = cards.groupBy { it.deck }

    ScreenScaffold("Learning engine", {
        if (mode != "home") mode = "home" else onBack()
    }, "Spaced retrieval practice – learn anything you choose") {
        when (mode) {
            "home" -> {
                val due = cards.count { it.dueAt <= now }
                InfoCard {
                    Text("$due cards due now · $reviewedToday reviewed this session", fontSize = 18.sp, color = TextMain)
                    BigButton("Review all due cards", { reviewDeck = null; mode = "review" }, Modifier.fillMaxWidth(),
                        enabled = due > 0)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton("Add cards", { mode = "add" }, Modifier.weight(1f), color = Purple)
                    BigButton("Teach it back", { mode = "teach" }, Modifier.weight(1f), color = Cyan)
                }
                SectionTitle("Decks")
                if (decks.isEmpty()) {
                    Text("No cards yet. Add things you genuinely want to learn: vocabulary, names, exam notes, verses, facts.",
                        color = TextDim)
                    BigButton("Add starter deck: How learning works", {
                        starterDeck.forEach { (f, b) -> vm.addCard("Learning science", f, b) }
                    }, Modifier.fillMaxWidth(), color = SurfaceHigh)
                }
                decks.forEach { (deck, list) ->
                    val d = list.count { it.dueAt <= now }
                    NavTile(deck, "${list.size} cards · $d due · ${list.count { it.intervalDays >= 21 }} well learned", Blue,
                        { reviewDeck = deck; mode = "review" }, Modifier.fillMaxWidth())
                    TextButton(onClick = { vm.deleteDeck(deck) }, modifier = Modifier.focusRing()) { Text("Delete deck “$deck”", color = Bad) }
                }
                Disclaimer("Retrieval practice and spacing are among the most consistently supported learning methods in " +
                    "cognitive psychology. Gains are in what you study, not general IQ.")
            }
            "review" -> ReviewSession(vm, cards.filter { it.dueAt <= now && (reviewDeck == null || it.deck == reviewDeck) }) { mode = "home" }
            "add" -> AddCards(vm, decks.keys.toList())
            else -> TeachBack(vm)
        }
    }
}

@Composable
private fun ReviewSession(vm: MindWaveViewModel, due: List<CardEntity>, onDone: () -> Unit) {
    val queue = remember { due.shuffled().toMutableList() }
    var index by remember { mutableIntStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    if (index >= queue.size) {
        InfoCard {
            Text("Review complete", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = TextMain)
            Text("Cards you found hard will come back sooner. Short daily sessions work best.", color = TextDim)
        }
        BigButton("Done", onDone, Modifier.fillMaxWidth())
        return
    }
    val c = queue[index]
    Text("${index + 1} / ${queue.size} · ${c.deck}", color = TextDim)
    InfoCard {
        Text(c.front, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = TextMain)
        if (revealed) Text(c.back, fontSize = 20.sp, color = Cyan)
    }
    if (!revealed) {
        Text("Try to recall the answer before revealing it – the effort is what builds memory.", color = TextDim, fontSize = 13.sp)
        BigButton("Show answer", { revealed = true }, Modifier.fillMaxWidth())
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Grade.values().forEach { g ->
                BigButton(g.label, {
                    vm.gradeCard(c, g)
                    revealed = false
                    index++
                }, color = when (g) { Grade.AGAIN -> Bad; Grade.HARD -> Warn; Grade.GOOD -> Good; Grade.EASY -> Blue })
            }
        }
    }
}

@Composable
private fun AddCards(vm: MindWaveViewModel, existingDecks: List<String>) {
    val context = LocalContext.current
    var deck by remember { mutableStateOf(existingDecks.firstOrNull() ?: "My deck") }
    var front by remember { mutableStateOf("") }
    var back by remember { mutableStateOf("") }
    var bulk by remember { mutableStateOf("") }
    OutlinedTextField(value = deck, onValueChange = { deck = it }, label = { Text("Deck") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    if (existingDecks.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            existingDecks.forEach { d -> ChipButton(d, d == deck, { deck = d }) }
        }
    }
    OutlinedTextField(value = front, onValueChange = { front = it }, label = { Text("Question / front") }, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = back, onValueChange = { back = it }, label = { Text("Answer / back") }, modifier = Modifier.fillMaxWidth())
    BigButton("Add card", {
        if (front.isNotBlank() && back.isNotBlank()) {
            vm.addCard(deck, front, back)
            front = ""; back = ""
            Toast.makeText(context, "Card added", Toast.LENGTH_SHORT).show()
        }
    }, Modifier.fillMaxWidth())
    SectionTitle("Add many at once")
    Text("One card per line: question | answer", color = TextDim, fontSize = 13.sp)
    OutlinedTextField(value = bulk, onValueChange = { bulk = it }, label = { Text("e.g.  ਪਾਣੀ | water") },
        modifier = Modifier.fillMaxWidth().height(160.dp))
    BigButton("Add all", {
        val n = vm.addCardsBulk(deck, bulk)
        if (n > 0) bulk = ""
        Toast.makeText(context, "$n cards added", Toast.LENGTH_SHORT).show()
    }, Modifier.fillMaxWidth(), color = Purple)
}

@Composable
private fun TeachBack(vm: MindWaveViewModel) {
    val context = LocalContext.current
    val dir = remember { File(context.filesDir, "teachback").apply { mkdirs() } }
    var topic by remember { mutableStateOf("") }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var currentFile by remember { mutableStateOf<File?>(null) }
    var recStart by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableIntStateOf(0) }
    var files by remember { mutableStateOf(dir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()) }
    var rateFor by remember { mutableStateOf<File?>(null) }

    fun refresh() { files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList() }

    fun startRecording() {
        val safe = topic.ifBlank { "topic" }.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().replace(' ', '_').take(40)
        val f = File(dir, "${System.currentTimeMillis()}_$safe.m4a")
        try {
            val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setOutputFile(f.absolutePath)
            r.setMaxDuration(5 * 60 * 1000)
            r.prepare()
            r.start()
            recorder = r
            currentFile = f
            recStart = System.currentTimeMillis()
        } catch (_: Exception) {
            Toast.makeText(context, "Recording is not available on this device", Toast.LENGTH_LONG).show()
        }
    }

    fun stopRecording() {
        val r = recorder ?: return
        try { r.stop() } catch (_: Exception) {}
        r.release()
        recorder = null
        val secs = ((System.currentTimeMillis() - recStart) / 1000).toInt()
        vm.logActivity("Teach-back", topic.ifBlank { "Teach-back" }, secs)
        refresh()
        rateFor = currentFile
    }

    fun play(f: File) {
        player?.release()
        try {
            val p = MediaPlayer()
            p.setDataSource(f.absolutePath)
            p.setOnCompletionListener { it.release(); if (player === it) player = null }
            p.prepare()
            p.start()
            player = p
        } catch (_: Exception) {
            Toast.makeText(context, "Could not play this recording", Toast.LENGTH_SHORT).show()
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording()
        else Toast.makeText(context, "Microphone permission is needed to record", Toast.LENGTH_LONG).show()
    }

    LaunchedEffect(recorder) {
        while (recorder != null) { elapsed = ((System.currentTimeMillis() - recStart) / 1000).toInt(); delay(500) }
    }
    DisposableEffect(Unit) {
        onDispose {
            recorder?.let { try { it.stop() } catch (_: Exception) {}; it.release() }
            player?.release()
        }
    }

    InfoCard {
        Text("Explain a topic out loud as if teaching a friend. Then listen back and notice the gaps – that is where to study next.",
            color = TextMain)
        OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        if (recorder == null) {
            BigButton("● Record explanation", {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
                    startRecording()
                else permission.launch(Manifest.permission.RECORD_AUDIO)
            }, Modifier.fillMaxWidth(), color = Bad)
        } else {
            Text("Recording… ${formatTime(elapsed)}", color = Bad, fontSize = 20.sp)
            BigButton("■ Stop", { stopRecording() }, Modifier.fillMaxWidth())
        }
    }
    val r = rateFor
    if (r != null) {
        InfoCard(color = SurfaceHigh) {
            Text("Listen back, then rate how clearly you explained it.", color = TextMain)
            BigButton("▶ Play", { play(r) }, Modifier.fillMaxWidth(), color = Purple)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..5).forEach { n ->
                    ChipButton("$n", false, {
                        vm.logActivity("Teach-back rating", "${topic.ifBlank { "Topic" }}: clarity $n/5", 15)
                        rateFor = null
                    })
                }
            }
        }
    }
    SectionTitle("Recordings (stored only on this device)")
    if (files.isEmpty()) Text("No recordings yet.", color = TextDim)
    files.forEach { f ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(f.nameWithoutExtension.substringAfter('_').replace('_', ' ').ifBlank { "Recording" },
                color = TextMain, modifier = Modifier.weight(1f))
            TextButton(onClick = { play(f) }, modifier = Modifier.focusRing()) { Text("Play") }
            TextButton(onClick = { f.delete(); refresh() }, modifier = Modifier.focusRing()) { Text("Delete", color = Bad) }
        }
    }
}

fun hasMic(context: Context): Boolean = context.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)
