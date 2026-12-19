package com.mzagorscak.spiza.fakes

import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.domain.repository.FeatureFlagRepository
import kotlinx.coroutines.CompletableDeferred

/** The flags as set remotely; every feature off unless a test turns it on. */
class FakeFeatureFlagRepository : FeatureFlagRepository {
    var featureFlags = FeatureFlags.AllDisabled

    /** When set, [getFeatureFlags] throws it (the real repository fails closed; this simulates an unexpected bug). */
    var featureFlagsFailure: Throwable? = null

    /** When set, [getFeatureFlags] suspends until it is completed, like a slow read from disk. */
    var featureFlagsGate: CompletableDeferred<Unit>? = null

    override suspend fun getFeatureFlags(): FeatureFlags {
        featureFlagsGate?.await()
        featureFlagsFailure?.let { throw it }
        return featureFlags
    }
}
