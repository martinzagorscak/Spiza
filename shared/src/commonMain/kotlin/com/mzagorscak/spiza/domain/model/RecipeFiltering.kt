package com.mzagorscak.spiza.domain.model

/** Applies a [RecipeFilter] to recipes that are already ordered; the order is kept. */
object RecipeFiltering {
    fun filter(
        recipes: List<Recipe>,
        filter: RecipeFilter,
    ): List<Recipe> {
        val query = filter.query.trim()
        return recipes.filter { recipe ->
            (filter.category == null || recipe.category == filter.category) &&
                (query.isEmpty() || recipe.name.contains(query, ignoreCase = true))
        }
    }
}
