@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mindwave.pro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mindwave.pro.training.AttentionTraining
import com.mindwave.pro.training.Cell
import com.mindwave.pro.training.CreativityTraining
import com.mindwave.pro.training.EmotionalRegulation
import com.mindwave.pro.training.ExerciseOutcome
import com.mindwave.pro.training.InkColor
import com.mindwave.pro.training.MemoryTraining
import com.mindwave.pro.training.Metacognition
import com.mindwave.pro.training.NBackTraining
import com.mindwave.pro.training.ReasoningTraining
import com.mindwave.pro.training.SpatialSequenceTraining
import com.mindwave.pro.training.SpatialTraining
import com.mindwave.pro.training.SpeedTraining
import com.mindwave.pro.training.StroopTraining
import com.mindwave.pro.training.TaskSwitchTraining
import com.mindwave.pro.training.VerbalTraining
import com.mindwave.pro.training.WordRecallTraining
import com.mindwave.pro.training.averageMs
import com.mindwave.pro.ui.theme.Bad
import com.mindwave.pro.ui.theme.Blue
import com.mindwave.pro.ui.theme.Cyan
import com.mindwave.pro.ui.theme.Good
import com.mindwave.pro.ui.theme.Purple
import com.mindwave.pro.ui.theme.SurfaceColor
import com.mindwave.pro.ui.theme.SurfaceHigh
import com.mindwave.pro.ui.theme.TextDim
import com.mindwave.pro.ui.theme.TextMain
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Callback: outcome plus confidence calibration (-1 if not measured). */
typealias Finish = (ExerciseOutcome, Double) -> Unit

private fun now() = System.currentTimeMillis()

@Composable
private fun AutoFocus(requester: FocusRequester) {
    LaunchedEffect(Unit) {
        delay(300)
        try { requester.requestFocus() } catch (_: Exception) {}
    }
}

@Composable
private fun Header(text: String) {
    Text(text, color = TextDim, fontSize = 14.sp)
}

@Composable
private fun BigSymbol(text: String, color: Color = TextMain, size: Int = 72) {
    Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
        Text(text, fontSize = size.sp, fontWeight = FontWeight.Bold, color = color, textAlign = TextAlign.Center)
    }
}

/** Three confidence buttons, used for metacognition measurement. */
@Composable
private fun ConfidenceRow(onPick: (Double) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("How sure are you?", color = Cyan)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metacognition.levels.forEach { (label, value) ->
                BigButton(label, { onPick(value) }, Modifier.weight(1f), color = Purple)
            }
        }
    }
}

// ================================================================ Attention

@Composable
fun AttentionExercise(level: Int, onDone: Finish) {
    val gen = remember { AttentionTraining() }
    val trials = remember { gen.generate(level) }
    val interval = gen.intervalMs(level)
    var index by remember { mutableIntStateOf(-1) }
    var visible by remember { mutableStateOf(false) }
    val responded = remember { mutableStateListOf<Boolean>() }
    var shownAt by remember { mutableLongStateOf(0L) }
    val rts = remember { mutableListOf<Long>() }
    val fr = remember { FocusRequester() }
    AutoFocus(fr)

    LaunchedEffect(Unit) {
        delay(1200)
        for (i in trials.indices) {
            responded.add(false)
            index = i
            shownAt = now()
            visible = true
            delay((interval * 0.7).toLong())
            visible = false
            delay((interval * 0.3).toLong())
        }
        val acc = gen.accuracy(trials, responded)
        val hits = trials.indices.count { trials[it].isTarget && responded[it] }
        val targets = trials.count { it.isTarget }
        val fa = trials.indices.count { !trials[it].isTarget && responded[it] }
        onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(rts), "Hits $hits/$targets, false alarms $fa"), -1.0)
    }

    Header("Trial ${index + 1} / ${trials.size} — tap only for X")
    BigSymbol(if (visible && index >= 0) trials[index].letter.toString() else "+", size = 96)
    BigButton("TAP", {
        if (index >= 0 && !responded[index]) {
            responded[index] = true
            if (trials[index].isTarget) rts.add(now() - shownAt)
        }
    }, Modifier.fillMaxWidth().height(110.dp).focusRequester(fr))
}

// ================================================================ Working memory: digit span

