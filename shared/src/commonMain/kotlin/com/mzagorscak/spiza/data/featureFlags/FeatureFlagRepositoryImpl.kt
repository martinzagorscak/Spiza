package com.mzagorscak.spiza.data.featureFlags

import com.mzagorscak.spiza.Platform
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.recordError
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigDataSource
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigFetcher
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigKeys
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.domain.repository.FeatureFlagRepository
import com.mzagorscak.spiza.getPlatform
import kotlinx.coroutines.CancellationException

internal class FeatureFlagRepositoryImpl(
    private val remoteConfigDataSource: RemoteConfigDataSource,
    private val remoteConfigFetcher: RemoteConfigFetcher,
    private val crashLogger: CrashLogger,
    platform: Platform = getPlatform(),
) : FeatureFlagRepository {
    private val recipesEnabledKey =
        when (platform) {
            Platform.Android -> RemoteConfigKeys.ANDROID_RECIPES_ENABLED
            Platform.Ios -> RemoteConfigKeys.IOS_RECIPES_ENABLED
        }
    private val mealPlanEnabledKey =
        when (platform) {
            Platform.Android -> RemoteConfigKeys.ANDROID_MEAL_PLAN_ENABLED
            Platform.Ios -> RemoteConfigKeys.IOS_MEAL_PLAN_ENABLED
        }

    // Joins the app start's fetch (the app update check makes the same one) instead of fetching again, and reads only after it
    // has completed, so a flag turned on in the console applies on this start, not the next. A failed fetch keeps the last
    // activated values, so an enabled feature stays available offline.
    override suspend fun getFeatureFlags(): FeatureFlags {
        remoteConfigFetcher.awaitFirstFetch()
        return try {
            FeatureFlags(
                isRecipesEnabled = remoteConfigDataSource.getBoolean(recipesEnabledKey),
                isMealPlanEnabled = remoteConfigDataSource.getBoolean(mealPlanEnabledKey),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Fails closed, like the defaults: a feature is only shown when it is known to be enabled.
            crashLogger.recordError(context = "Reading feature flags failed", error = error, expected = emptySet())
            FeatureFlags.AllDisabled
        }
    }
}
