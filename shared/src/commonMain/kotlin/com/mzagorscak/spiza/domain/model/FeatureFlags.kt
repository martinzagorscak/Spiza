package com.mzagorscak.spiza.domain.model

/** Which optional features are available, set remotely per platform and resolved once at app start (see `GetFeatureFlagsUseCase`). */
data class FeatureFlags(
    val isRecipesEnabled: Boolean,
    val isMealPlanEnabled: Boolean,
) {
    companion object {
        /** Every optional feature hidden: the remote defaults, and what is used when the flags cannot be read. */
        val AllDisabled = FeatureFlags(isRecipesEnabled = false, isMealPlanEnabled = false)
    }
}
