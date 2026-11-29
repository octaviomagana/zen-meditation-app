package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TibetanBellSynthesizer
import com.example.data.preferences.PracticePreferences
import com.example.data.repository.MeditationRepository
import com.example.model.ActiveTimerState
import com.example.model.BellTone
import com.example.model.MeditationPreset
import com.example.service.MeditationTimerService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SanctuaryUiState(
    val presets: List<MeditationPreset> = emptyList(),
    val selectedPreset: MeditationPreset? = null,
    val preferences: PracticePreferences = PracticePreferences(),
    val timerState: ActiveTimerState = ActiveTimerState()
)

class TimerViewModel(
    private val repository: MeditationRepository,
    private val bellSynthesizer: TibetanBellSynthesizer
) : ViewModel() {

    val uiState: StateFlow<SanctuaryUiState> = combine(
        repository.allPresets,
        repository.preferences,
        MeditationTimerService.timerState
    ) { presets, prefs, timer ->
        val selected = presets.firstOrNull { it.id == prefs.selectedPresetId }
            ?: presets.firstOrNull()
        SanctuaryUiState(
            presets = presets,
            selectedPreset = selected,
            preferences = prefs,
            timerState = timer
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SanctuaryUiState()
    )

    fun selectPreset(presetId: Long) {
        viewModelScope.launch {
            repository.setSelectedPresetId(presetId)
        }
    }

    fun startSelectedPreset(context: Context) {
        val preset = uiState.value.selectedPreset ?: return
        MeditationTimerService.startPreset(context, preset.id)
    }

    fun startQuickSimpleSit(
        context: Context,
        minutes: Int,
        startBell: BellTone,
        endBell: BellTone
    ) {
        val settle = uiState.value.preferences.defaultSettleInSeconds
        MeditationTimerService.startQuick(
            context = context,
            minutes = minutes.coerceAtLeast(1),
            settleSeconds = settle,
            startBell = startBell,
            endBell = endBell
        )
    }

    fun pause(context: Context) {
        MeditationTimerService.sendAction(context, MeditationTimerService.ACTION_PAUSE)
    }

    fun resume(context: Context) {
        MeditationTimerService.sendAction(context, MeditationTimerService.ACTION_RESUME)
    }

    fun stopEarly(context: Context) {
        MeditationTimerService.sendAction(context, MeditationTimerService.ACTION_STOP)
    }

    fun dismissCompleted(context: Context) {
        MeditationTimerService.sendAction(context, MeditationTimerService.ACTION_DISMISS_COMPLETED)
    }

    fun previewBell(tone: BellTone) {
        bellSynthesizer.preview(tone)
    }
}
