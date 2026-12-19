package com.mzagorscak.spiza.data.remoteConfig

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import assertk.assertions.single
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.fakes.FakeCrashLogger
import com.mzagorscak.spiza.fakes.FakeRemoteConfigDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

class RemoteConfigFetcherTest {
    private val dataSource = FakeRemoteConfigDataSource()
    private val crashLogger = FakeCrashLogger()
    private val fetcher = RemoteConfigFetcher(dataSource = dataSource, crashLogger = crashLogger)

    @Test
    fun fetchLatest_fetchesAndActivatesOnEveryCall() =
        runTest {
            // The app update check runs again each time the app returns to the foreground and must see newly published values.
            fetcher.fetchLatest()
            dataSource.publish(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)

            fetcher.fetchLatest()

            assertThat(dataSource.fetchCount).isEqualTo(2)
            assertThat(dataSource.getBoolean(RemoteConfigKeys.ANDROID_RECIPES_ENABLED)).isTrue()
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun fetchLatest_andAwaitFirstFetch_shareTheFetchThatIsRunning() =
        runTest(UnconfinedTestDispatcher()) {
            val gate = CompletableDeferred<Unit>()
            dataSource.fetchGate = gate
            dataSource.publish(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)
            val appUpdateCheck = launch { fetcher.fetchLatest() }
            var flagsRead: Boolean? = null
            val featureFlags =
                launch {
                    fetcher.awaitFirstFetch()
                    flagsRead = dataSource.getBoolean(RemoteConfigKeys.ANDROID_RECIPES_ENABLED)
                }
            assertThat(featureFlags.isCompleted).isFalse()

            gate.complete(Unit)
            appUpdateCheck.join()
            featureFlags.join()

            assertThat(dataSource.fetchCount).isEqualTo(1)
            // Read only after the shared fetch activated the published value, not the default from before it.
            assertThat(flagsRead).isEqualTo(true)
        }

    @Test
    fun awaitFirstFetch_doesNotFetchAgain_afterAFetchCompleted() =
        runTest {
            fetcher.fetchLatest()

            fetcher.awaitFirstFetch()

            assertThat(dataSource.fetchCount).isEqualTo(1)
        }

    @Test
    fun fetchLatest_fetchesAgain_afterAwaitFirstFetchCompleted() =
        runTest {
            // The flags' fetch at app start must not make the later app update re-checks skip their own fetch.
            fetcher.awaitFirstFetch()
            dataSource.publish(key = RemoteConfigKeys.ANDROID_RECIPES_ENABLED, value = true)

            fetcher.fetchLatest()

            assertThat(dataSource.fetchCount).isEqualTo(2)
            assertThat(dataSource.getBoolean(RemoteConfigKeys.ANDROID_RECIPES_ENABLED)).isTrue()
        }

    @Test
    fun awaitFirstFetch_fetches_whenNothingFetchedYet() =
        runTest {
            fetcher.awaitFirstFetch()

            assertThat(dataSource.fetchCount).isEqualTo(1)
        }

    // region Error handling

    @Test
    fun awaitFirstFetch_returns_andLogsAWarning_whenOffline() =
        runTest {
            // A failed fetch still completes the app start's fetch: the flags are read from the last activated values.
            dataSource.fetchFailure = DataException(reason = DataException.Reason.Offline, message = "No connection")

            fetcher.awaitFirstFetch()
            fetcher.awaitFirstFetch()

            assertThat(dataSource.fetchCount).isEqualTo(1)
            assertThat(crashLogger.warnings).single().contains("No connection")
            assertThat(crashLogger.exceptions).isEmpty()
        }

    @Test
    fun fetchLatest_returns_andRecordsANonFatal_whenTheFetchFailsUnexpectedly() =
        runTest {
            val failure = DataException(reason = DataException.Reason.Unknown, message = "Remote Config SDK error")
            dataSource.fetchFailure = failure

            fetcher.fetchLatest()

            assertThat(crashLogger.exceptions).single().transform { it.cause?.message }.isEqualTo(failure.message)
        }

    @Test
    fun fetchLatest_returns_andLogsAWarning_whenTheFetchTimesOut() =
        runTest {
            dataSource.neverCompleteFetch = true

            fetcher.fetchLatest()

            assertThat(crashLogger.warnings).single().contains("timeout")
            assertThat(crashLogger.exceptions).isEmpty()
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun awaitFirstFetch_fetches_whenTheEarlierFetchWasCancelled() =
        runTest(UnconfinedTestDispatcher()) {
            // A cancelled fetch (e.g. the screen that started it closed) must not count as the app start's fetch.
            dataSource.fetchGate = CompletableDeferred()
            launch { fetcher.fetchLatest() }.cancel()
            dataSource.fetchGate = null

            fetcher.awaitFirstFetch()

            assertThat(dataSource.fetchCount).isEqualTo(2)
        }

    // endregion
}
