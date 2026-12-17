package com.mindwave.pro.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Builds a plain CSV report of all locally stored records. */
object CsvExport {

    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())

    private fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
    private fun t(ms: Long) = fmt.format(Instant.ofEpochMilli(ms))

    fun build(
        sessions: List<SessionEntity>,
        results: List<TrainingResultEntity>,
        sleep: List<SleepEntryEntity>,
        checkIns: List<CheckInEntity> = emptyList(),
        cards: List<CardEntity> = emptyList()
    ): String = buildString {
        appendLine("MindWave Pro data export")
        appendLine("Practice scores are app metrics, not validated psychological or IQ tests.")
        appendLine()
        appendLine("SESSIONS")
        appendLine("date,type,name,duration_min,carrier_hz,beat_hz,mode,rating")
        sessions.forEach {
            appendLine(listOf(t(it.startedAt), q(it.type), q(it.name), "%.1f".format(it.durationSec / 60.0),
                "%.1f".format(it.carrierHz), "%.1f".format(it.beatHz), it.toneMode, it.rating).joinToString(","))
        }
        appendLine()
        appendLine("TRAINING")
        appendLine("date,domain,level,score,accuracy_pct,avg_reaction_ms,with_sound,sound,condition,calibration,detail")
        results.forEach {
            appendLine(listOf(t(it.timestamp), it.domain, it.level, it.score, "%.0f".format(it.accuracy * 100),
                it.avgReactionMs, it.withSound, q(it.soundLabel), it.condition,
                if (it.calibration < 0) "" else "%.2f".format(it.calibration), q(it.detail)).joinToString(","))
        }
        appendLine()
        appendLine("SLEEP DIARY")
        appendLine("date,bedtime,wake_time,quality_1_to_5,notes")
        sleep.forEach {
            appendLine(listOf(it.date, it.bedtime, it.wakeTime, it.quality, q(it.notes)).joinToString(","))
        }
        appendLine()
        appendLine("CHECK-INS")
        appendLine("date,mood_1_5,stress_0_10,sleep_quality,reaction_ms,false_starts,readiness,label")
        checkIns.forEach {
            appendLine(listOf(t(it.timestamp), it.mood, it.stress, it.sleepQuality, it.reactionMs, it.falseStarts,
                it.readiness, it.label).joinToString(","))
        }
        appendLine()
        appendLine("LEARNING CARDS")
        appendLine("deck,front,back,reps,lapses,interval_days")
        cards.forEach {
            appendLine(listOf(q(it.deck), q(it.front), q(it.back), it.reps, it.lapses, it.intervalDays).joinToString(","))
        }
    }
}