@Composable
fun DigitSpanExercise(level: Int, onDone: Finish) {
    val mt = remember { MemoryTraining() }
    val reverse = mt.reverse(level)
    var length by remember { mutableIntStateOf(mt.startLength(level)) }
    var seq by remember { mutableStateOf(listOf<Int>()) }
    var showing by remember { mutableStateOf<Int?>(null) }
    var inputPhase by remember { mutableStateOf(false) }
    val input = remember { mutableStateListOf<Int>() }
    var rounds by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(2) }
    var maxSpan by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }
    var roundKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(roundKey) {
        inputPhase = false
        input.clear()
        seq = mt.generateSequence(length)
        delay(1200)
        feedback = ""
        for (d in seq) { showing = d; delay(850); showing = null; delay(250) }
        inputPhase = true
    }

    fun submit() {
        val ok = mt.checkAnswer(seq, input.toList(), reverse)
        rounds++
        if (ok) { correct++; maxSpan = maxOf(maxSpan, length); length++; feedback = "Correct!" }
        else { lives--; feedback = "Not quite: ${if (reverse) seq.reversed().joinToString(" ") else seq.joinToString(" ")}" }
        if (lives <= 0 || rounds >= 8) {
            val acc = correct.toDouble() / rounds
            onDone(ExerciseOutcome((maxSpan * 11).coerceAtMost(100), acc, 0,
                "Longest span $maxSpan${if (reverse) " (reverse order)" else ""}"), -1.0)
        } else roundKey++
    }

    Header("Round ${rounds + 1} · length $length · lives $lives${if (reverse) " · enter in REVERSE order" else ""}")
    if (feedback.isNotEmpty()) Text(feedback, color = if (feedback.startsWith("Correct")) Good else Bad)
    BigSymbol(if (inputPhase) input.joinToString(" ").ifEmpty { "?" } else (showing?.toString() ?: "·"),
        size = if (inputPhase) 40 else 96)
    if (inputPhase) NumberPad(onDigit = { if (input.size < seq.size) input.add(it) },
        onDelete = { if (input.isNotEmpty()) input.removeAt(input.lastIndex) },
        onSubmit = { submit() })
}

@Composable
private fun NumberPad(onDigit: (Int) -> Unit, onDelete: () -> Unit, onSubmit: () -> Unit) {
    val fr = remember { FocusRequester() }
    AutoFocus(fr)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 480.dp)) {
        (0..2).forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { c ->
                    val d = r * 3 + c
                    BigButton("$d", { onDigit(d) },
                        Modifier.weight(1f).then(if (d == 1) Modifier.focusRequester(fr) else Modifier), color = SurfaceHigh)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("Delete", onDelete, Modifier.weight(1f), color = Bad)
            BigButton("Submit", onSubmit, Modifier.weight(1f), color = Good)
        }
    }
}

// ================================================================ Working memory: N-back

@Composable
fun NBackExercise(level: Int, onDone: Finish) {
    val gen = remember { NBackTraining() }
    val n = gen.n(level)
    val trials = remember { gen.generate(level) }
    var index by remember { mutableIntStateOf(-1) }
    var visible by remember { mutableStateOf(false) }
    val responded = remember { mutableStateListOf<Boolean>() }
    var shownAt by remember { mutableLongStateOf(0L) }
    val rts = remember { mutableListOf<Long>() }
    val fr = remember { FocusRequester() }
    AutoFocus(fr)

    LaunchedEffect(Unit) {
        delay(1500)
        val iv = gen.intervalMs(level)
        for (i in trials.indices) {
            responded.add(false)
            index = i
            shownAt = now()
            visible = true
            delay(iv / 2)
            visible = false
            delay(iv / 2)
        }
        val scored = trials.indices.filter { it >= n }
        val correct = scored.count { trials[it].isMatch == responded[it] }
        val acc = correct.toDouble() / scored.size
        val hits = scored.count { trials[it].isMatch && responded[it] }
        val matches = scored.count { trials[it].isMatch }
        onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(rts), "$n-back · matches found $hits/$matches"), -1.0)
    }

    Header("$n-back · tap MATCH when the letter is the same as $n step${if (n > 1) "s" else ""} back")
    Header("Letter ${index + 1} / ${trials.size}")
    BigSymbol(if (visible && index >= 0) trials[index].letter.toString() else " ", size = 96)
    BigButton("MATCH", {
        if (index >= 0 && !responded[index]) {
            responded[index] = true
            if (trials[index].isMatch) rts.add(now() - shownAt)
        }
    }, Modifier.fillMaxWidth().height(110.dp).focusRequester(fr), color = Purple)
}

