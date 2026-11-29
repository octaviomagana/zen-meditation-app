package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.BellTone

@Database(
    entities = [
        MeditationPresetEntity::class,
        MeditationIntervalEntity::class,
        MeditationSessionLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZazenDatabase : RoomDatabase() {
    abstract fun meditationDao(): MeditationDao

    companion object {
        @Volatile
        private var INSTANCE: ZazenDatabase? = null

        fun getInstance(context: Context): ZazenDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZazenDatabase::class.java,
                    "zazen_bell.db"
                ).build().also { INSTANCE = it }
            }

        suspend fun seedDefaultsIfEmpty(dao: MeditationDao) {
            if (dao.getPresetCount() > 0) return

            val now = System.currentTimeMillis()

            // 1. Shamatha 24m matching user's Body -> Belly -> Nose flow + Open Stillness
            dao.savePresetWithIntervals(
                preset = MeditationPresetEntity(
                    name = "Shamatha Focus",
                    totalMinutes = 24,
                    settleInSeconds = 10,
                    startBellToneId = BellTone.DEEP_SINGING_BOWL.id,
                    endBellToneId = BellTone.TEMPLE_BONSHO.id,
                    createdAt = now,
                    isDefaultSeed = true
                ),
                intervals = listOf(
                    MeditationIntervalEntity(
                        presetId = 0L,
                        orderIndex = 0,
                        title = "Meditate in the Body",
                        durationMinutes = 4,
                        bellToneId = BellTone.DEEP_SINGING_BOWL.id
                    ),
                    MeditationIntervalEntity(
                        presetId = 0L,
                        orderIndex = 1,
                        title = "Shamatha Belly Focus",
                        durationMinutes = 4,
                        bellToneId = BellTone.CRYSTAL_LOTUS.id
                    ),
                    MeditationIntervalEntity(
                        presetId = 0L,
                        orderIndex = 2,
                        title = "Shamatha Nose Focus",
                        durationMinutes = 4,
                        bellToneId = BellTone.TIBETAN_TINGSHA.id
                    ),
                    MeditationIntervalEntity(
                        presetId = 0L,
                        orderIndex = 3,
                        title = "Open Awareness",
                        durationMinutes = 12,
                        bellToneId = BellTone.DEEP_SINGING_BOWL.id
                    )
                )
            )

            // 2. Simple Sit — Start & End Bells Only (no intermediate intervals)
            dao.savePresetWithIntervals(
                preset = MeditationPresetEntity(
                    name = "Silent Zazen",
                    totalMinutes = 15,
                    settleInSeconds = 10,
                    startBellToneId = BellTone.DEEP_SINGING_BOWL.id,
                    endBellToneId = BellTone.DEEP_SINGING_BOWL.id,
                    createdAt = now + 1L,
                    isDefaultSeed = true
                ),
                intervals = emptyList()
            )

            // 3. Mindful Breath & Release
            dao.savePresetWithIntervals(
                preset = MeditationPresetEntity(
                    name = "Evening Unwind",
                    totalMinutes = 20,
                    settleInSeconds = 15,
                    startBellToneId = BellTone.TEMPLE_BONSHO.id,
                    endBellToneId = BellTone.TEMPLE_BONSHO.id,
                    createdAt = now + 2L,
                    isDefaultSeed = true
                ),
                intervals = listOf(
                    MeditationIntervalEntity(
                        presetId = 0L,
                        orderIndex = 0,
                        title = "Arrival & Breath",
                        durationMinutes = 5,
                        bellToneId = BellTone.TEMPLE_BONSHO.id
                    ),
                    MeditationIntervalEntity(
                        presetId = 0L,
                        orderIndex = 1,
                        title = "Deep Stillness",
                        durationMinutes = 10,
                        bellToneId = BellTone.CRYSTAL_LOTUS.id
                    ),
                    MeditationIntervalEntity(
                        presetId = 0L,
                        orderIndex = 2,
                        title = "Loving-Kindness",
                        durationMinutes = 5,
                        bellToneId = BellTone.TIBETAN_TINGSHA.id
                    )
                )
            )
        }
    }
}
