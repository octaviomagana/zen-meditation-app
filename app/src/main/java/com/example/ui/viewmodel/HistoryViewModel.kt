package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.preferences.PracticePreferences
import com.example.data.repository.MeditationRepository
import com.example.model.MeditationSessionLog
import com.example.model.ThemePreference
import java.util.Calendar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PracticeStats(
    val totalSessions: Int = 0,
    val totalMindfulMinutes: Int = 0,
    val currentStreakDays: Int = 0
)

data class HistoryUiState(
    val logs: List<MeditationSessionLog> = emptyList(),
    val stats: PracticeStats = PracticeStats(),
    val preferences: PracticePreferences = PracticePreferences()
)

class HistoryViewModel(
    private val repository: MeditationRepository
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.allSessionLogs,
        repository.preferences
    ) { logs, prefs ->
        HistoryUiState(
            logs = logs,
            stats = computeStats(logs),
            preferences = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HistoryUiState()
    )

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            repository.setThemePreference(theme)
        }
    }

    fun setDefaultSettleInSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.setDefaultSettleInSeconds(seconds)
        }
    }

    fun setKeepScreenAwake(keepAwake: Boolean) {
        viewModelScope.launch {
            repository.setKeepScreenAwake(keepAwake)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearSessionLogs()
        }
    }

    private fun computeStats(logs: List<MeditationSessionLog>): PracticeStats {
        if (logs.isEmpty()) return PracticeStats()
        val totalMinutes = logs.sumOf { it.completedMinutes }
        val uniqueDayKeys = logs
            .map { dayKeyForTimestamp(it.completedAtTimestamp) }
            .distinct()
            .sortedDescending()

        val todayKey = dayKeyForTimestamp(System.currentTimeMillis())
        val yesterdayKey = dayKeyOffset(todayKey, -1)

        var streak = 0
        if (uniqueDayKeys.isNotEmpty() &&
            (uniqueDayKeys.first() == todayKey || uniqueDayKeys.first() == yesterdayKey)
        ) {
            var expectedKey = uniqueDayKeys.first()
            for (key in uniqueDayKeys) {
                if (key == expectedKey) {
                    streak++
                    expectedKey = dayKeyOffset(expectedKey, -1)
                } else {
                    break
                }
            }
        }

        return PracticeStats(
            totalSessions = logs.size,
            totalMindfulMinutes = totalMinutes,
            currentStreakDays = streak
        )
    }

    private fun dayKeyForTimestamp(timestampMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun dayKeyOffset(dayKey: Int, offsetDays: Int): Int {
        val year = dayKey / 1000
        val dayOfYear = dayKey % 1000
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.DAY_OF_YEAR, dayOfYear)
            add(Calendar.DAY_OF_YEAR, offsetDays)
        }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }
}
