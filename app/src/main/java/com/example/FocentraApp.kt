package com.example

import android.app.Application
import com.example.data.local.FocentraDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.FocentraRepository
import com.example.domain.FocusSessionManager
import com.example.services.AmbientSoundEngine
import com.example.services.FocentraSoundManager
import com.example.services.NotificationHelper

class AppContainer(application: Application) {
    val database: FocentraDatabase by lazy { FocentraDatabase.getInstance(application) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(application) }
    val repository: FocentraRepository by lazy {
        FocentraRepository(application, database, preferencesRepository)
    }
    val sessionManager: FocusSessionManager by lazy { FocusSessionManager(repository) }
    val ambientSoundEngine: AmbientSoundEngine by lazy { AmbientSoundEngine() }
    val soundManager: FocentraSoundManager by lazy { FocentraSoundManager(application) }
}

class FocentraApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannels(this)
        container = AppContainer(this)
    }
}
