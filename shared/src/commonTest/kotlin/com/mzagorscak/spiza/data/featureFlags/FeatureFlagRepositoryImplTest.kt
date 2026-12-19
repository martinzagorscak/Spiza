package com.mzagorscak.spiza.data.featureFlags

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.single
import com.mzagorscak.spiza.Platform
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.data.appUpdate.AppUpdateRepositoryImpl
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigFetcher
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigKeys
import com.mzagorscak.spiza.data.settings.SettingsDataSourceImpl
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.fakes.FakeAppVersionProvider
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeRemoteConfigDataSource
import com.mzagorscak.spiza.fakes.FakeSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class FeatureFlagRepositoryImplTest {
    private val remoteConfigDataSource = FakeRemoteConfigDataSource()
    private val crashLogger = FakeCrashLogger()
    private val fetcher = RemoteConfigFetcher(dataSource = remoteConfigDataSource, crashLogger = crashLogger)

    private fun repository(platform: Platform = Platform.Android) =
        FeatureFlagRepositoryImpl(
            remoteConfigDataSource = remoteConfigDataSource,
            remoteConfigFetcher = fetcher,
            crashLogger = crashLogger,
            platform = platform,
        )

    @Test
    fun getFeatureFlags_returnsTheFetchedValues_forTheCurrentPlatformOnly() =
        runTest {
            remoteConfigDataSource.publish(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)
            remoteConfigDataSource.publish(key = RemoteConfigKeys.ANDROID_MEAL_PLAN_ENABLED, value = false)
            remoteConfigDataSource.publish(key = RemoteConfigKeys.IOS_RECIPES_ENABLED, value = false)
            remoteConfigDataSource.publish(key = RemoteConfigKeys.IOS_MEAL_PLAN_ENABLED, value = true)

            assertThat(repository(platform = Platform.Android).getFeatureFlags())
                .isEqualTo(FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = false))
            assertThat(repository(platform = Platform.Ios).getFeatureFlags())
                .isEqualTo(FeatureFlags(isRecipesEnabled = false, isMealPlanEnabled = true))
        }

    @Test
    fun getFeatureFlags_returnsEverythingDisabled_whenNothingWasEverFetched() =
        runTest {
            remoteConfigDataSource.fetchFailure = DataException(reason = DataException.Reason.Offline, message = "No connection")

            assertThat(repository().getFeatureFlags()).isEqualTo(FeatureFlags.AllDisabled)
        }

    @Test
    fun getFeatureFlags_reusesTheAppUpdateCheckFetch_insteadOfFetchingAgain() =
        runTest {
            remoteConfigDataSource.publish(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)
            val appUpdateRepository =
                AppUpdateRepositoryImpl(
                    remoteConfigDataSource = remoteConfigDataSource,
                    remoteConfigFetcher = fetcher,
                    settingsDataSource = SettingsDataSourceImpl(settings = FakeSettings()),
                    versionProvider = FakeAppVersionProvider(),
                    crashLogger = crashLogger,
                    platform = Platform.Android,
                )
            appUpdateRepository.getVersionConfig()

            val flags = repository().getFeatureFlags()

            assertThat(flags.isRecipesEnabled).isEqualTo(true)
            assertThat(remoteConfigDataSource.fetchCount).isEqualTo(1)
        }

    // region Error handling

    @Test
    fun getFeatureFlags_returnsTheLastActivatedValues_whenOffline() =
        runTest {
            remoteConfigDataSource.activate(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)
            remoteConfigDataSource.activate(key = RemoteConfigKeys.ANDROID_MEAL_PLAN_ENABLED, value = true)
            remoteConfigDataSource.fetchFailure = DataException(reason = DataException.Reason.Offline, message = "No connection")

            val flags = repository().getFeatureFlags()

            assertThat(flags).isEqualTo(FeatureFlags(isRecipesEnabled = true, isMealPlanEnabled = true))
            assertThat(crashLogger.exceptions).isEmpty()
        }

    @Test
    fun getFeatureFlags_failsClosed_andRecordsANonFatal_whenTheValuesCannotBeRead() =
        runTest {
            remoteConfigDataSource.activate(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)
            remoteConfigDataSource.readFailure = IllegalStateException("Remote Config not initialised")

            val flags = repository().getFeatureFlags()

            assertThat(flags).isEqualTo(FeatureFlags.AllDisabled)
            assertThat(crashLogger.exceptions).single().transform { it.cause?.message }.isEqualTo("Remote Config not initialised")
        }

    // endregion
}
