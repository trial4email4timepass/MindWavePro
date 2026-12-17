package com.mindwave.pro.training

/** Minimal view of a stored result, so coaching logic stays free of Android/Room types. */
data class ResultLite(
    val domain: String,
    val level: Int,
    val score: Int,
    val accuracy: Double,
    val timestamp: Long,
    val withSound: Boolean
)

data class DomainStats(
    val domain: Domain,
    val count: Int,
    val baseline: Int?,
    val recentAverage: Double?,
    val best: Int?,
    val lastTimestamp: Long?
) {
    /** Change of the recent average relative to the first (baseline) score. */
    val changeFromBaseline: Double?
        get() = if (baseline != null && recentAverage != null) recentAverage - baseline else null
}

object AdaptiveDifficulty {
    /**
     * Two consecutive results at >= 85% accuracy move up a level;
     * a result below 55% moves down. Otherwise stay.
     */
    fun recommendLevel(domainResults: List<ResultLite>): Int {
        if (domainResults.isEmpty()) return 1
        val sorted = domainResults.sortedByDescending { it.timestamp }
        val last = sorted.first().level.coerceIn(1, 3)
        val sameLevel = sorted.takeWhile { it.level == last }.take(2)
        return when {
            sameLevel.size == 2 && sameLevel.all { it.accuracy >= 0.85 } -> minOf(3, last + 1)
            sorted.first().accuracy < 0.55 -> maxOf(1, last - 1)
            else -> last
        }
    }
}

data class CoachTip(
    val domain: Domain,
    val title: String,
    val reason: String,
    val level: Int,
    val soundPresetId: String?
)

data class SoundComparison(
    val withSoundAvg: Double?,
    val withSoundN: Int,
    val silenceAvg: Double?,
    val silenceN: Int
) {
    val enoughData: Boolean get() = withSoundN >= 5 && silenceN >= 5
}

object BrainCoach {

    private const val DAY = 24L * 60 * 60 * 1000

    fun stats(results: List<ResultLite>): List<DomainStats> = Domain.values().map { d ->
        val rs = results.filter { it.domain == d.name }.sortedBy { it.timestamp }
        DomainStats(
            domain = d,
            count = rs.size,
            baseline = rs.firstOrNull()?.score,
            recentAverage = if (rs.isEmpty()) null else rs.takeLast(3).map { it.score }.average(),
            best = rs.maxOfOrNull { it.score },
            lastTimestamp = rs.lastOrNull()?.timestamp
        )
    }

    /** Optional sound environment per domain. Always presented as optional. */
    fun soundFor(domain: Domain): String? = when (domain) {
        Domain.ATTENTION, Domain.SPEED, Domain.EXECUTIVE -> "focus"
        Domain.WORKING_MEMORY, Domain.MEMORY -> "memory"
        Domain.REASONING -> "reasoning"
        Domain.CREATIVITY -> "creative"
        Domain.EMOTIONAL -> "stress_relief"
        Domain.VERBAL -> "reading"
        Domain.SPATIAL -> "clear_thinking"
    }

    fun recommend(
        results: List<ResultLite>,
        now: Long,
        max: Int = 3,
        focusDomains: Set<Domain> = emptySet(),
        readinessLabel: String? = null
    ): List<CoachTip> {
        val recover = readinessLabel == "Recover"
        val scored = Domain.values().map { d ->
            val rs = results.filter { it.domain == d.name }
            val baseLevel = AdaptiveDifficulty.recommendLevel(rs)
            val level = if (recover) maxOf(1, baseLevel - 1) else baseLevel
            val focusBoost = if (d in focusDomains) 25.0 else 0.0
            if (rs.isEmpty()) {
                Triple(1000.0 - d.ordinal + focusBoost, d, CoachTip(d, "Take your ${d.title} baseline",
                    "No results yet. A first attempt sets your personal baseline.", 1, null))
            } else {
                val sorted = rs.sortedBy { it.timestamp }
                val days = ((now - sorted.last().timestamp) / DAY).toDouble()
                val baseline = sorted.first().score
                val recent = sorted.takeLast(3).map { it.score }.average()
                val accuracy = sorted.takeLast(3).map { it.accuracy }.average()
                var priority = days * 6 + (1.0 - accuracy) * 40
                val reason = when {
                    days >= 7 -> "Not practised for ${days.toInt()} days."
                    recent < baseline -> "Recent average (${recent.toInt()}) is below your baseline ($baseline)."
                    accuracy < 0.7 -> "Accuracy is ${(accuracy * 100).toInt()}% – more practice at this level should help."
                    else -> "Keep this skill active; recent average ${recent.toInt()}."
                }
                if (recent < baseline) priority += 20
                priority += focusBoost
                val fullReason = reason + (if (d in focusDomains) " Linked to your personal goals." else "") +
                    (if (recover) " Readiness is low today, so the level is eased." else "")
                Triple(priority, d, CoachTip(d, "Practise ${d.title}", fullReason, level, soundFor(d)))
            }
        }
        return scored.sortedByDescending { it.first }.take(max).map { it.third }
    }

    /** Domains with no result in the last 7 days (the weekly assessment checklist). */
    fun dueThisWeek(results: List<ResultLite>, now: Long): List<Domain> = Domain.values().filter { d ->
        results.none { it.domain == d.name && now - it.timestamp < 7 * DAY }
    }

    /**
     * Compares average accuracy with and without a sound programme playing, excluding
     * self-reported domains. This is an observational comparison, not proof of cause.
     */
    fun soundVsSilence(results: List<ResultLite>, domain: Domain? = null): SoundComparison {
        val measured = results.filter { r ->
            val d = Domain.values().firstOrNull { it.name == r.domain }
            d != null && !d.selfReported && (domain == null || d == domain)
        }
        val ws = measured.filter { it.withSound }
        val ns = measured.filter { !it.withSound }
        return SoundComparison(
            if (ws.isEmpty()) null else ws.map { it.accuracy }.average(), ws.size,
            if (ns.isEmpty()) null else ns.map { it.accuracy }.average(), ns.size
        )
    }

    /** Average score per domain within [from, to). */
    fun periodAverages(results: List<ResultLite>, from: Long, to: Long): Map<Domain, Double> =
        Domain.values().mapNotNull { d ->
            val rs = results.filter { it.domain == d.name && it.timestamp in from until to }
            if (rs.isEmpty()) null else d to rs.map { it.score }.average()
        }.toMap()
}
