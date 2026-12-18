package com.mzagorscak.spiza.data.recipe

import com.mzagorscak.spiza.data.recipe.model.RecipeDto

/**
 * Recipes of a household (`households/{householdId}/recipes/{recipeId}`), fetched on demand rather than observed.
 * Suspend calls throw on failure.
 */
interface RecipeDataSource {
    /** Unordered: sorting is a domain concern. */
    suspend fun getRecipes(householdId: String): List<RecipeDto>

    /** Returns the id of the new recipe. An empty [link] / [note] means "none". */
    suspend fun addRecipe(
        householdId: String,
        name: String,
        link: String,
        note: String,
    ): String

    suspend fun updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
    )

    suspend fun deleteRecipe(
        householdId: String,
        recipeId: String,
    )
}

/** Subcollection of `HouseholdFields.COLLECTION_HOUSEHOLDS`. */
object RecipeFields {
    const val RECIPES = "recipes"
    const val NAME = "name"
    const val LINK = "link"
    const val NOTE = "note"
}
