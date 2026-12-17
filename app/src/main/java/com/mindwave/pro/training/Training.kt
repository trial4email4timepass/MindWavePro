package com.mindwave.pro.training

import kotlin.random.Random

enum class Domain(
    val title: String,
    val description: String,
    val variants: List<String>,
    val selfReported: Boolean = false
) {
    ATTENTION("Sustained Attention",
        "Tap only when the target letter X appears. Ignore every other letter.",
        listOf("Target detection")),
    WORKING_MEMORY("Working Memory",
        "Remember and manipulate information held in mind.",
        listOf("Digit span", "N-back")),
    EXECUTIVE("Executive Function",
        "Inhibit automatic responses and switch between rules.",
        listOf("Stroop", "Task switching")),
    SPEED("Processing Speed",
        "Decide as fast as you can whether two symbols are identical. 45 seconds.",
        listOf("Symbol matching")),
    MEMORY("Long-Term Memory",
        "Study a list of words, hold them for a short delay, then recognise which ones you saw.",
        listOf("Word-list recognition")),
    CREATIVITY("Creativity",
        "Write as many different uses for an everyday object as you can.",
        listOf("Alternative uses"), selfReported = true),
    REASONING("Logical Reasoning",
        "Find the number that continues each sequence.",
        listOf("Number patterns")),
    EMOTIONAL("Emotional Regulation",
        "Rate your stress, follow paced breathing and a reappraisal prompt, then rate it again.",
        listOf("Breathe & reappraise"), selfReported = true),
    VERBAL("Verbal Ability",
        "Choose the word closest in meaning.",
        listOf("Synonyms")),
    SPATIAL("Spatial Intelligence",
        "Is the right shape a rotated copy of the left shape, or its mirror image?",
        listOf("Mental rotation", "Spatial sequence"));
}

object Levels {
    val names = listOf("Beginner", "Intermediate", "Advanced")
    fun name(level: Int) = names[(level - 1).coerceIn(0, 2)]
}

data class ExerciseOutcome(
    val score: Int,
    val accuracy: Double,
    val avgReactionMs: Long,
    val detail: String
)

fun averageMs(times: List<Long>): Long = if (times.isEmpty()) 0L else times.sum() / times.size

// ---------------------------------------------------------------- Working memory

class MemoryTraining(private val random: Random = Random.Default) {
    fun startLength(level: Int) = when (level) { 1 -> 3; 2 -> 5; else -> 6 }
    fun reverse(level: Int) = level >= 3
    fun generateSequence(length: Int): List<Int> = List(length.coerceIn(2, 12)) { random.nextInt(1, 10) }
    fun checkAnswer(original: List<Int>, answer: List<Int>, reverse: Boolean = false): Boolean =
        (if (reverse) original.reversed() else original) == answer
}

data class NBackTrial(val letter: Char, val isMatch: Boolean)

class NBackTraining(private val random: Random = Random.Default) {
    fun n(level: Int) = level.coerceIn(1, 3)
    fun trialCount(level: Int) = 20 + n(level) * 5
    fun intervalMs(level: Int) = when (level) { 1 -> 2200L; 2 -> 2000L; else -> 1800L }

    fun generate(level: Int): List<NBackTrial> {
        val n = n(level)
        val letters = "BCDFGHJKLMNPQRST"
        val out = mutableListOf<Char>()
        repeat(trialCount(level)) { i ->
            val c = if (i >= n && random.nextDouble() < 0.33) out[i - n]
            else {
                var x: Char
                do { x = letters[random.nextInt(letters.length)] } while (i >= n && x == out[i - n])
                x
            }
            out.add(c)
        }
        return out.mapIndexed { i, c -> NBackTrial(c, i >= n && out[i - n] == c) }
    }
}

// ---------------------------------------------------------------- Attention

data class AttentionTrial(val letter: Char, val isTarget: Boolean)

class AttentionTraining(private val random: Random = Random.Default) {
    fun trialCount(level: Int) = when (level) { 1 -> 36; 2 -> 48; else -> 60 }
    fun intervalMs(level: Int) = when (level) { 1 -> 1100L; 2 -> 850L; else -> 650L }

