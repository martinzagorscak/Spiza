package com.mzagorscak.spiza.data

import com.mzagorscak.spiza.crash.withOperation

/**
 * Runs one Firebase request and tags a failure with the [operation] that failed (see [withOperation]), so a denial in
 * Crashlytics can be mapped to a rule. Cancellation is rethrown untouched by [withOperation].
 */
internal inline fun <T> dataCall(
    operation: String,
    block: () -> T,
): T =
    try {
        block()
    } catch (error: Exception) {
        throw error.withOperation(operation)
    }
