package com.mzagorscak.spiza.domain.model

/** Which optional features are available, set remotely per platform and resolved once at app start (see `GetFeatureFlagsUseCase`). */
data class FeatureFlags(
    val isRecipesEnabled: Boolean,
    val isMealPlanEnabled: Boolean,
) {
    companion object {
        /** Every optional feature shown: the remote defaults, and what is used when the flags cannot be read. */
        val AllEnabled = FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = true)

        /** Every optional feature hidden. */
        val AllDisabled = FeatureFlags(isRecipesEnabled = false, isMealPlanEnabled = false)
    }
}