    fun generate(level: Int): List<AttentionTrial> {
        val distractors = if (level >= 3) "KYVZWAHMN" else "ABCDEFGHJLMNOPRSTU"
        val targetRate = when (level) { 1 -> 0.3; 2 -> 0.25; else -> 0.2 }
        return List(trialCount(level)) {
            if (random.nextDouble() < targetRate) AttentionTrial('X', true)
            else AttentionTrial(distractors[random.nextInt(distractors.length)], false)
        }
    }

    /** Accuracy = (hits + correct rejections) / trials. */
    fun accuracy(trials: List<AttentionTrial>, responded: List<Boolean>): Double {
        if (trials.isEmpty()) return 0.0
        val correct = trials.indices.count { trials[it].isTarget == responded.getOrElse(it) { false } }
        return correct.toDouble() / trials.size
    }
}

// ---------------------------------------------------------------- Executive

enum class InkColor(val label: String, val argb: Long) {
    RED("RED", 0xFFFF5A5A),
    GREEN("GREEN", 0xFF4CD97B),
    BLUE("BLUE", 0xFF5B8CFF),
    YELLOW("YELLOW", 0xFFFFD84D)
}

data class StroopTrial(val word: InkColor, val ink: InkColor) {
    val congruent: Boolean get() = word == ink
}

class StroopTraining(private val random: Random = Random.Default) {
    val trialCount = 30
    /** 0 = no time limit. */
    fun timeLimitMs(level: Int) = when (level) { 1 -> 0L; 2 -> 3000L; else -> 2000L }

    fun generate(level: Int): List<StroopTrial> {
        val congruentRate = when (level) { 1 -> 0.5; 2 -> 0.3; else -> 0.1 }
        val colors = InkColor.values()
        return List(trialCount) {
            val word = colors[random.nextInt(colors.size)]
            if (random.nextDouble() < congruentRate) StroopTrial(word, word)
            else {
                var ink: InkColor
                do { ink = colors[random.nextInt(colors.size)] } while (ink == word)
                StroopTrial(word, ink)
            }
        }
    }
}

/** Task switching: a number 1–9 (not 5). Rule "ODD/EVEN" or "HIGH/LOW (>5)". */
data class SwitchTrial(val number: Int, val ruleParity: Boolean, val isSwitch: Boolean) {
    /** Correct answer: true = left button (ODD or LOW), false = right button (EVEN or HIGH). */
    val leftIsCorrect: Boolean get() = if (ruleParity) number % 2 == 1 else number < 5
}

class TaskSwitchTraining(private val random: Random = Random.Default) {
    val trialCount = 32
    fun switchRate(level: Int) = when (level) { 1 -> 0.2; 2 -> 0.35; else -> 0.5 }

    fun generate(level: Int): List<SwitchTrial> {
        var parity = random.nextBoolean()
        val digits = listOf(1, 2, 3, 4, 6, 7, 8, 9)
        return List(trialCount) { i ->
            val sw = i > 0 && random.nextDouble() < switchRate(level)
            if (sw) parity = !parity
            SwitchTrial(digits[random.nextInt(digits.size)], parity, sw)
        }
    }
}

// ---------------------------------------------------------------- Speed

data class SymbolPair(val left: String, val right: String) {
    val same: Boolean get() = left == right
}

class SpeedTraining(private val random: Random = Random.Default) {
    val durationSec = 45

    fun symbols(level: Int): List<String> = when (level) {
        1 -> listOf("★", "●", "■", "▲", "◆", "♥")
        2 -> listOf("★", "☆", "●", "○", "■", "□", "▲", "△")
        else -> listOf("↑", "↓", "←", "→", "↗", "↘", "↙", "↖")
    }

    fun next(level: Int): SymbolPair {
        val s = symbols(level)
        val a = s[random.nextInt(s.size)]
        if (random.nextBoolean()) return SymbolPair(a, a)
        var b: String
        do { b = s[random.nextInt(s.size)] } while (b == a)
        return SymbolPair(a, b)
    }
}

