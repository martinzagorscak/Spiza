package com.mzagorscak.spiza.ui.screens.recipes.details

import androidx.lifecycle.viewModelScope
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.ExpectedErrors
import com.mzagorscak.spiza.crash.recordError
import com.mzagorscak.spiza.domain.usecase.GetRecipeUseCase
import com.mzagorscak.spiza.ui.model.toPresentableDetails
import com.mzagorscak.spiza.ui.screens.recipes.details.RecipeDetailsState.Body
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update

// The recipe is fetched once per request instead of listened to, so it is fetched again whenever it may have changed:
// on returning to the screen (e.g. from the editor) and on retry.
internal class RecipeDetailsViewModelImpl(
    private val householdId: String,
    private val recipeId: String,
    private val getRecipe: GetRecipeUseCase,
    private val crashLogger: CrashLogger,
) : RecipeDetailsViewModel() {
    private val state = MutableStateFlow(RecipeDetailsState())
    private val loadRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    // The screen starts right after it is opened, while the first fetch is already running: only later starts (returning to
    // the screen) fetch again.
    private var isFirstVisible = true

    init {
        observeBody()
    }

    override fun state(): StateFlow<RecipeDetailsState> = state.asStateFlow()

    override fun onScreenVisible() {
        if (isFirstVisible) {
            isFirstVisible = false
            return
        }
        loadRequests.tryEmit(Unit)
    }

    override fun onRetry() {
        state.update { it.copy(body = Body.Loading) }
        loadRequests.tryEmit(Unit)
    }

    override fun onLinkOpenFailed(error: Throwable) {
        // Only the type: the message contains the link, which is user content.
        crashLogger.logWarning(message = "Opening recipe link failed: ${error::class.simpleName}")
        state.update { it.copy(snackbar = RecipeDetailsState.Snackbar.LinkOpenFailed) }
    }

    override fun onErrorShown() {
        state.update { it.copy(snackbar = null) }
    }

    // Every request cancels the fetch before it, so a slow older response never overwrites a newer one.
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeBody() {
        loadRequests
            .onStart { emit(Unit) }
            .mapLatest { loadRecipe() }
            .onEach { body -> state.update { it.copy(body = body) } }
            .launchIn(viewModelScope)
    }

    // A failed fetch never ends the stream. A recipe that is already shown stays (it is only possibly outdated): the silent
    // fetch runs on every return to the screen, so an error there would be noise the user did not ask for. Without a recipe
    // the failure blocks the screen with a retry.
    private suspend fun loadRecipe(): Body =
        try {
            getRecipe(householdId = householdId, recipeId = recipeId)
                ?.let { Body.Content(recipe = it.toPresentableDetails()) }
                ?: Body.NotFound
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Being removed from the household denies the fetch, which is expected like for a listener.
            crashLogger.recordError(context = "Fetching recipe failed", error = error, expected = ExpectedErrors.streams)
            state.value.body as? Body.Content ?: Body.Error
        }
}
