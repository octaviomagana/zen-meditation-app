package com.example

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.model.ActiveTimerState
import com.example.model.BellTone
import com.example.model.MeditationInterval
import com.example.model.MeditationPreset
import com.example.model.TimerPhase
import com.example.model.computeTimelineCues
import com.example.ui.screens.SanctuaryScreen
import com.example.ui.screens.computeActiveCueMinuteMark
import com.example.ui.screens.isTimelineCueActive
import com.example.ui.screens.isTimelineCuePassed
import com.example.ui.theme.ZazenBellTheme
import com.example.ui.viewmodel.SanctuaryUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SanctuaryBellScheduleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val shamathaPreset = MeditationPreset(
        id = 1L,
        name = "Shamatha Focus",
        totalMinutes = 24,
        settleInSeconds = 10,
        startBellTone = BellTone.DEEP_SINGING_BOWL,
        endBellTone = BellTone.TEMPLE_BONSHO,
        intervals = listOf(
            MeditationInterval(
                orderIndex = 0,
                title = "Body",
                durationMinutes = 4,
                bellTone = BellTone.DEEP_SINGING_BOWL
            ),
            MeditationInterval(
                orderIndex = 1,
                title = "Belly",
                durationMinutes = 4,
                bellTone = BellTone.CRYSTAL_LOTUS
            ),
            MeditationInterval(
                orderIndex = 2,
                title = "Nose",
                durationMinutes = 4,
                bellTone = BellTone.TIBETAN_TINGSHA
            )
        )
    )

    @Test
    fun idleAndSettlingInPhases_haveNoActiveOrPassedChips() {
        val cues = shamathaPreset.computeTimelineCues()
        for (phase in listOf(TimerPhase.IDLE, TimerPhase.SETTLING_IN)) {
            val activeMark = computeActiveCueMinuteMark(phase, cues, elapsedMillis = 5 * 60_000L)
            assertNull(activeMark)
            cues.forEach { cue ->
                assertFalse(isTimelineCueActive(cue, activeMark))
                assertFalse(isTimelineCuePassed(cue, activeMark))
            }
        }
    }

    @Test
    fun meditatingInFirstInterval_onlyStartChipIsActiveAndNonePassed() {
        val cues = shamathaPreset.computeTimelineCues() // marks: 0, 4, 8, 12, 24
        val activeMark = computeActiveCueMinuteMark(
            phase = TimerPhase.MEDITATING,
            cues = cues,
            elapsedMillis = 3 * 60_000L + 59_000L
        )
        assertEquals(0, activeMark)

        assertEquals(listOf(0), cues.filter { isTimelineCueActive(it, activeMark) }.map { it.minuteMark })
        assertEquals(emptyList<Int>(), cues.filter { isTimelineCuePassed(it, activeMark) }.map { it.minuteMark })
    }

    @Test
    fun meditatingInMiddleInterval_onlyCurrentChipIsActiveAndStrictlyEarlierArePassed() {
        val cues = shamathaPreset.computeTimelineCues() // marks: 0, 4, 8, 12, 24
        val activeMark = computeActiveCueMinuteMark(
            phase = TimerPhase.MEDITATING,
            cues = cues,
            elapsedMillis = 9 * 60_000L + 30_000L
        )
        assertEquals(8, activeMark)

        assertEquals(listOf(8), cues.filter { isTimelineCueActive(it, activeMark) }.map { it.minuteMark })
        assertEquals(listOf(0, 4), cues.filter { isTimelineCuePassed(it, activeMark) }.map { it.minuteMark })
    }

    @Test
    fun meditatingAtEndBoundary_endTripleChipIsNeverMarkedActive() {
        val cues = shamathaPreset.computeTimelineCues() // marks: 0, 4, 8, 12, 24 (END_TRIPLE)
        val activeMark = computeActiveCueMinuteMark(
            phase = TimerPhase.MEDITATING,
            cues = cues,
            elapsedMillis = 24 * 60_000L
        )
        assertEquals(12, activeMark)

        val endCue = cues.last()
        assertFalse(isTimelineCueActive(endCue, activeMark))
        assertFalse(isTimelineCuePassed(endCue, activeMark))
        assertTrue(isTimelineCueActive(cues[3], activeMark))
        assertEquals(listOf(0, 4, 8), cues.filter { isTimelineCuePassed(it, activeMark) }.map { it.minuteMark })
    }

    @Test
    fun sanctuaryScreen_highlightsOnlyCurrentIntervalChipAndMarksEarlierPassed() {
        val uiState = SanctuaryUiState(
            presets = listOf(shamathaPreset),
            selectedPreset = shamathaPreset,
            timerState = ActiveTimerState(
                phase = TimerPhase.MEDITATING,
                preset = shamathaPreset,
                elapsedMillis = 5 * 60_000L, // minute 5 -> active mark is 4; passed is 0
                totalMillis = 24 * 60_000L,
                currentIntervalTitle = "Belly"
            )
        )

        composeRule.setContent {
            ZazenBellTheme {
                SanctuaryScreen(
                    uiState = uiState,
                    onSelectPreset = {},
                    onStartSelectedPreset = {},
                    onStartQuickSit = { _, _, _ -> },
                    onPause = {},
                    onResume = {},
                    onStopEarly = {},
                    onDismissCompleted = {},
                    onPreviewBell = {},
                    onNavigateToCreatePreset = {}
                )
            }
        }

        composeRule.onNodeWithTag("timeline_cue_chip_0")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Passed"))
        composeRule.onNodeWithTag("timeline_cue_chip_4")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Active"))
        composeRule.onNodeWithTag("timeline_cue_chip_8")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Upcoming"))
    }
}
