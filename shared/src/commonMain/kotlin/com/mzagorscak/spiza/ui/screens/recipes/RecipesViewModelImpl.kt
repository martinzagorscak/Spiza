package com.mzagorscak.spiza.ui.screens.recipes

import androidx.lifecycle.viewModelScope
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.ExpectedErrors
import com.mzagorscak.spiza.crash.catchAndRecord
import com.mzagorscak.spiza.crash.recordError
import com.mzagorscak.spiza.domain.usecase.GetRecipesUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdSelectionUseCase
import com.mzagorscak.spiza.ui.model.toPresentable
import com.mzagorscak.spiza.ui.screens.recipes.RecipesState.Body
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

private const val INITIAL_COUNT = 0

// Recipes are fetched once per request instead of listened to, so they are fetched again whenever they may have changed:
// on a household change, on returning to the screen, on pull-to-refresh and on retry.
internal class RecipesViewModelImpl(
    private val observeHouseholdSelection: ObserveHouseholdSelectionUseCase,
    private val getRecipes: GetRecipesUseCase,
    private val crashLogger: CrashLogger,
) : RecipesViewModel() {
    private val state = MutableStateFlow(RecipesState())
    private val retryTrigger = MutableStateFlow(INITIAL_COUNT)

    // Emits whether a refresh is a pull-to-refresh. Without a household there is nothing to refresh, so a request without a
    // subscriber may be dropped.
    private val refreshRequests = MutableSharedFlow<Boolean>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    // The screen starts right after it is opened, while the household's first fetch is already running: only later starts
    // (returning to the screen) fetch again.
    private var isFirstVisible = true

    init {
        observeBody()
            .onEach { body -> state.update { it.copy(body = body, isRefreshing = false) } }
            .launchIn(viewModelScope)
    }

    override fun state(): StateFlow<RecipesState> = state.asStateFlow()

    override fun onScreenVisible() {
        if (isFirstVisible) {
            isFirstVisible = false
            return
        }
        refreshRequests.tryEmit(false)
    }

    override fun onRefresh() {
        state.update { it.copy(isRefreshing = true) }
        refreshRequests.tryEmit(true)
    }

    // Resubscribing re-emits the household, which fetches its recipes again: covers both a failed household stream and a failed
    // first fetch.
    override fun onRetry() {
        state.update { it.copy(body = Body.Loading) }
        retryTrigger.update { it + 1 }
    }

    override fun onLinkOpenFailed(error: Throwable) {
        // Only the type: the message contains the link, which is user content.
        crashLogger.logWarning(message = "Opening recipe link failed: ${error::class.simpleName}")
        state.update { it.copy(snackbar = RecipesState.Snackbar.LinkOpenFailed) }
    }

    override fun onErrorShown() {
        state.update { it.copy(snackbar = null) }
    }

    // A household change (not a rename or a member change) cancels an in-flight fetch, and so does every new refresh request,
    // so a slow older response never overwrites a newer one.
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeBody(): Flow<Body> =
        retryTrigger.flatMapLatest {
            observeHouseholdSelection()
                .map { it.current }
                .onEach { household -> state.update { it.copy(householdName = household?.name) } }
                .map { it?.id }
                .distinctUntilChanged()
                .flatMapLatest { householdId ->
                    if (householdId == null) flowOf(Body.NoHousehold) else observeRecipes(householdId)
                }.catchAndRecord(crashLogger = crashLogger, context = "Recipes household stream failed") {
                    state.update { it.copy(householdName = null) }
                    emit(Body.Error)
                }
        }

    // The household's first fetch shows a loader, every refresh request cancels the fetch before it. [shown] is what this flow
    // emitted last (flatMapLatest collects it once per household); the state may still hold the previous household's list.
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeRecipes(householdId: String): Flow<Body> {
        var shown: Body = Body.Loading
        return refreshRequests
            .onStart { emit(false) }
            .mapLatest { isUserRequested ->
                loadRecipes(householdId = householdId, isUserRequested = isUserRequested, shown = shown).also { shown = it }
            }.onStart { emit(Body.Loading) }
    }

    // A failed fetch never ends the stream. A list that is already shown stays (it is only possibly outdated) and a snackbar
    // tells about the failure, except for a silent fetch: it runs on every return to the screen (also from the background),
    // so a snackbar there would be noise the user did not ask for. Without a list the failure blocks the screen with a retry.
    private suspend fun loadRecipes(
        householdId: String,
        isUserRequested: Boolean,
        shown: Body,
    ): Body =
        try {
            val recipes = getRecipes(householdId)
            if (recipes.isEmpty()) {
                Body.Empty(householdId = householdId)
            } else {
                Body.Content(
                    householdId = householdId,
                    recipes = recipes.map { it.toPresentable() },
                )
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Being removed from the household denies the fetch, which is expected like for a listener.
            crashLogger.recordError(context = "Fetching recipes failed", error = error, expected = ExpectedErrors.streams)
            when (shown) {
                is Body.Content, is Body.Empty -> {
                    if (isUserRequested) state.update { it.copy(snackbar = RecipesState.Snackbar.RefreshFailed) }
                    shown
                }
                else -> Body.Error
            }
        }
}
