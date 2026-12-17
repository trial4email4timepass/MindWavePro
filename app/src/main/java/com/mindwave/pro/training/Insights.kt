package com.mindwave.pro.training

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ================================================================ Spaced retrieval (SM-2 variant)

enum class Grade(val label: String, val q: Int) {
    AGAIN("Again", 1), HARD("Hard", 3), GOOD("Good", 4), EASY("Easy", 5)
}

data class CardState(val ease: Double, val intervalDays: Int, val reps: Int, val lapses: Int)

object SpacedRepetition {
    const val DAY = 86_400_000L

    fun next(s: CardState, g: Grade): CardState {
        if (g == Grade.AGAIN) {
            return CardState((s.ease - 0.2).coerceAtLeast(1.3), 0, 0, s.lapses + 1)
        }
        val reps = s.reps + 1
        val interval = when (reps) {
            1 -> if (g == Grade.EASY) 3 else 1
            2 -> if (g == Grade.HARD) 3 else 6
            else -> {
                val mult = when (g) { Grade.HARD -> 0.6; Grade.EASY -> 1.3; else -> 1.0 }
                max(s.intervalDays + 1, (s.intervalDays * s.ease * mult).roundToInt())
            }
        }
        val d = 5 - g.q
        val ease = (s.ease + (0.1 - d * (0.08 + d * 0.02))).coerceAtLeast(1.3)
        return CardState(ease, interval, reps, s.lapses)
    }

    /** Failed cards come back in 10 minutes; others after their interval. */
    fun dueAt(now: Long, intervalDays: Int): Long =
        if (intervalDays == 0) now + 10 * 60 * 1000L else now + intervalDays * DAY
}

// ================================================================ Readiness check

data class ReadinessInput(
    val mood: Int,
    val stress: Int,
    val sleepQuality: Int,
    val reactionMs: Long,
    val falseStarts: Int,
    val baselineReactionMs: Long?
)

object Readiness {
    fun median(values: List<Long>): Long {
        if (values.isEmpty()) return 0L
        val s = values.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    fun score(i: ReadinessInput): Int {
        var s = 50.0
        s += (i.mood.coerceIn(1, 5) - 3) * 8.0
        s -= (i.stress.coerceIn(0, 10) - 5) * 3.0
        if (i.sleepQuality > 0) s += (i.sleepQuality.coerceIn(1, 5) - 3) * 7.0
        val base = i.baselineReactionMs
        if (i.reactionMs > 0 && base != null && base > 0) {
            val ratio = base.toDouble() / i.reactionMs
            s += ((ratio - 1.0) * 100.0).coerceIn(-15.0, 15.0)
        }
        s -= i.falseStarts * 3.0
        return s.roundToInt().coerceIn(0, 100)
    }

    fun label(score: Int): String = when {
        score >= 65 -> "Push"
        score >= 40 -> "Normal"
        else -> "Recover"
    }

    fun advice(label: String): String = when (label) {
        "Push" -> "Good day for harder training: try the next level or a new domain."
        "Normal" -> "Train at your usual level."
        else -> "Go easy today: breathing, light movement, an easier level, and protect tonight's sleep."
    }
}

// ================================================================ Sleep

object SleepStats {
    fun parseMinutes(hhmm: String): Int? {
        val parts = hhmm.trim().split(":", ".")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    /** Bedtimes after noon count as "evening"; early-morning bedtimes wrap past midnight. */
    private fun bedtimeOnEveningScale(min: Int): Int = if (min < 12 * 60) min + 24 * 60 else min

    /** Standard deviation of bedtimes in minutes (lower = more regular). Null with fewer than 3 entries. */
    fun bedtimeSpreadMinutes(bedtimes: List<String>): Double? {
        val mins = bedtimes.mapNotNull { parseMinutes(it) }.map { bedtimeOnEveningScale(it) }
        if (mins.size < 3) return null
        val mean = mins.average()
        return sqrt(mins.map { (it - mean) * (it - mean) }.average())
    }

    fun durationHours(bed: String, wake: String): Double? {
        val b = parseMinutes(bed) ?: return null
        val w = parseMinutes(wake) ?: return null
        val diff = if (w > b) w - b else w + 24 * 60 - b
        return diff / 60.0
    }
}

// ================================================================ Personal experiments

data class ExperimentDef(
    val key: String,
    val title: String,
    val description: String,
    val conditions: List<String>,
    val conditionLabels: Map<String, String>
)

enum class Verdict(val label: String) {
    INSUFFICIENT("Not enough data yet – keep alternating"),
    HELPS("Better for you under this condition"),
    NO_DIFFERENCE("No clear difference"),
    HURTS("Worse for you under this condition")
}

data class ConditionStats(val condition: String, val n: Int, val meanAccuracy: Double, val meanReactionMs: Double)

data class ExperimentResult(val verdict: Verdict, val effectSize: Double, val test: ConditionStats, val control: ConditionStats)

object Experiments {
    val SOUND = ExperimentDef(
        "sound", "Sound vs silence",
        "Does a sound programme change your performance compared with silence and neutral noise?",
        listOf("sound", "silence", "neutral"),
        mapOf("sound" to "Sound programme", "silence" to "Silence", "neutral" to "Neutral pink noise")
    )
    val BREATH = ExperimentDef(
        "breath", "Breathing first vs not",
        "Does two minutes of slow breathing before training change your performance?",
        listOf("breath", "nobreath"),
        mapOf("breath" to "After 2-min breathing", "nobreath" to "No breathing first")
    )
    val all = listOf(SOUND, BREATH)

    fun conditionFor(def: ExperimentDef, runs: Int): String = def.conditions[runs % def.conditions.size]