// ================================================================ Executive: Stroop

@Composable
fun StroopExercise(level: Int, onDone: Finish) {
    val gen = remember { StroopTraining() }
    val trials = remember { gen.generate(level) }
    val limit = gen.timeLimitMs(level)
    var index by remember { mutableIntStateOf(0) }
    var shownAt by remember { mutableLongStateOf(now()) }
    val correctList = remember { mutableListOf<Boolean>() }
    val congruentRt = remember { mutableListOf<Long>() }
    val incongruentRt = remember { mutableListOf<Long>() }

    fun finish() {
        val acc = correctList.count { it }.toDouble() / trials.size
        val all = congruentRt + incongruentRt
        val cost = if (congruentRt.isNotEmpty() && incongruentRt.isNotEmpty())
            averageMs(incongruentRt) - averageMs(congruentRt) else 0L
        onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(all), "Interference cost ${cost} ms"), -1.0)
    }

    fun answer(c: InkColor?) {
        if (index >= trials.size) return
        val t = trials[index]
        val ok = c == t.ink
        correctList.add(ok)
        if (ok) (if (t.congruent) congruentRt else incongruentRt).add(now() - shownAt)
        if (index + 1 >= trials.size) { index++; finish() } else { index++; shownAt = now() }
    }

    if (limit > 0) {
        LaunchedEffect(index) {
            if (index < trials.size) { delay(limit); if (correctList.size == index) answer(null) }
        }
    }

    if (index < trials.size) {
        val t = trials[index]
        Header("Trial ${index + 1} / ${trials.size} — pick the INK colour")
        BigSymbol(t.word.label, Color(t.ink.argb), 64)
        val fr = remember { FocusRequester() }
        AutoFocus(fr)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InkColor.values().toList().chunked(2).forEachIndexed { r, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEachIndexed { c, color ->
                        BigButton(color.label, { answer(color) },
                            Modifier.weight(1f).height(72.dp).then(if (r == 0 && c == 0) Modifier.focusRequester(fr) else Modifier),
                            color = Color(color.argb).copy(alpha = 0.85f))
                    }
                }
            }
        }
    }
}

// ================================================================ Executive: task switching

@Composable
fun TaskSwitchExercise(level: Int, onDone: Finish) {
    val gen = remember { TaskSwitchTraining() }
    val trials = remember { gen.generate(level) }
    var index by remember { mutableIntStateOf(0) }
    var shownAt by remember { mutableLongStateOf(now()) }
    var correct by remember { mutableIntStateOf(0) }
    val switchRt = remember { mutableListOf<Long>() }
    val repeatRt = remember { mutableListOf<Long>() }
    val fr = remember { FocusRequester() }
    AutoFocus(fr)

    fun answer(left: Boolean) {
        val t = trials[index]
        val ok = left == t.leftIsCorrect
        if (ok) { correct++; (if (t.isSwitch) switchRt else repeatRt).add(now() - shownAt) }
        if (index + 1 >= trials.size) {
            val acc = correct.toDouble() / trials.size
            val cost = if (switchRt.isNotEmpty() && repeatRt.isNotEmpty()) averageMs(switchRt) - averageMs(repeatRt) else 0L
            onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(switchRt + repeatRt), "Switch cost $cost ms"), -1.0)
            index++
        } else { index++; shownAt = now() }
    }

    if (index < trials.size) {
        val t = trials[index]
        Header("Trial ${index + 1} / ${trials.size} — the rule can change at any time")
        Text(if (t.ruleParity) "ODD or EVEN?" else "LOWER or HIGHER than 5?",
            color = if (t.ruleParity) Cyan else Purple, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        BigSymbol("${t.number}", if (t.ruleParity) Cyan else Purple, 96)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton(if (t.ruleParity) "ODD" else "LOWER", { answer(true) }, Modifier.weight(1f).height(80.dp).focusRequester(fr))
            BigButton(if (t.ruleParity) "EVEN" else "HIGHER", { answer(false) }, Modifier.weight(1f).height(80.dp), color = Purple)
        }
    }
}

// ================================================================ Processing speed

