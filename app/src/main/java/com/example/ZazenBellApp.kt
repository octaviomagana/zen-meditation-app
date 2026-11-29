package com.example

import android.app.Application
import com.example.audio.TibetanBellSynthesizer
import com.example.data.local.ZazenDatabase
import com.example.data.preferences.PracticePreferencesRepository
import com.example.data.repository.MeditationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ZazenBellApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: ZazenDatabase by lazy { ZazenDatabase.getInstance(this) }
    val preferencesRepository: PracticePreferencesRepository by lazy {
        PracticePreferencesRepository(this)
    }
    val repository: MeditationRepository by lazy {
        MeditationRepository(database.meditationDao(), preferencesRepository)
    }
    val bellSynthesizer: TibetanBellSynthesizer by lazy {
        TibetanBellSynthesizer(this)
    }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
