package com.mzagorscak.spiza.domain.usecase

import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.domain.repository.FeatureFlagRepository

interface GetFeatureFlagsUseCase {
    suspend operator fun invoke(): FeatureFlags
}

class GetFeatureFlagsUseCaseImpl(
    private val repository: FeatureFlagRepository,
) : GetFeatureFlagsUseCase {
    override suspend operator fun invoke(): FeatureFlags {
        val flags = repository.getFeatureFlags()
        // The meal plan is built from recipes (picking, opening and adding them), so it is unusable without the recipes feature.
        return flags.copy(isMealPlanEnabled = flags.isMealPlanEnabled && flags.isRecipesEnabled)
    }
}
