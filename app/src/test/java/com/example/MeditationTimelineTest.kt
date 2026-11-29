package com.example

import com.example.model.BellTone
import com.example.model.MeditationInterval
import com.example.model.MeditationPreset
import com.example.model.TimelineCueType
import com.example.model.computeTimelineCues
import org.junit.Assert.assertEquals
import org.junit.Test

class MeditationTimelineTest {

    @Test
    fun defaultStartAndEndBellsOnly_emitsTwoCues() {
        val preset = MeditationPreset(
            name = "Silent Zazen",
            totalMinutes = 15,
            startBellTone = BellTone.DEEP_SINGING_BOWL,
            endBellTone = BellTone.TEMPLE_BONSHO,
            intervals = emptyList()
        )
        val cues = preset.computeTimelineCues()
        assertEquals(2, cues.size)
        assertEquals(0, cues[0].minuteMark)
        assertEquals(TimelineCueType.START, cues[0].type)
        assertEquals(15, cues[1].minuteMark)
        assertEquals(TimelineCueType.END_TRIPLE, cues[1].type)
        assertEquals(BellTone.TEMPLE_BONSHO, cues[1].bellTone)
    }

    @Test
    fun shamathaPartialSegments_autoCalculatesTimestampsAndOpenStillness() {
        val preset = MeditationPreset(
            name = "Shamatha 24",
            totalMinutes = 24,
            startBellTone = BellTone.DEEP_SINGING_BOWL,
            endBellTone = BellTone.TEMPLE_BONSHO,
            intervals = listOf(
                MeditationInterval(
                    orderIndex = 0,
                    title = "Body Awareness",
                    durationMinutes = 4,
                    bellTone = BellTone.DEEP_SINGING_BOWL
                ),
                MeditationInterval(
                    orderIndex = 1,
                    title = "Shamatha Belly Focus",
                    durationMinutes = 4,
                    bellTone = BellTone.CRYSTAL_LOTUS
                ),
                MeditationInterval(
                    orderIndex = 2,
                    title = "Shamatha Nose Focus",
                    durationMinutes = 4,
                    bellTone = BellTone.TIBETAN_TINGSHA
                )
            )
        )

        val cues = preset.computeTimelineCues()
        assertEquals(5, cues.size)
        assertEquals(listOf(0, 4, 8, 12, 24), cues.map { it.minuteMark })
        assertEquals(TimelineCueType.START, cues[0].type)
        assertEquals(TimelineCueType.INTERVAL, cues[1].type)
        assertEquals(BellTone.CRYSTAL_LOTUS, cues[1].bellTone)
        assertEquals(TimelineCueType.INTERVAL, cues[2].type)
        assertEquals(BellTone.TIBETAN_TINGSHA, cues[2].bellTone)
        assertEquals(TimelineCueType.OPEN_STILLNESS, cues[3].type)
        assertEquals(12, cues[3].durationMinutes)
        assertEquals(TimelineCueType.END_TRIPLE, cues[4].type)
    }

    @Test
    fun exactSumIntervals_omitsOpenStillness() {
        val preset = MeditationPreset(
            name = "Evening Unwind",
            totalMinutes = 20,
            intervals = listOf(
                MeditationInterval(orderIndex = 0, title = "Arrival", durationMinutes = 5, bellTone = BellTone.TEMPLE_BONSHO),
                MeditationInterval(orderIndex = 1, title = "Deep", durationMinutes = 10, bellTone = BellTone.CRYSTAL_LOTUS),
                MeditationInterval(orderIndex = 2, title = "Metta", durationMinutes = 5, bellTone = BellTone.TIBETAN_TINGSHA)
            )
        )
        val cues = preset.computeTimelineCues()
        assertEquals(4, cues.size)
        assertEquals(listOf(0, 5, 15, 20), cues.map { it.minuteMark })
        assertEquals(TimelineCueType.END_TRIPLE, cues.last().type)
    }
}
