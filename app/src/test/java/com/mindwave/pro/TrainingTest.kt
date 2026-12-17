package com.mindwave.pro

import com.mindwave.pro.training.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TrainingTest {

    @Test
    fun digitSpanChecksForwardAndReverse() {
        val m = MemoryTraining(Random(1))
        val seq = m.generateSequence(5)
        assertEquals(5, seq.size)
        assertTrue(seq.all { it in 1..9 })
        assertTrue(m.checkAnswer(seq, seq))
        assertTrue(m.checkAnswer(seq, seq.reversed(), reverse = true))
    }

    @Test
    fun nBackMatchesAreConsistent() {
        for (level in 1..3) {
            val t = NBackTraining(Random(level)).generate(level)
            val n = level
            t.forEachIndexed { i, trial -> assertEquals(i >= n && t[i - n].letter == trial.letter, trial.isMatch) }
            assertTrue(t.count { it.isMatch } > 0)
        }
    }

    @Test
    fun attentionAccuracy() {
        val g = AttentionTraining(Random(3))
        val trials = g.generate(1)
        assertEquals(1.0, g.accuracy(trials, trials.map { it.isTarget }), 1e-9)
        assertEquals(0.0, g.accuracy(trials, trials.map { !it.isTarget }), 1e-9)
    }

    @Test
    fun stroopLevelsChangeCongruence() {
        val easy = StroopTraining(Random(1)).generate(1).count { it.congruent }
        val hard = StroopTraining(Random(1)).generate(3).count { it.congruent }
        assertTrue(easy > hard)
    }

    @Test
    fun taskSwitchAnswers() {
        assertTrue(SwitchTrial(3, ruleParity = true, isSwitch = false).leftIsCorrect)
        assertFalse(SwitchTrial(8, ruleParity = true, isSwitch = false).leftIsCorrect)
        assertTrue(SwitchTrial(2, ruleParity = false, isSwitch = true).leftIsCorrect)
        assertFalse(SwitchTrial(7, ruleParity = false, isSwitch = true).leftIsCorrect)
    }

    @Test
    fun reasoningQuestionsAreWellFormed() {
        val g = ReasoningTraining(Random(11))
        repeat(300) {
            val q = g.generate(1 + it % 3)
            assertEquals(5, q.shown.size)
            assertEquals(4, q.options.size)
            assertEquals(4, q.options.toSet().size)
            assertTrue(q.answer in q.options)
        }
    }

    @Test
    fun verbalQuestionsHaveOneAnswer() {
        for (level in 1..3) {
            val qs = VerbalTraining(Random(level)).generate(level)
            assertEquals(12, qs.size)
            qs.forEach { assertTrue(it.answer in it.options); assertEquals(4, it.options.toSet().size) }
        }
    }

    @Test
    fun wordRecallTestHasEqualOldAndNew() {
        val p = WordRecallTraining(Random(2)).generate(2)
        assertEquals(12, p.study.size)
        assertEquals(12, p.test.count { it.second })
        assertEquals(12, p.test.count { !it.second })
        assertEquals(24, p.test.map { it.first }.toSet().size)
    }

    @Test
    fun rotationTrialsAreUnambiguous() {
        val g = SpatialTraining(Random(5))
        repeat(100) {
            val t = g.generate(1 + it % 3)
            assertEquals(!t.isMirror, SpatialTraining.isRotationOf(t.a, t.b))
        }
    }

    @Test
    fun corsiSequenceHasNoImmediateRepeats() {
        val s = SpatialSequenceTraining(Random(4)).generate(9, 3)
        assertEquals(9, s.size)
        for (i in 1 until s.size) assertNotEquals(s[i - 1], s[i])
        assertTrue(s.all { it in 0..8 })
    }

    @Test
    fun creativityCountsUniqueIdeas() {
        val c = CreativityTraining(Random(1))
        assertEquals(2, c.uniqueIdeas(listOf("Doorstop", "doorstop ", "paperweight", "x")))
        assertEquals(100, c.score(50, 1))
    }

    @Test
    fun emotionalScore() {
        assertEquals(50, EmotionalRegulation.score(5, 5))
        assertEquals(80, EmotionalRegulation.score(7, 4))
        assertEquals(0, EmotionalRegulation.score(0, 10))
    }

    private fun r(domain: Domain, acc: Double, t: Long, level: Int = 1, score: Int = (acc * 100).toInt()) =
        ResultLite(domain.name, level, score, acc, t, false)

    @Test
    fun adaptiveDifficultyMovesUpAndDown() {
        assertEquals(1, AdaptiveDifficulty.recommendLevel(emptyList()))
        assertEquals(2, AdaptiveDifficulty.recommendLevel(listOf(r(Domain.SPEED, 0.9, 1), r(Domain.SPEED, 0.95, 2))))
        assertEquals(1, AdaptiveDifficulty.recommendLevel(listOf(r(Domain.SPEED, 0.4, 2, 2))))
        assertEquals(2, AdaptiveDifficulty.recommendLevel(listOf(r(Domain.SPEED, 0.7, 2, 2))))
    }

    @Test
    fun coachPrefersUntriedAndGoalDomains() {
        val now = 100L * 86_400_000L
        val all = Domain.values().map { r(it, 0.8, now - 1000) }
        val tips = BrainCoach.recommend(all, now, 3, focusDomains = setOf(Domain.SPATIAL))
        assertEquals(Domain.SPATIAL, tips.first().domain)
        val fresh = BrainCoach.recommend(emptyList(), now, 3)
        assertTrue(fresh.first().title.contains("baseline"))
    }

    @Test
    fun coachEasesLevelOnRecoverDays() {
        val now = 10L * 86_400_000L
        val rs = listOf(r(Domain.REASONING, 0.8, now - 5000, 3))
        val normal = BrainCoach.recommend(rs, now, 10).first { it.domain == Domain.REASONING }
        val recover = BrainCoach.recommend(rs, now, 10, readinessLabel = "Recover").first { it.domain == Domain.REASONING }
        assertEquals(normal.level - 1, recover.level)
    }

    @Test
    fun soundVsSilenceExcludesSelfReported() {
        val rs = listOf(
            ResultLite(Domain.ATTENTION.name, 1, 90, 0.9, 1, true),
            ResultLite(Domain.ATTENTION.name, 1, 70, 0.7, 2, false),
            ResultLite(Domain.CREATIVITY.name, 1, 100, 1.0, 3, true)
        )
        val c = BrainCoach.soundVsSilence(rs)
        assertEquals(1, c.withSoundN)
        assertEquals(0.9, c.withSoundAvg!!, 1e-9)
    }
}