// ---------------------------------------------------------------- Long-term memory

class WordRecallTraining(private val random: Random = Random.Default) {
    companion object {
        val WORDS = listOf(
            "apple", "anchor", "basket", "bridge", "candle", "castle", "cherry", "cloud", "compass", "copper",
            "dragon", "eagle", "engine", "feather", "forest", "garden", "glacier", "guitar", "hammer", "harbor",
            "helmet", "island", "jacket", "jungle", "kettle", "ladder", "lantern", "lemon", "marble", "meadow",
            "mirror", "monkey", "needle", "ocean", "orange", "orchard", "paddle", "parrot", "pebble", "pencil",
            "piano", "pillow", "planet", "pocket", "rabbit", "river", "rocket", "saddle", "salmon", "shadow",
            "silver", "spider", "statue", "stone", "sunset", "tiger", "tomato", "tunnel", "turtle", "umbrella",
            "valley", "velvet", "violin", "wagon", "walnut", "window", "winter", "wizard", "yogurt", "zebra",
            "blanket", "button", "carpet", "desert", "fountain", "lobster", "magnet", "puzzle", "teapot", "thunder"
        )
    }

    data class Plan(val study: List<String>, val test: List<Pair<String, Boolean>>, val delaySec: Int)

    fun studyCount(level: Int) = when (level) { 1 -> 8; 2 -> 12; else -> 16 }

    fun generate(level: Int): Plan {
        val n = studyCount(level)
        val shuffled = WORDS.shuffled(random)
        val study = shuffled.take(n)
        val distract = shuffled.drop(n).take(n)
        val test = (study.map { it to true } + distract.map { it to false }).shuffled(random)
        return Plan(study, test, if (level >= 3) 30 else 20)
    }
}

// ---------------------------------------------------------------- Reasoning

data class SequenceQuestion(val shown: List<Long>, val answer: Long, val options: List<Long>, val rule: String)

class ReasoningTraining(private val random: Random = Random.Default) {
    fun questionCount(level: Int) = when (level) { 1 -> 10; 2 -> 12; else -> 15 }

    fun generate(level: Int): SequenceQuestion {
        val kinds = when (level) { 1 -> listOf(0, 1); 2 -> listOf(0, 1, 2, 3); else -> listOf(1, 2, 3, 4, 5) }
        val kind = kinds[random.nextInt(kinds.size)]
        val terms = mutableListOf<Long>()
        val rule: String
        when (kind) {
            0 -> {
                val a = random.nextLong(1, 21); val d = random.nextLong(2, 10)
                for (i in 0 until 6) terms.add(a + i * d); rule = "Add $d each time"
            }
            1 -> {
                val a = random.nextLong(1, 6); val r = random.nextLong(2, 4)
                var x = a; for (i in 0 until 6) { terms.add(x); x *= r }; rule = "Multiply by $r each time"
            }
            2 -> {
                val a = random.nextLong(1, 15); val b = random.nextLong(20, 40)
                val d1 = random.nextLong(2, 6); val d2 = random.nextLong(-5, -1)
                for (i in 0 until 6) terms.add(if (i % 2 == 0) a + (i / 2) * d1 else b + (i / 2) * d2)
                rule = "Two interleaved sequences (+$d1 and $d2)"
            }
            3 -> {
                val k = random.nextLong(1, 7)
                for (i in 0 until 6) terms.add((k + i) * (k + i)); rule = "Consecutive square numbers"
            }
            4 -> {
                var x0 = random.nextLong(1, 6); var x1 = random.nextLong(1, 7)
                terms.add(x0); terms.add(x1)
                for (i in 2 until 6) { val x2 = x0 + x1; terms.add(x2); x0 = x1; x1 = x2 }
                rule = "Each term is the sum of the previous two"
            }
            else -> {
                val a = random.nextLong(1, 11); val d0 = random.nextLong(1, 5)
                var x = a; terms.add(x)
                for (i in 1 until 6) { x += d0 + (i - 1); terms.add(x) }
                rule = "The difference grows by 1 each step"
            }
        }
        val answer = terms[5]
        val lastDiff = terms[4] - terms[3]
        val candidates = linkedSetOf(answer + 1, answer - 1, answer + 2, answer - 2, terms[4] + lastDiff,
            answer + lastDiff, answer * 2, answer - lastDiff, answer + 3)
        val distractors = candidates.filter { it != answer && it > 0 }.shuffled(random).take(3).toMutableList()
        var pad = 4L
        while (distractors.size < 3) { val c = answer + pad++; if (c !in distractors) distractors.add(c) }
        val options = (distractors + answer).shuffled(random)
        return SequenceQuestion(terms.take(5), answer, options, rule)
    }
}

