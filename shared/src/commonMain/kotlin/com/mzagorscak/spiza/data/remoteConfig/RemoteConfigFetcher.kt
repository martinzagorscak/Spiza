package com.mzagorscak.spiza.data.remoteConfig

import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.crash.recordError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds

private const val FETCH_TIMEOUT_MS = 5_000L

private const val FETCH_FAILED_CONTEXT = "Fetching remote config failed"

// Being offline (including Remote Config throttling, see the data sources) is normal. Anything else is recorded as a non-fatal.
private val EXPECTED_FETCH_ERRORS = setOf(DataException.Reason.Offline)

/**
 * The single place that fetches Remote Config, shared by every repository that reads it (app update, feature flags), so one app
 * start makes one request. A fetch never throws: a failure or timeout is logged and the last activated values stay in use.
 * Callers that arrive while a fetch is running wait for it and use its result instead of starting another one.
 */
internal class RemoteConfigFetcher(
    private val dataSource: RemoteConfigDataSource,
    private val crashLogger: CrashLogger,
) {
    private val mutex = Mutex()

    // Fetches that ran to the end (succeeded, failed or timed out). A cancelled fetch does not count, so the next caller retries it.
    // Only written under the mutex; read before locking to tell whether a fetch finished while waiting for it.
    @Volatile
    private var completedFetches = 0

    /** Fetches the latest values; joins a fetch that is already running instead of starting a second one. */
    suspend fun fetchLatest() = fetchUnlessCompletedSince(completedFetches)

    /** Returns once a fetch of this process has completed (successfully or not), fetching only if none has yet. */
    suspend fun awaitFirstFetch() = fetchUnlessCompletedSince(0)

    private suspend fun fetchUnlessCompletedSince(seenFetches: Int) {
        mutex.withLock {
            if (completedFetches > seenFetches) return
            fetchAndActivate()
            completedFetches++
        }
    }

    private suspend fun fetchAndActivate() {
        val fetched =
            try {
                withTimeoutOrNull(FETCH_TIMEOUT_MS.milliseconds) { dataSource.fetchAndActivate() }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                crashLogger.recordError(context = FETCH_FAILED_CONTEXT, error = error, expected = EXPECTED_FETCH_ERRORS)
                return
            }
        if (fetched == null) crashLogger.logWarning(message = "$FETCH_FAILED_CONTEXT (timeout)")
    }
}
