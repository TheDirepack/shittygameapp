package com.thedirepack.shittygameapp.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Coordinates active mode selection and persists navigation across process recreation. */
class AppHubViewModel(application: Application) : AndroidViewModel(application) {
    private val navStore = AppNavigationStore(application)
    private val _activeMode = MutableStateFlow(navStore.loadActiveMode())
    val activeMode: StateFlow<PlayableMode?> = _activeMode.asStateFlow()

    fun openMode(mode: PlayableMode) {
        _activeMode.value = mode
        navStore.saveActiveMode(mode)
    }

    fun returnToMenu() {
        _activeMode.value = null
        navStore.saveActiveMode(null)
    }
}
