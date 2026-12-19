package com.mzagorscak.spiza.data.featureFlags

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.single
import com.mzagorscak.spiza.Platform
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigFetcher
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigKeys
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeRemoteConfigDataSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class FeatureFlagRepositoryImplTest {
    private val remoteConfigDataSource = FakeRemoteConfigDataSource()
    private val crashLogger = FakeCrashLogger()

    private fun repository(platform: Platform = Platform.Android) =
        FeatureFlagRepositoryImpl(
            remoteConfigDataSource = remoteConfigDataSource,
            crashLogger = crashLogger,
            platform = platform,
        )

    @Test
    fun getFeatureFlags_returnsTheActivatedValues_forTheCurrentPlatformOnly() =
        runTest {
            remoteConfigDataSource.activate(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)
            remoteConfigDataSource.activate(key = RemoteConfigKeys.ANDROID_MEAL_PLAN_ENABLED, value = false)
            remoteConfigDataSource.activate(key = RemoteConfigKeys.IOS_RECIPES_ENABLED, value = false)
            remoteConfigDataSource.activate(key = RemoteConfigKeys.IOS_MEAL_PLAN_ENABLED, value = true)

            assertThat(repository(platform = Platform.Android).getFeatureFlags())
                .isEqualTo(FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = false))
            assertThat(repository(platform = Platform.Ios).getFeatureFlags())
                .isEqualTo(FeatureFlags(isRecipesEnabled = false, isMealPlanEnabled = true))
        }

    @Test
    fun getFeatureFlags_returnsEverythingEnabled_whenNothingWasEverFetched() =
        runTest {
            assertThat(repository().getFeatureFlags()).isEqualTo(FeatureFlags.AllEnabled)
        }

    @Test
    fun getFeatureFlags_doesNotFetch_andAppliesThisStartsFetchOnTheNextStart() =
        runTest {
            remoteConfigDataSource.publish(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = false)
            val thisStart = repository().getFeatureFlags()

            // The app update check fetches on every start.
            RemoteConfigFetcher(dataSource = remoteConfigDataSource, crashLogger = crashLogger).fetchLatest()
            val nextStart = repository().getFeatureFlags()

            assertThat(thisStart.isRecipesEnabled).isEqualTo(true)
            assertThat(nextStart.isRecipesEnabled).isEqualTo(false)
            assertThat(remoteConfigDataSource.fetchCount).isEqualTo(1)
        }

    // region Error handling

    @Test
    fun getFeatureFlags_fallsBackToTheDefaults_andRecordsANonFatal_whenTheValuesCannotBeRead() =
        runTest {
            remoteConfigDataSource.activate(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = false)
            remoteConfigDataSource.readFailure = IllegalStateException("Remote Config not initialised")

            val flags = repository().getFeatureFlags()

            assertThat(flags).isEqualTo(FeatureFlags.AllEnabled)
            assertThat(crashLogger.exceptions).single().transform { it.cause?.message }.isEqualTo("Remote Config not initialised")
        }

    // endregion
}
