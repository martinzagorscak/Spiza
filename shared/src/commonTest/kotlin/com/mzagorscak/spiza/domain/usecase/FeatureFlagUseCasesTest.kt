package com.mzagorscak.spiza.domain.usecase

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.fakes.FakeFeatureFlagRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class FeatureFlagUseCasesTest {
    private val repository = FakeFeatureFlagRepository()
    private val getFeatureFlags = GetFeatureFlagsUseCaseImpl(repository = repository)

    @Test
    fun getFeatureFlags_enablesBothFeatures_whenBothAreEnabled() =
        runTest {
            repository.featureFlags = FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = true)

            assertThat(getFeatureFlags()).isEqualTo(FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = true))
        }

    @Test
    fun getFeatureFlags_keepsRecipesWithoutTheMealPlan_whenOnlyRecipesAreEnabled() =
        runTest {
            repository.featureFlags = FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = false)

            assertThat(getFeatureFlags()).isEqualTo(FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = false))
        }

    @Test
    fun getFeatureFlags_disablesTheMealPlan_whenRecipesAreDisabled() =
        runTest {
            repository.featureFlags = FeatureFlags(isRecipesEnabled = false, isMealPlanEnabled = true)

            assertThat(getFeatureFlags()).isEqualTo(FeatureFlags.AllDisabled)
        }
}
