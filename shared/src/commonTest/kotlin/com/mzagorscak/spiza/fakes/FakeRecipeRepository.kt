package com.mzagorscak.spiza.fakes

import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.UpdateRecipeResult
import com.mzagorscak.spiza.domain.repository.RecipeRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation

/**
 * Recipes of every household (the fake ignores the household id), in stored order: the real repository does not sort them.
 * Every write is recorded as an attempt first; successful writes are reflected in [recipes].
 */
class FakeRecipeRepository : RecipeRepository {
    val recipes = mutableListOf<Recipe>()

    /** When set, [getRecipes] and [getRecipe] throw it after recording the request (and after their gate, if any). */
    var getFailure: Throwable? = null

    /**
     * Gates per household id: [getRecipes] / [getRecipe] for a gated household suspend until its gate completes, like a slow
     * fetch, and read [recipes] only then.
     */
    val getGates = mutableMapOf<String, CompletableDeferred<Unit>>()

    /** When set, every write throws it after recording the attempt. */
    var writeFailure: Throwable? = null

    /** Writes never complete, like a write that is still waiting for the server. */
    var neverCompleteWrites = false

    /** When set, writes wait for it after recording the attempt, like a slow write; then [writeFailure] applies. */
    var writeGate: CompletableDeferred<Unit>? = null

    /** Household id of every [getRecipes] call. */
    val getRecipesRequests = mutableListOf<String>()

    /** Household id to recipe id of every [getRecipe] call. */
    val getRecipeRequests = mutableListOf<Pair<String, String>>()

    /** When set, [addRecipe] returns it without storing anything (the limit and sign-in checks live in the real repository). */
    var addResult: AddRecipeResult? = null

    /** Household id to draft of every [addRecipe] call. */
    val addedDrafts = mutableListOf<Pair<String, RecipeDraft>>()

    data class UpdatedRecipe(
        val householdId: String,
        val recipeId: String,
        val draft: RecipeDraft,
    )

    val updatedRecipes = mutableListOf<UpdatedRecipe>()

    /** Household id to recipe id of every [deleteRecipe] call. */
    val deletedRecipes = mutableListOf<Pair<String, String>>()

    private var nextRecipeId = 0

    override suspend fun getRecipes(householdId: String): List<Recipe> {
        getRecipesRequests += householdId
        read(householdId)
        return recipes.toList()
    }

    override suspend fun getRecipe(
        householdId: String,
        recipeId: String,
    ): Recipe? {
        getRecipeRequests += householdId to recipeId
        read(householdId)
        return recipes.firstOrNull { it.id == recipeId }
    }

    override suspend fun addRecipe(
        householdId: String,
        draft: RecipeDraft,
    ): AddRecipeResult {
        addedDrafts += householdId to draft
        write()
        addResult?.let { return it }
        val recipeId = "recipe-new-${++nextRecipeId}"
        recipes += Recipe(id = recipeId, name = draft.name, link = draft.link, note = draft.note, category = draft.category)
        return AddRecipeResult.Added(recipeId = recipeId)
    }

    // Like the real repository when another member deleted the recipe.
    override suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        draft: RecipeDraft,
    ): UpdateRecipeResult {
        updatedRecipes += UpdatedRecipe(householdId = householdId, recipeId = recipeId, draft = draft)
        write()
        val index = recipes.indexOfFirst { it.id == recipeId }
        if (index == -1) return UpdateRecipeResult.NotFound
        recipes[index] = Recipe(id = recipeId, name = draft.name, link = draft.link, note = draft.note, category = draft.category)
        return UpdateRecipeResult.Updated
    }

    override suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    ) {
        deletedRecipes += householdId to recipeId
        write()
        recipes.removeAll { it.id == recipeId }
    }

    private suspend fun read(householdId: String) {
        getGates[householdId]?.await()
        getFailure?.let { throw it }
    }

    private suspend fun write() {
        writeGate?.await()
        writeFailure?.let { throw it }
        if (neverCompleteWrites) awaitCancellation()
    }
}