    fun stats(condition: String, accuracies: List<Double>, reactionMs: List<Long>): ConditionStats =
        ConditionStats(
            condition, accuracies.size,
            if (accuracies.isEmpty()) 0.0 else accuracies.average(),
            reactionMs.filter { it > 0 }.let { if (it.isEmpty()) 0.0 else it.average() }
        )

    /** Cohen's d of test vs control accuracy. Needs at least 3 runs per condition. */
    fun compare(test: ConditionStats, testAcc: List<Double>, control: ConditionStats, controlAcc: List<Double>): ExperimentResult {
        if (testAcc.size < 3 || controlAcc.size < 3) return ExperimentResult(Verdict.INSUFFICIENT, 0.0, test, control)
        fun variance(x: List<Double>): Double {
            val m = x.average()
            return x.sumOf { (it - m) * (it - m) } / (x.size - 1)
        }
        val pooled = sqrt(((testAcc.size - 1) * variance(testAcc) + (controlAcc.size - 1) * variance(controlAcc)) /
            (testAcc.size + controlAcc.size - 2))
        val diff = testAcc.average() - controlAcc.average()
        val d = if (pooled < 1e-9) (if (abs(diff) < 1e-9) 0.0 else 1.0 * kotlin.math.sign(diff)) else diff / pooled
        val v = when {
            d >= 0.5 -> Verdict.HELPS
            d <= -0.5 -> Verdict.HURTS
            else -> Verdict.NO_DIFFERENCE
        }
        return ExperimentResult(v, d, test, control)
    }

    fun timeOfDayBucket(hour: Int): String = when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Afternoon"
        in 17..21 -> "Evening"
        else -> "Night"
    }
}

// ================================================================ Metacognition

object Metacognition {
    val levels = listOf("Guess" to 0.5, "Fairly sure" to 0.75, "Certain" to 0.95)

    /** 1 − Brier score: 1.0 = perfectly calibrated confidence. */
    fun calibration(confidences: List<Double>, correct: List<Boolean>): Double {
        if (confidences.isEmpty() || confidences.size != correct.size) return -1.0
        val brier = confidences.indices.map {
            val o = if (correct[it]) 1.0 else 0.0
            (confidences[it] - o) * (confidences[it] - o)
        }.average()
        return 1.0 - brier
    }

    /** Positive = overconfident, negative = underconfident (in percentage points). */
    fun bias(confidences: List<Double>, correct: List<Boolean>): Double {
        if (confidences.isEmpty()) return 0.0
        return (confidences.average() - correct.count { it }.toDouble() / correct.size) * 100
    }
}

// ================================================================ Goal-directed training

data class LifeGoal(val id: String, val title: String, val domains: List<Domain>, val usesLearning: Boolean)

object LifeGoals {
    val all = listOf(
        LifeGoal("names", "Remember names, facts & conversations", listOf(Domain.MEMORY, Domain.WORKING_MEMORY), true),
        LifeGoal("focus", "Stay focused and follow conversations", listOf(Domain.ATTENTION, Domain.WORKING_MEMORY), false),
        LifeGoal("calm", "Stay calm and think clearly under pressure", listOf(Domain.EMOTIONAL, Domain.EXECUTIVE), false),
        LifeGoal("language", "Learn a language or new vocabulary", listOf(Domain.VERBAL, Domain.MEMORY), true),
        LifeGoal("problems", "Solve problems and plan", listOf(Domain.REASONING, Domain.SPATIAL, Domain.EXECUTIVE), false),
        LifeGoal("speed", "Think and react faster", listOf(Domain.SPEED, Domain.ATTENTION), false),
        LifeGoal("ideas", "Generate ideas for work and business", listOf(Domain.CREATIVITY, Domain.REASONING), false),
        LifeGoal("study", "Study for an exam or course", listOf(Domain.MEMORY, Domain.ATTENTION, Domain.REASONING), true)
    )

    fun focusDomains(ids: Set<String>): Set<Domain> = all.filter { it.id in ids }.flatMap { it.domains }.toSet()
}

// ================================================================ Daily plan

data class PlanItem(val key: String, val title: String, val detail: String, val route: String, val done: Boolean)

data class PlanInputs(
    val checkedInToday: Boolean,
    val readinessLabel: String?,
    val sleepLoggedToday: Boolean,
    val movementMinutesToday: Int,
    val calmMinutesToday: Int,
    val trainingToday: Int,
    val dueCards: Int,
    val reviewedToday: Int,
    val coachDomain: Domain?
)

object DailyPlan {
    fun build(i: PlanInputs): List<PlanItem> {
        val recover = i.readinessLabel == "Recover"
        val trainTarget = if (recover) 1 else 2
        return listOf(
            PlanItem("checkin", "Readiness check", "60-second reaction & mood check", "readiness", i.checkedInToday),
            PlanItem("sleep", "Log last night's sleep", "Sleep consistency matters for memory", "sleep", i.sleepLoggedToday),
            PlanItem("move", "Move for 10 minutes", "Light activity supports executive function (${i.movementMinutesToday}/10 min)",
                "movement", i.movementMinutesToday >= 10),
            PlanItem("calm", "5 minutes of mindfulness or breathing", "${i.calmMinutesToday}/5 min", "wellness", i.calmMinutesToday >= 5),
            PlanItem("learn", "Review learning cards",
                if (i.dueCards > 0) "${i.dueCards} cards due" else "Nothing due – add something you want to learn",
                "learning", i.dueCards == 0 && i.reviewedToday > 0),
            PlanItem("train", "Brain training ×$trainTarget",
                (i.coachDomain?.let { "Coach suggests ${it.title}" } ?: "Any domain") + if (recover) " (easier level today)" else "",
                i.coachDomain?.let { "exercise/${it.name}" } ?: "training", i.trainingToday >= trainTarget)
        )
    }
}