@Composable
fun SpeedExercise(level: Int, onDone: Finish) {
    val gen = remember { SpeedTraining() }
    var pair by remember { mutableStateOf(gen.next(level)) }
    var remaining by remember { mutableIntStateOf(gen.durationSec) }
    var answered by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var shownAt by remember { mutableLongStateOf(now()) }
    val rts = remember { mutableListOf<Long>() }
    val fr = remember { FocusRequester() }
    AutoFocus(fr)

    LaunchedEffect(Unit) {
        while (remaining > 0) { delay(1000); remaining-- }
        val acc = if (answered == 0) 0.0 else correct.toDouble() / answered
        onDone(ExerciseOutcome((correct * 100 / 35).coerceAtMost(100), acc, averageMs(rts),
            "$correct correct of $answered in ${gen.durationSec}s"), -1.0)
    }

    fun answer(same: Boolean) {
        if (remaining <= 0) return
        answered++
        if (same == pair.same) { correct++; rts.add(now() - shownAt) }
        pair = gen.next(level)
        shownAt = now()
    }

    Header("Time left ${remaining}s · correct $correct")
    BigSymbol("${pair.left}    ${pair.right}", size = 80)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButton("SAME", { answer(true) }, Modifier.weight(1f).height(90.dp).focusRequester(fr), color = Good)
        BigButton("DIFFERENT", { answer(false) }, Modifier.weight(1f).height(90.dp), color = Bad)
    }
}

// ================================================================ Long-term memory: word list

@Composable
fun WordRecallExercise(level: Int, onDone: Finish) {
    val plan = remember { WordRecallTraining().generate(level) }
    var phase by remember { mutableStateOf("study") }
    var studyIndex by remember { mutableIntStateOf(-1) }
    var countdown by remember { mutableIntStateOf(plan.delaySec) }
    var testIndex by remember { mutableIntStateOf(0) }
    var shownAt by remember { mutableLongStateOf(0L) }
    var correct by remember { mutableIntStateOf(0) }
    var hits by remember { mutableIntStateOf(0) }
    var falseAlarms by remember { mutableIntStateOf(0) }
    val rts = remember { mutableListOf<Long>() }

    LaunchedEffect(Unit) {
        delay(1000)
        val per = when (level) { 1 -> 2200L; 2 -> 1800L; else -> 1500L }
        for (i in plan.study.indices) { studyIndex = i; delay(per) }
        phase = "delay"
        while (countdown > 0) { delay(1000); countdown-- }
        phase = "test"
        shownAt = now()
    }

    fun answer(seen: Boolean) {
        val (_, wasStudied) = plan.test[testIndex]
        val ok = seen == wasStudied
        if (ok) { correct++; rts.add(now() - shownAt) }
        if (seen && wasStudied) hits++
        if (seen && !wasStudied) falseAlarms++
        if (testIndex + 1 >= plan.test.size) {
            val acc = correct.toDouble() / plan.test.size
            onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(rts),
                "Recognised $hits/${plan.study.size}, false alarms $falseAlarms"), -1.0)
            testIndex++
        } else { testIndex++; shownAt = now() }
    }

    when (phase) {
        "study" -> {
            Header("Memorise these words (${studyIndex + 1}/${plan.study.size})")
            BigSymbol(if (studyIndex >= 0) plan.study[studyIndex] else "Get ready…", size = 52)
        }
        "delay" -> {
            Header("Keep the words in mind. Count backwards from 100 in sevens.")
            BigSymbol("$countdown", Purple, 80)
        }
        else -> if (testIndex < plan.test.size) {
            val fr = remember { FocusRequester() }
            AutoFocus(fr)
            Header("Word ${testIndex + 1} / ${plan.test.size} — did you see it?")
            BigSymbol(plan.test[testIndex].first, size = 52)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BigButton("SEEN", { answer(true) }, Modifier.weight(1f).height(80.dp).focusRequester(fr), color = Good)
                BigButton("NEW", { answer(false) }, Modifier.weight(1f).height(80.dp), color = Blue)
            }
        }
    }
}

// ================================================================ Creativity

