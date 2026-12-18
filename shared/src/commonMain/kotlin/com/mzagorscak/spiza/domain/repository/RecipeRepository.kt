package com.mzagorscak.spiza.domain.repository

import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.UpdateRecipeResult

/** Recipes of a household, fetched on demand. Calls throw on unexpected failures. */
interface RecipeRepository {
    /** Unordered: sorting is the use case's job. */
    suspend fun getRecipes(householdId: String): List<Recipe>

    /** Null when the recipe does not exist (e.g. another member deleted it). */
    suspend fun getRecipe(
        householdId: String,
        recipeId: String,
    ): Recipe?

    /** Enforces the per-household recipe limit; [draft] must already be validated. */
    suspend fun addRecipe(
        householdId: String,
        draft: RecipeDraft,
    ): AddRecipeResult

    /** [draft] must already be validated. */
    suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        draft: RecipeDraft,
    ): UpdateRecipeResult

    suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    )
}
