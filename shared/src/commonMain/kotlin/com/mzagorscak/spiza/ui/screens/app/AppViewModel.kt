package com.mzagorscak.spiza.ui.screens.app

import androidx.lifecycle.ViewModel
import com.mzagorscak.spiza.domain.model.AppLanguage
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.domain.model.ThemeMode
import kotlinx.coroutines.flow.StateFlow

data class AppState(
    val themeMode: ThemeMode,
    val language: AppLanguage,
    val isSignedIn: Boolean,
    val isOnboardingCompleted: Boolean,
    /**
     * Null for the moment the flags are read from disk at app start. Until then every tab is shown (see `mainTabs`), like the
     * Remote Config defaults, and the routes of optional features wait (see `FeatureGate`).
     */
    val featureFlags: FeatureFlags? = null,
)

/** Exposes app-wide state applied at the root of the UI: preferences (theme, language), what decides the start screen and the feature flags. */
abstract class AppViewModel : ViewModel() {
    abstract fun state(): StateFlow<AppState>
}