@Composable
fun CreativityExercise(level: Int, onDone: Finish) {
    val gen = remember { CreativityTraining() }
    val obj = remember { gen.pick() }
    var remaining by remember { mutableIntStateOf(gen.durationSec(level)) }
    var text by remember { mutableStateOf("") }
    val ideas = remember { mutableStateListOf<String>() }
    var finished by remember { mutableStateOf(false) }

    fun finish() {
        if (finished) return
        finished = true
        val unique = gen.uniqueIdeas(ideas)
        onDone(ExerciseOutcome(gen.score(unique, level), 1.0, 0,
            "$unique ideas for $obj: " + ideas.joinToString("; ").take(300)), -1.0)
    }

    LaunchedEffect(Unit) {
        while (remaining > 0) { delay(1000); remaining-- }
        finish()
    }

    Header("Time left ${formatTime(remaining)} · target ${gen.target(level)} ideas")
    Text("Uses for $obj", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = TextMain)
    Text("Think beyond the obvious: combine, reshape, scale up, use its parts.", color = TextDim, fontSize = 13.sp)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Idea") },
            singleLine = true, modifier = Modifier.weight(1f))
        BigButton("Add", {
            if (text.isNotBlank()) { ideas.add(text.trim()); text = "" }
        })
    }
    ideas.forEachIndexed { i, idea -> Text("${i + 1}. $idea", color = TextMain) }
    BigButton("Finish now", { finish() }, Modifier.fillMaxWidth(), color = Purple)
}

// ================================================================ Reasoning (with confidence ratings)

@Composable
fun ReasoningExercise(level: Int, onDone: Finish) {
    val gen = remember { ReasoningTraining() }
    val questions = remember { List(gen.questionCount(level)) { gen.generate(level) } }
    var index by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<Long?>(null) }
    var shownAt by remember { mutableLongStateOf(now()) }
    val correctList = remember { mutableListOf<Boolean>() }
    val confidences = remember { mutableListOf<Double>() }
    val rts = remember { mutableListOf<Long>() }
    var lastFeedback by remember { mutableStateOf("") }

    fun confidence(c: Double) {
        val q = questions[index]
        val ok = chosen == q.answer
        correctList.add(ok)
        confidences.add(c)
        lastFeedback = if (ok) "Correct" else "Answer ${q.answer} — ${q.rule}"
        chosen = null
        if (index + 1 >= questions.size) {
            val acc = correctList.count { it }.toDouble() / questions.size
            val cal = Metacognition.calibration(confidences, correctList)
            val bias = Metacognition.bias(confidences, correctList)
            onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(rts),
                "Confidence bias %+.0f points".format(bias)), cal)
            index++
        } else { index++; shownAt = now() }
    }

    if (index < questions.size) {
        val q = questions[index]
        Header("Question ${index + 1} / ${questions.size}")
        if (lastFeedback.isNotEmpty()) Text(lastFeedback, color = if (lastFeedback == "Correct") Good else Bad, fontSize = 13.sp)
        BigSymbol(q.shown.joinToString(",  ") + ",  ?", size = 30)
        val fr = remember(index) { FocusRequester() }
        AutoFocus(fr)
        if (chosen == null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                q.options.forEachIndexed { i, o ->
                    BigButton("$o", { chosen = o; rts.add(now() - shownAt) },
                        Modifier.widthIn(min = 120.dp).then(if (i == 0) Modifier.focusRequester(fr) else Modifier), color = SurfaceHigh)
                }
            }
        } else {
            Text("Your answer: $chosen", color = TextMain)
            ConfidenceRow { confidence(it) }
        }
    }
}

// ================================================================ Verbal (with confidence ratings)

@Composable
fun VerbalExercise(level: Int, onDone: Finish) {
    val questions = remember { VerbalTraining().generate(level) }
    var index by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<String?>(null) }
    var shownAt by remember { mutableLongStateOf(now()) }
    val correctList = remember { mutableListOf<Boolean>() }
    val confidences = remember { mutableListOf<Double>() }
    val rts = remember { mutableListOf<Long>() }
    var lastFeedback by remember { mutableStateOf("") }

    fun confidence(c: Double) {
        val q = questions[index]
        val ok = chosen == q.answer
        correctList.add(ok)
        confidences.add(c)
        lastFeedback = if (ok) "Correct" else "${q.word} ≈ ${q.answer}"
        chosen = null
        if (index + 1 >= questions.size) {
            val acc = correctList.count { it }.toDouble() / questions.size
            onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(rts),
                "Confidence bias %+.0f points".format(Metacognition.bias(confidences, correctList))),
                Metacognition.calibration(confidences, correctList))
            index++
        } else { index++; shownAt = now() }
    }

    if (index < questions.size) {
        val q = questions[index]
        Header("Word ${index + 1} / ${questions.size} — closest meaning")
        if (lastFeedback.isNotEmpty()) Text(lastFeedback, color = if (lastFeedback == "Correct") Good else Bad, fontSize = 13.sp)
        BigSymbol(q.word.uppercase(), Cyan, 44)
        val fr = remember(index) { FocusRequester() }
        AutoFocus(fr)
        if (chosen == null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                q.options.forEachIndexed { i, o ->
                    BigButton(o, { chosen = o; rts.add(now() - shownAt) },
                        Modifier.fillMaxWidth().then(if (i == 0) Modifier.focusRequester(fr) else Modifier), color = SurfaceHigh)
                }
            }
        } else {
            Text("Your answer: $chosen", color = TextMain)
            ConfidenceRow { confidence(it) }
        }
    }
}

