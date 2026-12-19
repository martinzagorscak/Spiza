package com.mzagorscak.spiza.ui.screens.app

import androidx.lifecycle.viewModelScope
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.catchAndRecord
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.domain.usecase.GetCurrentAppLanguageUseCase
import com.mzagorscak.spiza.domain.usecase.GetCurrentThemeModeUseCase
import com.mzagorscak.spiza.domain.usecase.GetCurrentUserProfileUseCase
import com.mzagorscak.spiza.domain.usecase.GetFeatureFlagsUseCase
import com.mzagorscak.spiza.domain.usecase.GetOnboardingCompletedUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveAppLanguageUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveOnboardingCompletedUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveThemeModeUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveUserProfileUseCase
import com.mzagorscak.spiza.ui.screens.common.launchSafely
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

internal class AppViewModelImpl(
    observeThemeMode: ObserveThemeModeUseCase,
    observeAppLanguage: ObserveAppLanguageUseCase,
    observeUserProfile: ObserveUserProfileUseCase,
    observeOnboardingCompleted: ObserveOnboardingCompletedUseCase,
    getCurrentThemeMode: GetCurrentThemeModeUseCase,
    getCurrentAppLanguage: GetCurrentAppLanguageUseCase,
    getCurrentUserProfile: GetCurrentUserProfileUseCase,
    getOnboardingCompleted: GetOnboardingCompletedUseCase,
    getFeatureFlags: GetFeatureFlagsUseCase,
    crashLogger: CrashLogger,
) : AppViewModel() {
    // Resolved once per app start and kept for the rest of it: a flag changed in the console applies on the next start,
    // never by removing a screen the user is on.
    private val featureFlags = MutableStateFlow<FeatureFlags?>(null)

    private val preferences =
        combine(
            observeThemeMode(),
            observeAppLanguage(),
            observeUserProfile(),
            observeOnboardingCompleted(),
        ) { theme, language, profile, isOnboardingCompleted ->
            AppState(
                themeMode = theme,
                language = language,
                isSignedIn = profile != null,
                isOnboardingCompleted = isOnboardingCompleted,
            )
        }.catchAndRecord(crashLogger = crashLogger, context = "App state stream failed")
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                AppState(
                    themeMode = getCurrentThemeMode(),
                    language = getCurrentAppLanguage(),
                    isSignedIn = getCurrentUserProfile() != null,
                    isOnboardingCompleted = getOnboardingCompleted(),
                ),
            )

    // Combined after the preferences stream's error handling, so a failed preferences stream still lets the flags through.
    private val state =
        combine(preferences, featureFlags) { appState, flags -> appState.copy(featureFlags = flags) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, preferences.value)

    init {
        launchSafely(
            crashLogger = crashLogger,
            context = "Resolving feature flags failed",
            // Fails closed like the Remote Config defaults, but still resolves, so the app does not wait for the flags forever.
            onError = { featureFlags.value = FeatureFlags.AllDisabled },
        ) {
            featureFlags.value = getFeatureFlags()
        }
    }

    override fun state(): StateFlow<AppState> = state
}
