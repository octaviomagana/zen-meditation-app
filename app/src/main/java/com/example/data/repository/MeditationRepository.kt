package com.example.data.repository

import com.example.data.local.MeditationDao
import com.example.data.local.MeditationIntervalEntity
import com.example.data.local.MeditationPresetEntity
import com.example.data.local.MeditationSessionLogEntity
import com.example.data.local.ZazenDatabase
import com.example.data.local.toDomain
import com.example.data.preferences.PracticePreferences
import com.example.data.preferences.PracticePreferencesRepository
import com.example.model.MeditationPreset
import com.example.model.MeditationSessionLog
import com.example.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MeditationRepository(
    private val dao: MeditationDao,
    private val preferencesRepository: PracticePreferencesRepository
) {
    val allPresets: Flow<List<MeditationPreset>> = dao.observeAllPresetsWithIntervals()
        .map { list -> list.map { it.toDomain() } }

    val allSessionLogs: Flow<List<MeditationSessionLog>> = dao.observeAllSessionLogs()
        .map { list -> list.map { it.toDomain() } }

    val preferences: Flow<PracticePreferences> = preferencesRepository.preferencesFlow

    suspend fun ensureSeeded() {
        ZazenDatabase.seedDefaultsIfEmpty(dao)
    }

    suspend fun getPresetById(id: Long): MeditationPreset? =
        dao.getPresetWithIntervalsById(id)?.toDomain()

    suspend fun savePreset(preset: MeditationPreset): Long {
        val presetEntity = MeditationPresetEntity(
            id = preset.id,
            name = preset.name.trim(),
            totalMinutes = preset.totalMinutes.coerceAtLeast(1),
            settleInSeconds = preset.settleInSeconds.coerceAtLeast(0),
            startBellToneId = preset.startBellTone.id,
            endBellToneId = preset.endBellTone.id,
            createdAt = preset.createdAt,
            isDefaultSeed = false
        )
        val intervalEntities = preset.intervals.mapIndexed { index, interval ->
            MeditationIntervalEntity(
                id = 0L,
                presetId = preset.id,
                orderIndex = index,
                title = interval.title.trim(),
                durationMinutes = interval.durationMinutes.coerceAtLeast(1),
                bellToneId = interval.bellTone.id
            )
        }
        return dao.savePresetWithIntervals(presetEntity, intervalEntities)
    }

    suspend fun duplicatePreset(preset: MeditationPreset): Long {
        val copy = preset.copy(
            id = 0L,
            name = "${preset.name} Copy",
            createdAt = System.currentTimeMillis(),
            isDefaultSeed = false
        )
        return savePreset(copy)
    }

    suspend fun deletePreset(presetId: Long) {
        dao.deletePresetById(presetId)
    }

    suspend fun logSession(
        presetName: String,
        plannedMinutes: Int,
        completedMinutes: Int,
        wasCompletedFully: Boolean
    ) {
        dao.insertSessionLog(
            MeditationSessionLogEntity(
                presetName = presetName,
                plannedMinutes = plannedMinutes,
                completedMinutes = completedMinutes.coerceAtLeast(0),
                completedAtTimestamp = System.currentTimeMillis(),
                wasCompletedFully = wasCompletedFully
            )
        )
    }

    suspend fun clearSessionLogs() {
        dao.clearAllSessionLogs()
    }

    suspend fun setThemePreference(theme: ThemePreference) =
        preferencesRepository.setThemePreference(theme)

    suspend fun setDefaultSettleInSeconds(seconds: Int) =
        preferencesRepository.setDefaultSettleInSeconds(seconds)

    suspend fun setKeepScreenAwake(keepAwake: Boolean) =
        preferencesRepository.setKeepScreenAwake(keepAwake)

    suspend fun setSelectedPresetId(presetId: Long) =
        preferencesRepository.setSelectedPresetId(presetId)
}
