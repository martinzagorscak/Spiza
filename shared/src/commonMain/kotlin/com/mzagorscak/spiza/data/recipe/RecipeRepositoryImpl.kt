package com.mzagorscak.spiza.data.recipe

import com.mzagorscak.spiza.auth.AuthService
import com.mzagorscak.spiza.coroutines.ApplicationScope
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.crash.dataErrorReason
import com.mzagorscak.spiza.crash.recordError
import com.mzagorscak.spiza.data.recipe.model.RecipeDto
import com.mzagorscak.spiza.data.recipe.model.hasUnknownCategory
import com.mzagorscak.spiza.data.recipe.model.toDomain
import com.mzagorscak.spiza.data.recipe.model.toFieldValue
import com.mzagorscak.spiza.domain.constraints.ConstraintsManager
import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.UpdateRecipeResult
import com.mzagorscak.spiza.domain.repository.RecipeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

// Firestore completes writes only once the server acknowledged them, which never happens while offline. Offline the
// write is already applied locally and synced later, so a timeout is not a failure.
private const val WRITE_TIMEOUT_MS = 10_000L

internal class RecipeRepositoryImpl(
    private val dataSource: RecipeDataSource,
    private val authService: AuthService,
    private val constraintsManager: ConstraintsManager,
    private val applicationScope: ApplicationScope,
    private val crashLogger: CrashLogger,
) : RecipeRepository {
    override suspend fun getRecipes(householdId: String): List<Recipe> {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to get recipes of household $householdId")
                .let { return emptyList() }

        return dataSource.getRecipes(householdId).map { it.toDomain(householdId) }
    }

    // There is no single-document read: the list comes from the Firestore cache when it is fresh, so it is cheap.
    override suspend fun getRecipe(
        householdId: String,
        recipeId: String,
    ): Recipe? {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to get recipe $recipeId of household $householdId")
                .let { return null }

        return dataSource.getRecipes(householdId).firstOrNull { it.id == recipeId }?.toDomain(householdId)
    }

    // Writes run in the application scope: the user may leave the editor while one runs (offline it waits for
    // WRITE_TIMEOUT_MS), and leaving must not abandon a write halfway, e.g. after the limit check but before the write.
    override suspend fun addRecipe(
        householdId: String,
        draft: RecipeDraft,
    ): AddRecipeResult =
        detached(context = "Adding a recipe to household $householdId failed after the caller left") {
            writeNewRecipe(householdId = householdId, draft = draft)
        }

    override suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        draft: RecipeDraft,
    ): UpdateRecipeResult =
        detached(context = "Updating recipe $recipeId of household $householdId failed after the caller left") {
            writeRecipeUpdate(householdId = householdId, recipeId = recipeId, draft = draft)
        }

    override suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    ) = detached(context = "Deleting recipe $recipeId of household $householdId failed after the caller left") {
        writeRecipeDeletion(householdId = householdId, recipeId = recipeId)
    }

    /**
     * Runs [write] in [applicationScope] and waits for it. When the caller is cancelled (it left), only the wait ends and the
     * write goes on. A failure reaches a caller that still waits, which records it (`launchSafely`); after the caller left
     * nobody would, so it is recorded here under [context]. Recording in only one place keeps a failure from being logged twice.
     */
    private suspend fun <T> detached(
        context: String,
        write: suspend () -> T,
    ): T {
        val operation = applicationScope.async { write() }
        try {
            return operation.await()
        } catch (cancellation: CancellationException) {
            // The caller is still active, so the write itself was cancelled (e.g. a cancelled Play services Task): a failed
            // write, not a caller that left. As a cancellation it would be swallowed and leave the editor saving forever.
            if (currentCoroutineContext().isActive) throw IllegalStateException("Write was cancelled", cancellation)
            operation.invokeOnCompletion { error ->
                if (error != null && error !is CancellationException) crashLogger.recordError(context = context, error = error)
            }
            throw cancellation
        }
    }

    private suspend fun writeNewRecipe(
        householdId: String,
        draft: RecipeDraft,
    ): AddRecipeResult {
        val userId = authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to add a recipe to household $householdId")
                .let { return AddRecipeResult.NotSignedIn }

        // Constraint verification on a fresh count: another member may have added recipes since the list was shown.
        val recipeCount = dataSource.getRecipes(householdId).size
        if (constraintsManager.canAddRecipeToHousehold(recipeCount = recipeCount).not()) {
            crashLogger.logWarning(
                message = "User $userId tried to add a recipe to household $householdId, it already has the max number of recipes",
            )
            return AddRecipeResult.LimitReached(limit = constraintsManager.maxRecipesPerHousehold)
        }

        // The id is generated before the write, so it is known even when the write times out offline.
        val recipeId = dataSource.newRecipeId(householdId)
        withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
            dataSource.addRecipe(
                householdId = householdId,
                recipeId = recipeId,
                name = draft.name,
                link = draft.link.orEmpty(),
                note = draft.note.orEmpty(),
                category = draft.category.toFieldValue(),
            )
        }
            ?: crashLogger.logWarning(
                message = "Adding recipe $recipeId of household $householdId timed out, it will sync when online",
            )
        return AddRecipeResult.Added(recipeId = recipeId)
    }

    private suspend fun writeRecipeUpdate(
        householdId: String,
        recipeId: String,
        draft: RecipeDraft,
    ): UpdateRecipeResult {
        // NotFound rather than Updated: a signed-out update is never written, so it must not be reported as saved.
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to update recipe $recipeId of household $householdId")
                .let { return UpdateRecipeResult.NotFound }

        try {
            // Like household updates, see WRITE_TIMEOUT_MS.
            withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
                dataSource.updateRecipe(
                    householdId = householdId,
                    recipeId = recipeId,
                    name = draft.name,
                    link = draft.link.orEmpty(),
                    note = draft.note.orEmpty(),
                    category = draft.category.toFieldValue(),
                )
            }
                ?: crashLogger.logWarning(
                    message = "Updating recipe $recipeId of household $householdId timed out, it will sync when online",
                )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Another member deleted the recipe since it was opened: an expected outcome, not an error.
            if (error.dataErrorReason() != DataException.Reason.NotFound) throw error
            crashLogger.logWarning(message = "Recipe $recipeId of household $householdId was not found when updating it")
            return UpdateRecipeResult.NotFound
        }
        return UpdateRecipeResult.Updated
    }

    // Deleting a missing recipe succeeds in Firestore, so a recipe another member already deleted needs no special case.
    private suspend fun writeRecipeDeletion(
        householdId: String,
        recipeId: String,
    ) {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to delete recipe $recipeId of household $householdId")
                .let { return }

        // Like adding and updating, see WRITE_TIMEOUT_MS: offline the recipe is already gone from the local cache.
        withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
            dataSource.deleteRecipe(householdId = householdId, recipeId = recipeId)
        }
            ?: crashLogger.logWarning(
                message = "Deleting recipe $recipeId of household $householdId timed out, it will sync when online",
            )
    }

    // An unknown category is expected from a newer app version, so it is a warning; the id is enough to find the document.
    private fun RecipeDto.toDomain(householdId: String): Recipe {
        if (hasUnknownCategory) {
            crashLogger.logWarning(message = "Recipe $id of household $householdId has an unknown category, read as savory")
        }
        return toDomain()
    }

    private fun recordNonAuthenticatedError(message: String) =
        crashLogger.recordException(Throwable(message = "Non-authenticated user error: $message"))
}
