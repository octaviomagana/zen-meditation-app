package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MeditationDao {

    @Transaction
    @Query("SELECT * FROM presets ORDER BY createdAt ASC")
    fun observeAllPresetsWithIntervals(): Flow<List<PresetWithIntervalsRelation>>

    @Transaction
    @Query("SELECT * FROM presets WHERE id = :presetId LIMIT 1")
    suspend fun getPresetWithIntervalsById(presetId: Long): PresetWithIntervalsRelation?

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun getPresetCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: MeditationPresetEntity): Long

    @Update
    suspend fun updatePreset(preset: MeditationPresetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntervals(intervals: List<MeditationIntervalEntity>)

    @Query("DELETE FROM intervals WHERE presetId = :presetId")
    suspend fun deleteIntervalsForPreset(presetId: Long)

    @Query("DELETE FROM presets WHERE id = :presetId")
    suspend fun deletePresetById(presetId: Long)

    @Transaction
    suspend fun savePresetWithIntervals(
        preset: MeditationPresetEntity,
        intervals: List<MeditationIntervalEntity>
    ): Long {
        val targetId = if (preset.id == 0L) {
            insertPreset(preset)
        } else {
            updatePreset(preset)
            deleteIntervalsForPreset(preset.id)
            preset.id
        }

        if (intervals.isNotEmpty()) {
            insertIntervals(
                intervals.mapIndexed { idx, interval ->
                    interval.copy(
                        id = 0L,
                        presetId = targetId,
                        orderIndex = idx
                    )
                }
            )
        }
        return targetId
    }

    @Query("SELECT * FROM session_logs ORDER BY completedAtTimestamp DESC")
    fun observeAllSessionLogs(): Flow<List<MeditationSessionLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionLog(log: MeditationSessionLogEntity)

    @Query("DELETE FROM session_logs")
    suspend fun clearAllSessionLogs()
}
