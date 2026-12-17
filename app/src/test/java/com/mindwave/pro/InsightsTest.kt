package com.mindwave.pro

import com.mindwave.pro.training.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {

    @Test
    fun spacedRepetitionGrowsIntervals() {
        var s = CardState(2.5, 0, 0, 0)
        s = SpacedRepetition.next(s, Grade.GOOD); assertEquals(1, s.intervalDays)
        s = SpacedRepetition.next(s, Grade.GOOD); assertEquals(6, s.intervalDays)
        s = SpacedRepetition.next(s, Grade.GOOD); assertTrue(s.intervalDays >= 14)
        val failed = SpacedRepetition.next(s, Grade.AGAIN)
        assertEquals(0, failed.intervalDays)
        assertEquals(1, failed.lapses)
        assertTrue(failed.ease < s.ease)
        assertTrue(SpacedRepetition.next(CardState(1.3, 10, 5, 0), Grade.AGAIN).ease >= 1.3)
    }

    @Test
    fun readinessLabels() {
        val good = Readiness.score(ReadinessInput(5, 1, 5, 250, 0, 300))
        val bad = Readiness.score(ReadinessInput(1, 9, 1, 400, 3, 300))
        assertEquals("Push", Readiness.label(good))
        assertEquals("Recover", Readiness.label(bad))
        assertEquals(300L, Readiness.median(listOf(400, 200, 300)))
    }

    @Test
    fun sleepStats() {
        assertEquals(23 * 60 + 30, SleepStats.parseMinutes("23:30"))
        assertNull(SleepStats.parseMinutes("25:00"))
        assertEquals(8.0, SleepStats.durationHours("23:00", "07:00")!!, 1e-9)
        // 23:00 and 01:00 are 2 h apart, not 22 h.
        val spread = SleepStats.bedtimeSpreadMinutes(listOf("23:00", "01:00", "00:00"))!!
        assertTrue(spread < 60)
        assertNull(SleepStats.bedtimeSpreadMinutes(listOf("23:00")))
    }

    @Test
    fun experimentVerdicts() {
        val ctrl = listOf(0.6, 0.62, 0.58, 0.61)
        val better = listOf(0.8, 0.82, 0.79, 0.81)
        val s = { c: String, a: List<Double> -> Experiments.stats(c, a, emptyList()) }
        assertEquals(Verdict.HELPS, Experiments.compare(s("sound", better), better, s("silence", ctrl), ctrl).verdict)
        assertEquals(Verdict.HURTS, Experiments.compare(s("sound", ctrl), ctrl, s("silence", better), better).verdict)
        assertEquals(Verdict.INSUFFICIENT, Experiments.compare(s("sound", better.take(2)), better.take(2), s("silence", ctrl), ctrl).verdict)
        val same = listOf(0.7, 0.72, 0.69, 0.71)
        assertEquals(Verdict.NO_DIFFERENCE, Experiments.compare(s("a", same), same, s("b", same.reversed()), same.reversed()).verdict)
        assertEquals("silence", Experiments.conditionFor(Experiments.SOUND, 1))
        assertEquals("sound", Experiments.conditionFor(Experiments.SOUND, 3))
    }

    @Test
    fun metacognitionCalibration() {
        val perfect = Metacognition.calibration(listOf(0.95, 0.95, 0.5), listOf(true, true, false))
        val poor = Metacognition.calibration(listOf(0.95, 0.95, 0.95), listOf(false, false, false))
        assertTrue(perfect > poor)
        assertTrue(Metacognition.bias(listOf(0.95, 0.95), listOf(false, false)) > 0)
    }

    @Test
    fun dailyPlanReflectsProgress() {
        val plan = DailyPlan.build(PlanInputs(true, "Recover", false, 12, 2, 1, 0, 5, Domain.MEMORY))
        assertTrue(plan.first { it.key == "checkin" }.done)
        assertTrue(plan.first { it.key == "move" }.done)
        assertTrue(!plan.first { it.key == "calm" }.done)
        assertTrue(plan.first { it.key == "train" }.done) // recover day target is 1
        assertEquals("exercise/MEMORY", plan.first { it.key == "train" }.route)
    }

    @Test
    fun lifeGoalsMapToDomains() {
        assertTrue(Domain.SPEED in LifeGoals.focusDomains(setOf("speed")))
        assertTrue(LifeGoals.focusDomains(emptySet()).isEmpty())
    }
}
