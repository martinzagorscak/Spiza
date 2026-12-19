package com.mzagorscak.spiza.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Lives as long as the app process, for work that must finish after the screen that started it is gone (e.g. a write the user
 * left behind). Not for UI work: screens use `viewModelScope`. A typed wrapper, so a plain [CoroutineScope] is never injected
 * by accident. Its [SupervisorJob] keeps one failed operation from cancelling the others. Default, not Main: the data layer
 * must not depend on the UI thread, and the work run here (Firestore, Swift bridges, Crashlytics) is thread-safe and
 * non-blocking; a data source that blocks switches to `Dispatchers.IO` itself.
 */
class ApplicationScope(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    /** Starts [block] outside the caller: cancelling the caller (or its `await()`) does not cancel [block]. */
    fun <T> async(block: suspend CoroutineScope.() -> T): Deferred<T> = scope.async(block = block)
}