// ================================================================ Spatial: mental rotation

@Composable
private fun ShapeView(cells: List<Cell>, color: Color, modifier: Modifier) {
    Canvas(modifier.aspectRatio(1f).background(SurfaceColor, RoundedCornerShape(12.dp))) {
        val maxDim = (cells.maxOf { maxOf(it.x, it.y) } + 1).coerceAtLeast(4)
        val cell = size.minDimension / (maxDim + 1)
        val w = (cells.maxOf { it.x } + 1) * cell
        val h = (cells.maxOf { it.y } + 1) * cell
        val ox = (size.width - w) / 2
        val oy = (size.height - h) / 2
        cells.forEach {
            drawRect(color, Offset(ox + it.x * cell + 2, oy + it.y * cell + 2), Size(cell - 4, cell - 4))
        }
    }
}

@Composable
fun RotationExercise(level: Int, onDone: Finish) {
    val gen = remember { SpatialTraining() }
    val trials = remember { List(gen.trialCount) { gen.generate(level) } }
    var index by remember { mutableIntStateOf(0) }
    var shownAt by remember { mutableLongStateOf(now()) }
    var correct by remember { mutableIntStateOf(0) }
    val rts = remember { mutableListOf<Long>() }
    val fr = remember { FocusRequester() }
    AutoFocus(fr)

    fun answer(mirror: Boolean) {
        val t = trials[index]
        if (mirror == t.isMirror) { correct++; rts.add(now() - shownAt) }
        if (index + 1 >= trials.size) {
            val acc = correct.toDouble() / trials.size
            onDone(ExerciseOutcome((acc * 100).roundToInt(), acc, averageMs(rts), "$correct/${trials.size} correct"), -1.0)
            index++
        } else { index++; shownAt = now() }
    }

    if (index < trials.size) {
        val t = trials[index]
        Header("Pair ${index + 1} / ${trials.size} — can the right shape be rotated to match the left?")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.widthIn(max = 560.dp)) {
            ShapeView(t.a, Cyan, Modifier.weight(1f))
            ShapeView(t.b, Purple, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigButton("SAME (rotated)", { answer(false) }, Modifier.weight(1f).height(72.dp).focusRequester(fr), color = Good)
            BigButton("MIRROR image", { answer(true) }, Modifier.weight(1f).height(72.dp), color = Bad)
        }
    }
}

// ================================================================ Spatial: Corsi block sequence

