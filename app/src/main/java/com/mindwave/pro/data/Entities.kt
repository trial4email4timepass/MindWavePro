package com.mindwave.pro.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One listening / meditation / breathing session. */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,          // "Sound", "Breathing", "Guided", "Local audio"
    val name: String,
    val startedAt: Long,
    val durationSec: Int,
    val carrierHz: Double = 0.0,
    val beatHz: Double = 0.0,
    val toneMode: String = "",
    /** Personal rating 1..5 of how relaxed/focused the user felt; 0 = not rated. */
    val rating: Int = 0
)

/** One completed cognitive-training exercise. */
@Entity(tableName = "training_results")
data class TrainingResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val level: Int,
    val score: Int,
    val accuracy: Double,
    val avgReactionMs: Long,
    val timestamp: Long,
    /** True if a MindWave sound programme was playing during the exercise. */
    val withSound: Boolean,
    val soundLabel: String = "",
    val detail: String = "",
    /** Experiment condition tag, e.g. "sound", "silence", "neutral", "breath", "nobreath"; "" if none. */
    val condition: String = "",
    /** Confidence calibration 0..1 (1 = confidence matched accuracy); -1 when not measured. */
    val calibration: Double = -1.0
)

@Entity(tableName = "sleep_entries")
data class SleepEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val bedtime: String,
    val wakeTime: String,
    val quality: Int,
    val notes: String,
    val timestamp: Long
)

/** A spaced-retrieval flashcard. */
@Entity(tableName = "cards")
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deck: String,
    val front: String,
    val back: String,
    val ease: Double = 2.5,
    val intervalDays: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val dueAt: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)

/** Daily readiness / mood check-in. */
@Entity(tableName = "checkins")
data class CheckInEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val mood: Int,            // 1..5
    val stress: Int,          // 0..10
    val sleepQuality: Int,    // 1..5, 0 = not given
    val reactionMs: Long,     // median simple reaction time, 0 = not measured
    val falseStarts: Int,
    val readiness: Int,       // 0..100
    val label: String         // "Push", "Normal", "Recover"
)
