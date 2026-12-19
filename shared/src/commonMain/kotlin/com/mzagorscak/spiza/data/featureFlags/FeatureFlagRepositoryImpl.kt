package com.mzagorscak.spiza.data.featureFlags

import com.mzagorscak.spiza.Platform
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.recordError
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigDataSource
import com.mzagorscak.spiza.data.remoteConfig.RemoteConfigKeys
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.domain.repository.FeatureFlagRepository
import com.mzagorscak.spiza.getPlatform
import kotlinx.coroutines.CancellationException

internal class FeatureFlagRepositoryImpl(
    private val remoteConfigDataSource: RemoteConfigDataSource,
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

    // Reads the values activated on an earlier start without waiting for the network, so the tabs never change while the app
    // opens. The app update check fetches on every start; what it fetches applies on the next start.
    override suspend fun getFeatureFlags(): FeatureFlags =
        try {
            FeatureFlags(
                isRecipesEnabled = remoteConfigDataSource.getBoolean(recipesEnabledKey),
                isMealPlanEnabled = remoteConfigDataSource.getBoolean(mealPlanEnabledKey),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Falls back to the defaults, so the tabs shown while the flags were unknown stay.
            crashLogger.recordError(context = "Reading feature flags failed", error = error, expected = emptySet())
            FeatureFlags.AllEnabled
        }
}
