package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TibetanBellSynthesizer
import com.example.data.repository.MeditationRepository
import com.example.model.BellTone
import com.example.model.MeditationInterval
import com.example.model.MeditationPreset
import com.example.model.TimelineCue
import com.example.model.computeTimelineCues
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditableInterval(
    val localKey: Long,
    val title: String,
    val durationInput: String,
    val bellTone: BellTone
)

data class PresetEditorState(
    val editingPresetId: Long = 0L,
    val name: String = "",
    val totalMinutesInput: String = "20",
    val settleInSeconds: Int = 10,
    val startBellTone: BellTone = BellTone.DEEP_SINGING_BOWL,
    val endBellTone: BellTone = BellTone.TEMPLE_BONSHO,
    val useCustomIntervals: Boolean = true,
    val intervals: List<EditableInterval> = emptyList(),
    val validationError: String? = null,
    val isSaving: Boolean = false
) {
    val parsedTotalMinutes: Int
        get() = totalMinutesInput.toIntOrNull()?.coerceAtLeast(1) ?: 1

    val assignedIntervalMinutes: Int
        get() = if (!useCustomIntervals) 0 else intervals.sumOf {
            (it.durationInput.toIntOrNull() ?: 0).coerceAtLeast(0)
        }

    val remainingMinutes: Int
        get() = (parsedTotalMinutes - assignedIntervalMinutes).coerceAtLeast(0)

    val exceedsTotal: Boolean
        get() = useCustomIntervals && assignedIntervalMinutes > parsedTotalMinutes

    fun toPreviewCues(): List<TimelineCue> {
        val domainIntervals = if (!useCustomIntervals) {
            emptyList()
        } else {
            intervals.mapIndexed { idx, item ->
                MeditationInterval(
                    orderIndex = idx,
                    title = item.title.ifBlank { "Interval ${idx + 1}" },
                    durationMinutes = (item.durationInput.toIntOrNull() ?: 1).coerceAtLeast(1),
                    bellTone = item.bellTone
                )
            }
        }
        return MeditationPreset(
            id = editingPresetId,
            name = name.ifBlank { "Untitled Meditation" },
            totalMinutes = parsedTotalMinutes,
            settleInSeconds = settleInSeconds,
            startBellTone = startBellTone,
            endBellTone = endBellTone,
            intervals = domainIntervals
        ).computeTimelineCues()
    }
}

