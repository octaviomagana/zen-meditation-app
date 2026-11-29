package com.example.model

enum class ThemePreference(val id: String, val label: String) {
    SYSTEM("system", "Adaptive (System)"),
    WASHI_LIGHT("washi_light", "Washi Light"),
    TEMPLE_DARK("temple_dark", "Temple Night")
    ;

    companion object {
        fun fromId(id: String?): ThemePreference =
            entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

data class MeditationInterval(
    val id: Long = 0L,
    val orderIndex: Int,
    val title: String,
    val durationMinutes: Int,
    val bellTone: BellTone
)

data class MeditationPreset(
    val id: Long = 0L,
    val name: String,
    val totalMinutes: Int,
    val settleInSeconds: Int = 10,
    val startBellTone: BellTone = BellTone.DEEP_SINGING_BOWL,
    val endBellTone: BellTone = BellTone.TEMPLE_BONSHO,
    val intervals: List<MeditationInterval> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val isDefaultSeed: Boolean = false
)

enum class TimelineCueType {
    START,
    INTERVAL,
    OPEN_STILLNESS,
    END_TRIPLE
}

data class TimelineCue(
    val minuteMark: Int,
    val durationMinutes: Int,
    val label: String,
    val bellTone: BellTone,
    val type: TimelineCueType
)

/**
 * Computes auto-calculated start timestamps from segment durations.
 * - Minute 0 always rings [MeditationPreset.startBellTone].
 * - Interval 0 begins at minute 0 (with the start bell).
 * - Each subsequent interval rings its custom [MeditationInterval.bellTone] at the cumulative minute mark.
 * - If custom intervals sum to less than [MeditationPreset.totalMinutes], the remaining minutes form
 *   an Open Stillness phase starting with a gentle bell cue (if intervals exist) before the 3x end bell.
 */
fun MeditationPreset.computeTimelineCues(): List<TimelineCue> {
    val safeTotal = totalMinutes.coerceAtLeast(1)
    if (intervals.isEmpty()) {
        return listOf(
            TimelineCue(
                minuteMark = 0,
                durationMinutes = safeTotal,
                label = "Meditation Starts",
                bellTone = startBellTone,
                type = TimelineCueType.START
            ),
            TimelineCue(
                minuteMark = safeTotal,
                durationMinutes = 0,
                label = "Meditation Ends (3x Bell)",
                bellTone = endBellTone,
                type = TimelineCueType.END_TRIPLE
            )
        )
    }

    val cues = mutableListOf<TimelineCue>()
    var cursorMinute = 0
    intervals.sortedBy { it.orderIndex }.forEachIndexed { index, interval ->
        val segDuration = interval.durationMinutes.coerceAtLeast(1)
        if (cursorMinute >= safeTotal) return@forEachIndexed
        val clampedDuration = minOf(segDuration, safeTotal - cursorMinute)
        val cueType = if (index == 0) TimelineCueType.START else TimelineCueType.INTERVAL
        val bell = if (index == 0) startBellTone else interval.bellTone
        cues += TimelineCue(
            minuteMark = cursorMinute,
            durationMinutes = clampedDuration,
            label = interval.title.ifBlank { "Interval ${index + 1}" },
            bellTone = bell,
            type = cueType
        )
        cursorMinute += clampedDuration
    }

    if (cursorMinute < safeTotal) {
        cues += TimelineCue(
            minuteMark = cursorMinute,
            durationMinutes = safeTotal - cursorMinute,
            label = "Open Stillness",
            bellTone = startBellTone,
            type = TimelineCueType.OPEN_STILLNESS
        )
    }

    cues += TimelineCue(
        minuteMark = safeTotal,
        durationMinutes = 0,
        label = "Meditation Ends (3x Bell)",
        bellTone = endBellTone,
        type = TimelineCueType.END_TRIPLE
    )
    return cues
}

data class MeditationSessionLog(
    val id: Long = 0L,
    val presetName: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val completedAtTimestamp: Long,
    val wasCompletedFully: Boolean
)

enum class TimerPhase {
    IDLE,
    SETTLING_IN,
    MEDITATING,
    COMPLETED
}

data class ActiveTimerState(
    val phase: TimerPhase = TimerPhase.IDLE,
    val preset: MeditationPreset? = null,
    val remainingPrepSeconds: Int = 0,
    val elapsedMillis: Long = 0L,
    val totalMillis: Long = 0L,
    val isPaused: Boolean = false,
    val currentIntervalTitle: String = "",
    val nextBellMinuteMark: Int? = null,
    val nextBellLabel: String? = null,
    val endBellStrikeIndex: Int = 0 // 1, 2, 3 during triple-bell completion
)