// ---------------------------------------------------------------- Verbal

data class VerbalQuestion(val word: String, val answer: String, val options: List<String>)

class VerbalTraining(private val random: Random = Random.Default) {
    companion object {
        val BANK: List<Triple<String, String, Int>> = listOf(
            Triple("happy", "glad", 1), Triple("big", "large", 1), Triple("fast", "quick", 1),
            Triple("start", "begin", 1), Triple("end", "finish", 1), Triple("small", "tiny", 1),
            Triple("angry", "mad", 1), Triple("smart", "clever", 1), Triple("rich", "wealthy", 1),
            Triple("shut", "close", 1), Triple("scared", "afraid", 1), Triple("house", "home", 1),
            Triple("sick", "ill", 1), Triple("gift", "present", 1), Triple("choose", "pick", 1),
            Triple("abundant", "plentiful", 2), Triple("brief", "short", 2), Triple("conceal", "hide", 2),
            Triple("fragile", "delicate", 2), Triple("vacant", "empty", 2), Triple("assist", "help", 2),
            Triple("purchase", "buy", 2), Triple("rigid", "stiff", 2), Triple("ancient", "antique", 2),
            Triple("honest", "truthful", 2), Triple("eager", "keen", 2), Triple("gloomy", "dismal", 2),
            Triple("reveal", "disclose", 2), Triple("accurate", "precise", 2), Triple("odd", "strange", 2),
            Triple("ubiquitous", "omnipresent", 3), Triple("ephemeral", "fleeting", 3), Triple("candid", "frank", 3),
            Triple("obstinate", "stubborn", 3), Triple("benevolent", "charitable", 3), Triple("lucid", "clear", 3),
            Triple("meticulous", "thorough", 3), Triple("frugal", "thrifty", 3), Triple("garrulous", "talkative", 3),
            Triple("voracious", "ravenous", 3), Triple("laconic", "terse", 3), Triple("prudent", "sensible", 3),
            Triple("placid", "calm", 3), Triple("enigmatic", "mysterious", 3), Triple("cordial", "friendly", 3)
        )
    }

    val questionCount = 12

    fun generate(level: Int): List<VerbalQuestion> {
        val pool = BANK.filter { it.third == level.coerceIn(1, 3) }
        val answers = pool.map { it.second }
        return pool.shuffled(random).take(questionCount).map { (word, answer, _) ->
            val distractors = answers.filter { it != answer }.shuffled(random).take(3)
            VerbalQuestion(word, answer, (distractors + answer).shuffled(random))
        }
    }
}

// ---------------------------------------------------------------- Spatial

data class Cell(val x: Int, val y: Int)

data class RotationTrial(val a: List<Cell>, val b: List<Cell>, val isMirror: Boolean)

class SpatialTraining(private val random: Random = Random.Default) {
    val trialCount = 16
    fun cellCount(level: Int) = when (level) { 1 -> 5; 2 -> 6; else -> 7 }

