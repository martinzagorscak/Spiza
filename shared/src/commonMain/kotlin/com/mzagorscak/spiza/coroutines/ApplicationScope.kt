package com.mzagorscak.spiza.coroutines

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Lives as long as the app process, for work that must finish after the screen that started it is gone (e.g. a write the user
 * left behind). Not for UI work: screens use `viewModelScope`. A typed wrapper, so a plain [CoroutineScope] is never injected
 * by accident. Its [SupervisorJob] keeps one failed operation from cancelling the others. Main like `viewModelScope`, so
 * work moved here (Firestore calls, Swift bridge calls) keeps running on the thread it ran on before.
 */
class ApplicationScope(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
) {
    /** Starts [block] outside the caller: cancelling the caller (or its `await()`) does not cancel [block]. */
    fun <T> async(block: suspend CoroutineScope.() -> T): Deferred<T> = scope.async(block = block)
}