class PresetsViewModel(
    private val repository: MeditationRepository,
    private val bellSynthesizer: TibetanBellSynthesizer
) : ViewModel() {

    val presets: StateFlow<List<MeditationPreset>> = repository.allPresets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private var nextKey = 1L
    private fun allocateKey(): Long = nextKey++

    private val _editorState = MutableStateFlow(PresetEditorState())
    val editorState: StateFlow<PresetEditorState> = _editorState.asStateFlow()

    fun startNewPreset() {
        viewModelScope.launch {
            val defaultSettle = repository.preferences.first().defaultSettleInSeconds
            _editorState.value = PresetEditorState(
                editingPresetId = 0L,
                name = "",
                totalMinutesInput = "20",
                settleInSeconds = defaultSettle,
                startBellTone = BellTone.DEEP_SINGING_BOWL,
                endBellTone = BellTone.TEMPLE_BONSHO,
                useCustomIntervals = false,
                intervals = listOf(
                    EditableInterval(
                        localKey = allocateKey(),
                        title = "Body Awareness",
                        durationInput = "5",
                        bellTone = BellTone.DEEP_SINGING_BOWL
                    ),
                    EditableInterval(
                        localKey = allocateKey(),
                        title = "Breath Focus",
                        durationInput = "10",
                        bellTone = BellTone.CRYSTAL_LOTUS
                    )
                ),
                validationError = null
            )
        }
    }

    fun loadPresetForEdit(presetId: Long) {
        viewModelScope.launch {
            val preset = repository.getPresetById(presetId)
            if (preset == null) {
                startNewPreset()
                return@launch
            }
            _editorState.value = PresetEditorState(
                editingPresetId = preset.id,
                name = preset.name,
                totalMinutesInput = preset.totalMinutes.toString(),
                settleInSeconds = preset.settleInSeconds,
                startBellTone = preset.startBellTone,
                endBellTone = preset.endBellTone,
                useCustomIntervals = preset.intervals.isNotEmpty(),
                intervals = preset.intervals.map {
                    EditableInterval(
                        localKey = allocateKey(),
                        title = it.title,
                        durationInput = it.durationMinutes.toString(),
                        bellTone = it.bellTone
                    )
                },
                validationError = null
            )
        }
    }

    fun updateName(value: String) {
        _editorState.update { it.copy(name = value, validationError = null) }
    }

    fun updateTotalMinutesInput(value: String) {
        val digitsOnly = value.filter { it.isDigit() }.take(3)
        _editorState.update { it.copy(totalMinutesInput = digitsOnly, validationError = null) }
    }

    fun setTotalMinutesPreset(minutes: Int) {
        _editorState.update {
            it.copy(totalMinutesInput = minutes.coerceIn(1, 360).toString(), validationError = null)
        }
    }

    fun updateSettleInSeconds(seconds: Int) {
        _editorState.update { it.copy(settleInSeconds = seconds) }
    }

    fun updateStartBell(tone: BellTone) {
        _editorState.update { it.copy(startBellTone = tone) }
    }

    fun updateEndBell(tone: BellTone) {
        _editorState.update { it.copy(endBellTone = tone) }
    }

    fun setUseCustomIntervals(enabled: Boolean) {
        _editorState.update { state ->
            val ensuredList = if (enabled && state.intervals.isEmpty()) {
                listOf(
                    EditableInterval(
                        localKey = allocateKey(),
                        title = "Body Awareness",
                        durationInput = "4",
                        bellTone = BellTone.DEEP_SINGING_BOWL
                    )
                )
            } else {
                state.intervals
            }
            state.copy(
                useCustomIntervals = enabled,
                intervals = ensuredList,
                validationError = null
            )
        }
    }

    fun addInterval() {
        _editorState.update { state ->
            val suggestedDuration = state.remainingMinutes.coerceIn(1, 10).coerceAtLeast(1)
            val updated = state.intervals + EditableInterval(
                localKey = allocateKey(),
                title = "Interval ${state.intervals.size + 1}",
                durationInput = suggestedDuration.toString(),
                bellTone = BellTone.CRYSTAL_LOTUS
            )
            state.copy(
                useCustomIntervals = true,
                intervals = updated,
                validationError = null
            )
        }
    }

    fun updateIntervalTitle(localKey: Long, title: String) {
        _editorState.update { state ->
            state.copy(
                intervals = state.intervals.map {
                    if (it.localKey == localKey) it.copy(title = title) else it
                },
                validationError = null
            )
        }
    }

    fun updateIntervalDuration(localKey: Long, duration: String) {
        val digitsOnly = duration.filter { it.isDigit() }.take(3)
        _editorState.update { state ->
            state.copy(
                intervals = state.intervals.map {
                    if (it.localKey == localKey) it.copy(durationInput = digitsOnly) else it
                },
                validationError = null
            )
        }
    }

    fun updateIntervalBell(localKey: Long, tone: BellTone) {
        _editorState.update { state ->
            state.copy(
                intervals = state.intervals.map {
                    if (it.localKey == localKey) it.copy(bellTone = tone) else it
                }
            )
        }
    }

    fun moveInterval(index: Int, delta: Int) {
        _editorState.update { state ->
            val target = index + delta
            if (index !in state.intervals.indices || target !in state.intervals.indices) {
                return@update state
            }
            val mutable = state.intervals.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            state.copy(intervals = mutable, validationError = null)
        }
    }

    fun removeInterval(localKey: Long) {
        _editorState.update { state ->
            val remaining = state.intervals.filterNot { it.localKey == localKey }
            state.copy(
                intervals = remaining,
                useCustomIntervals = remaining.isNotEmpty() && state.useCustomIntervals,
                validationError = null
            )
        }
    }

    fun matchTotalToIntervals() {
        _editorState.update { state ->
            val sum = state.assignedIntervalMinutes.coerceAtLeast(1)
            state.copy(totalMinutesInput = sum.toString(), validationError = null)
        }
    }

    fun fillRemainingWithStillness() {
        _editorState.update { state ->
            val rem = state.remainingMinutes
            if (rem <= 0) return@update state
            state.copy(
                intervals = state.intervals + EditableInterval(
                    localKey = allocateKey(),
                    title = "Open Stillness",
                    durationInput = rem.toString(),
                    bellTone = state.startBellTone
                ),
                validationError = null
            )
        }
    }

    fun previewBell(tone: BellTone) {
        bellSynthesizer.preview(tone)
    }

    fun savePreset(onSaved: (Long) -> Unit) {
        val state = _editorState.value
        val trimmedName = state.name.trim()
        val totalMins = state.totalMinutesInput.toIntOrNull()

        if (trimmedName.isEmpty()) {
            _editorState.update { it.copy(validationError = "Please enter a name for this meditation") }
            return
        }
        if (totalMins == null || totalMins < 1) {
            _editorState.update { it.copy(validationError = "Total duration must be at least 1 minute") }
            return
        }

        val domainIntervals = if (!state.useCustomIntervals) {
            emptyList()
        } else {
            val mapped = state.intervals.mapIndexed { idx, item ->
                val dur = item.durationInput.toIntOrNull()
                if (dur == null || dur < 1) {
                    _editorState.update {
                        it.copy(validationError = "Each interval needs at least 1 minute")
                    }
                    return
                }
                MeditationInterval(
                    orderIndex = idx,
                    title = item.title.trim().ifBlank { "Interval ${idx + 1}" },
                    durationMinutes = dur,
                    bellTone = item.bellTone
                )
            }
            if (mapped.sumOf { it.durationMinutes } > totalMins) {
                _editorState.update {
                    it.copy(validationError = "Interval durations exceed total meditation duration")
                }
                return
            }
            mapped
        }

        _editorState.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            val savedId = repository.savePreset(
                MeditationPreset(
                    id = state.editingPresetId,
                    name = trimmedName,
                    totalMinutes = totalMins,
                    settleInSeconds = state.settleInSeconds,
                    startBellTone = state.startBellTone,
                    endBellTone = state.endBellTone,
                    intervals = domainIntervals
                )
            )
            repository.setSelectedPresetId(savedId)
            _editorState.update { it.copy(isSaving = false) }
            onSaved(savedId)
        }
    }

    fun duplicatePreset(preset: MeditationPreset) {
        viewModelScope.launch {
            repository.duplicatePreset(preset)
        }
    }

    fun deletePreset(presetId: Long) {
        viewModelScope.launch {
            repository.deletePreset(presetId)
        }
    }
}
