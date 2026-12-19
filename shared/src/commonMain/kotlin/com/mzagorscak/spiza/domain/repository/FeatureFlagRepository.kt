package com.mzagorscak.spiza.domain.repository

import com.mzagorscak.spiza.domain.model.FeatureFlags

interface FeatureFlagRepository {
    /**
     * The flags as set remotely for this platform, without dependencies between features applied. Waits until the app start's
     * refresh of the remote values has completed (or failed / timed out), so the values are the freshest available. Never fails:
     * values that cannot be read are [FeatureFlags.AllDisabled].
     */
    suspend fun getFeatureFlags(): FeatureFlags
}
