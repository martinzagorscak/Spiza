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
     * Null while the flags are being resolved at app start (after the Remote Config fetch). Until then the optional tabs are
     * hidden (see `mainTabs`) and their routes are not shown, so a feature never appears and then disappears again.
     */
    val featureFlags: FeatureFlags? = null,
)

/** Exposes app-wide state applied at the root of the UI: preferences (theme, language), what decides the start screen and the feature flags. */
abstract class AppViewModel : ViewModel() {
    abstract fun state(): StateFlow<AppState>
}
