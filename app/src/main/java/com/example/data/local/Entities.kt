package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.model.BellTone
import com.example.model.MeditationInterval
import com.example.model.MeditationPreset
import com.example.model.MeditationSessionLog

@Entity(tableName = "presets")
data class MeditationPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val totalMinutes: Int,
    val settleInSeconds: Int,
    val startBellToneId: String,
    val endBellToneId: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isDefaultSeed: Boolean = false
)

@Entity(
    tableName = "intervals",
    foreignKeys = [
        ForeignKey(
            entity = MeditationPresetEntity::class,
            parentColumns = ["id"],
            childColumns = ["presetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["presetId"])]
)
data class MeditationIntervalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val presetId: Long,
    val orderIndex: Int,
    val title: String,
    val durationMinutes: Int,
    val bellToneId: String
)

data class PresetWithIntervalsRelation(
    @Embedded val preset: MeditationPresetEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "presetId"
    )
    val intervals: List<MeditationIntervalEntity>
)

@Entity(tableName = "session_logs")
data class MeditationSessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val presetName: String,
    val plannedMinutes: Int,
    val completedMinutes: Int,
    val completedAtTimestamp: Long,
    val wasCompletedFully: Boolean
)

fun PresetWithIntervalsRelation.toDomain(): MeditationPreset =
    MeditationPreset(
        id = preset.id,
        name = preset.name,
        totalMinutes = preset.totalMinutes,
        settleInSeconds = preset.settleInSeconds,
        startBellTone = BellTone.fromId(preset.startBellToneId),
        endBellTone = BellTone.fromId(preset.endBellToneId),
        intervals = intervals
            .sortedBy { it.orderIndex }
            .map {
                MeditationInterval(
                    id = it.id,
                    orderIndex = it.orderIndex,
                    title = it.title,
                    durationMinutes = it.durationMinutes,
                    bellTone = BellTone.fromId(it.bellToneId)
                )
            },
        createdAt = preset.createdAt,
        isDefaultSeed = preset.isDefaultSeed
    )

fun MeditationSessionLogEntity.toDomain(): MeditationSessionLog =
    MeditationSessionLog(
        id = id,
        presetName = presetName,
        plannedMinutes = plannedMinutes,
        completedMinutes = completedMinutes,
        completedAtTimestamp = completedAtTimestamp,
        wasCompletedFully = wasCompletedFully
    )