@Composable
fun SpatialSequenceExercise(level: Int, onDone: Finish) {
    val gen = remember { SpatialSequenceTraining() }
    val grid = gen.gridSize(level)
    var length by remember { mutableIntStateOf(gen.startLength(level)) }
    var seq by remember { mutableStateOf(listOf<Int>()) }
    var lit by remember { mutableIntStateOf(-1) }
    var inputPhase by remember { mutableStateOf(false) }
    val input = remember { mutableStateListOf<Int>() }
    var rounds by remember { mutableIntStateOf(0) }
    var correct by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(2) }
    var maxSpan by remember { mutableIntStateOf(0) }
    var roundKey by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf("") }

    LaunchedEffect(roundKey) {
        inputPhase = false
        input.clear()
        seq = gen.generate(length, grid)
        delay(1200)
        feedback = ""
        for (c in seq) { lit = c; delay(700); lit = -1; delay(250) }
        inputPhase = true
    }

    fun tap(c: Int) {
        if (!inputPhase) return
        input.add(c)
        if (input.size == seq.size) {
            rounds++
            if (input.toList() == seq) { correct++; maxSpan = maxOf(maxSpan, length); length++; feedback = "Correct!" }
            else { lives--; feedback = "Not quite" }
            if (lives <= 0 || rounds >= 8) {
                onDone(ExerciseOutcome((maxSpan * 12).coerceAtMost(100), correct.toDouble() / rounds, 0,
                    "Longest block sequence $maxSpan"), -1.0)
            } else roundKey++
        }
    }

    Header("Round ${rounds + 1} · sequence length $length · lives $lives — repeat the blocks in order")
    if (feedback.isNotEmpty()) Text(feedback, color = if (feedback.startsWith("Correct")) Good else Bad)
    val fr = remember { FocusRequester() }
    AutoFocus(fr)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 420.dp)) {
        (0 until grid).forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0 until grid).forEach { c ->
                    val idx = r * grid + c
                    val on = idx == lit
                    val shape = RoundedCornerShape(12.dp)
                    Button(
                        onClick = { tap(idx) },
                        shape = shape,
                        colors = ButtonDefaults.buttonColors(containerColor = if (on) Cyan else SurfaceHigh),
                        modifier = Modifier.weight(1f).aspectRatio(1f).focusRing(shape)
                            .then(if (idx == 0) Modifier.focusRequester(fr) else Modifier)
                    ) { Text(if (inputPhase && idx in input) "•" else "") }
                }
            }
        }
    }
}

// ================================================================ Emotional regulation

@Composable
fun EmotionalExercise(level: Int, onDone: Finish) {
    var step by remember { mutableIntStateOf(0) }
    var before by remember { mutableIntStateOf(5) }
    var after by remember { mutableIntStateOf(5) }
    val prompt = remember { EmotionalRegulation.reappraisalPrompts.random() }
    var reflection by remember { mutableStateOf("") }
    val seconds = EmotionalRegulation.breathingSeconds(level)
    var remaining by remember { mutableIntStateOf(seconds) }
    var label by remember { mutableStateOf("Breathe in") }
    val scale = remember { Animatable(0.4f) }

    when (step) {
        0 -> {
            Header("Step 1 of 4")
            Text("How stressed do you feel right now?", fontSize = 20.sp, color = TextMain)
            SliderRow("Stress (0 = none, 10 = extreme)", "$before", before.toFloat(), 0f..10f, 1f, { before = it.toInt() })
            BigButton("Next", { step = 1 }, Modifier.fillMaxWidth())
        }
        1 -> {
            LaunchedEffect(Unit) {
                val end = now() + seconds * 1000L
                while (now() < end) {
                    label = "Breathe in"
                    scale.animateTo(1f, tween(4000, easing = LinearEasing))
                    label = "Breathe out"
                    scale.animateTo(0.4f, tween(6000, easing = LinearEasing))
                }
                step = 2
            }
            LaunchedEffect(Unit) { while (remaining > 0) { delay(1000); remaining-- } }
            Header("Step 2 of 4 · paced breathing · ${remaining}s")
            Box(Modifier.fillMaxWidth().height(240.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxWidth().height(240.dp)) {
                    drawCircle(Purple.copy(alpha = 0.7f), size.minDimension / 2 * scale.value, center)
                }
                Text(label, fontSize = 24.sp, color = TextMain, fontWeight = FontWeight.Bold)
            }
            BigButton("Skip", { step = 2 }, Modifier.fillMaxWidth(), color = SurfaceHigh)
        }
        2 -> {
            Header("Step 3 of 4 · reappraisal")
            Text(prompt, fontSize = 20.sp, color = TextMain, lineHeight = 28.sp)
            OutlinedTextField(value = reflection, onValueChange = { reflection = it },
                label = { Text("Your thoughts (optional, stays on this device)") }, modifier = Modifier.fillMaxWidth())
            BigButton("Next", { step = 3 }, Modifier.fillMaxWidth())
        }
        else -> {
            Header("Step 4 of 4")
            Text("How stressed do you feel now?", fontSize = 20.sp, color = TextMain)
            SliderRow("Stress (0 = none, 10 = extreme)", "$after", after.toFloat(), 0f..10f, 1f, { after = it.toInt() })
            BigButton("Finish", {
                onDone(ExerciseOutcome(EmotionalRegulation.score(before, after), 1.0, 0,
                    "Self-rated stress $before → $after"), -1.0)
            }, Modifier.fillMaxWidth(), color = Good)
        }
    }
    Spacer(Modifier.padding(4.dp))
}
