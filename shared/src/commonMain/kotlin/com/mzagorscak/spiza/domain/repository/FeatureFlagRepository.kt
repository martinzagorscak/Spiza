package com.mzagorscak.spiza.domain.repository

import com.mzagorscak.spiza.domain.model.FeatureFlags

interface FeatureFlagRepository {
    /**
     * The flags as set remotely for this platform, without dependencies between features applied. Returns the values fetched on
     * an earlier start (the defaults if there was none) without a network call. Never fails: values that cannot be read are
     * [FeatureFlags.AllEnabled].
     */
    suspend fun getFeatureFlags(): FeatureFlags
}
