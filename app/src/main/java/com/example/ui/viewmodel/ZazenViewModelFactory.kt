package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.ZazenBellApp

class ZazenViewModelFactory(private val app: ZazenBellApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(TimerViewModel::class.java) -> {
                TimerViewModel(app.repository, app.bellSynthesizer) as T
            }
            modelClass.isAssignableFrom(PresetsViewModel::class.java) -> {
                PresetsViewModel(app.repository, app.bellSynthesizer) as T
            }
            modelClass.isAssignableFrom(HistoryViewModel::class.java) -> {
                HistoryViewModel(app.repository) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
