package com.mzagorscak.spiza.data.recipe

import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.withOperation
import com.mzagorscak.spiza.data.BridgeError
import com.mzagorscak.spiza.data.recipe.model.RecipeDto
import com.mzagorscak.spiza.data.toDataException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class IosRecipeDataSource(
    private val bridge: IosRecipeBridge,
    private val crashLogger: CrashLogger,
) : RecipeDataSource {
    override suspend fun getRecipes(householdId: String): List<RecipeDto> =
        suspendCancellableCoroutine<List<IosRecipeDocument>> { continuation ->
            bridge.getRecipes(householdId) { recipes, error ->
                if (error == null) {
                    continuation.resume(recipes)
                } else {
                    continuation.resumeWithException(
                        error.toDataException().withOperation("query households/$householdId/recipes"),
                    )
                }
            }
        }.mapNotNull { document ->
            // A malformed document is skipped instead of failing the whole list, but logged so it is noticed.
            document.toRecipeDto()
                ?: null.also { crashLogger.logWarning(message = "Skipped malformed recipe document ${document.id}") }
        }

    override suspend fun addRecipe(
        householdId: String,
        name: String,
        link: String,
        note: String,
    ): String =
        suspendCancellableCoroutine { continuation ->
            bridge.addRecipe(householdId, name, link, note) { recipeId, error ->
                if (error == null) {
                    continuation.resume(recipeId)
                } else {
                    continuation.resumeWithException(
                        error.toDataException().withOperation("set households/$householdId/recipes/$recipeId"),
                    )
                }
            }
        }

    override suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
    ) = write(operation = "update households/$householdId/recipes/$recipeId") {
        bridge.updateRecipe(householdId, recipeId, name, link, note, it)
    }

    override suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    ) = write(operation = "delete households/$householdId/recipes/$recipeId") {
        bridge.deleteRecipe(householdId, recipeId, it)
    }

    private suspend fun write(
        operation: String,
        block: (onComplete: (BridgeError?) -> Unit) -> Unit,
    ) {
        suspendCancellableCoroutine { continuation ->
            block { error ->
                if (error == null) {
                    continuation.resume(Unit)
                } else {
                    continuation.resumeWithException(error.toDataException().withOperation(operation))
                }
            }
        }
    }
}

private fun IosRecipeDocument.toRecipeDto(): RecipeDto? {
    val name = name ?: return null
    return RecipeDto(
        id = id,
        name = name,
        link = link.orEmpty(),
        note = note.orEmpty(),
    )
}