    companion object {
        fun normalize(cells: Collection<Cell>): List<Cell> {
            val minX = cells.minOf { it.x }
            val minY = cells.minOf { it.y }
            return cells.map { Cell(it.x - minX, it.y - minY) }.sortedWith(compareBy({ it.y }, { it.x }))
        }

        fun rotate(cells: List<Cell>, times: Int): List<Cell> {
            var c: List<Cell> = cells
            repeat(((times % 4) + 4) % 4) { c = c.map { Cell(-it.y, it.x) } }
            return normalize(c)
        }

        fun mirror(cells: List<Cell>): List<Cell> = normalize(cells.map { Cell(-it.x, it.y) })

        fun isRotationOf(a: List<Cell>, b: List<Cell>): Boolean {
            val nb = normalize(b)
            return (0..3).any { rotate(a, it) == nb }
        }

        fun isChiral(piece: List<Cell>): Boolean = !isRotationOf(piece, mirror(piece))
    }

    fun randomPiece(n: Int): List<Cell> {
        val set = linkedSetOf(Cell(0, 0))
        val dirs = listOf(Cell(1, 0), Cell(-1, 0), Cell(0, 1), Cell(0, -1))
        while (set.size < n) {
            val base = set.elementAt(random.nextInt(set.size))
            val d = dirs[random.nextInt(4)]
            set.add(Cell(base.x + d.x, base.y + d.y))
        }
        return normalize(set)
    }

    fun generate(level: Int): RotationTrial {
        var piece: List<Cell>
        do { piece = randomPiece(cellCount(level)) } while (!isChiral(piece))
        val isMirror = random.nextBoolean()
        val k = random.nextInt(1, 4)
        val b = rotate(if (isMirror) mirror(piece) else piece, k)
        return RotationTrial(piece, b, isMirror)
    }
}

// ---------------------------------------------------------------- Creativity

class CreativityTraining(private val random: Random = Random.Default) {
    companion object {
        val OBJECTS = listOf(
            "a brick", "a paperclip", "a newspaper", "a plastic bottle", "a shoe", "a spoon", "a blanket",
            "a cardboard box", "a rubber band", "a bucket", "a towel", "an old tyre", "a pencil", "a sock",
            "a key", "a tin can", "a coat hanger", "an umbrella"
        )
    }

    fun durationSec(level: Int) = when (level) { 1 -> 90; 2 -> 120; else -> 180 }
    fun target(level: Int) = when (level) { 1 -> 8; 2 -> 10; else -> 14 }
    fun pick(): String = OBJECTS[random.nextInt(OBJECTS.size)]

    fun uniqueIdeas(ideas: List<String>): Int =
        ideas.map { it.trim().lowercase() }.filter { it.length >= 3 }.toSet().size

    fun score(unique: Int, level: Int): Int = (unique * 100 / target(level)).coerceAtMost(100)
}

// ---------------------------------------------------------------- Emotional regulation

object EmotionalRegulation {
    val reappraisalPrompts = listOf(
        "Think of something that is bothering you. How might you see it one year from now?",
        "What would you say to a good friend who had this exact worry?",
        "Name one part of this situation you can influence, and one you can let go of.",
        "What is a more balanced way to describe what is happening, without exaggerating or dismissing it?",
        "What have you already handled in the past that was harder than this?"
    )

    fun breathingSeconds(level: Int) = when (level) { 1 -> 60; 2 -> 90; else -> 120 }

    /** 50 = no change; each point of self-rated stress reduction adds 10. */
    fun score(before: Int, after: Int): Int = (50 + (before - after) * 10).coerceIn(0, 100)
}

// ---------------------------------------------------------------- Spatial sequence (Corsi blocks)

class SpatialSequenceTraining(private val random: Random = Random.Default) {
    fun gridSize(level: Int) = if (level >= 3) 4 else 3
    fun startLength(level: Int) = when (level) { 1 -> 3; 2 -> 4; else -> 5 }

    /** Sequence of cell indices with no immediate repeats. */
    fun generate(length: Int, gridSize: Int): List<Int> {
        val cells = gridSize * gridSize
        val out = mutableListOf<Int>()
        while (out.size < length) {
            val c = random.nextInt(cells)
            if (out.isEmpty() || out.last() != c) out.add(c)
        }
        return out
    }
}
