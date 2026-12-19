package com.mzagorscak.spiza.domain.model

/** What kind of dish a recipe is; every recipe has one. */
enum class RecipeCategory {
    Savory,
    Sweet,
}

/** A recipe shared by every member of a household. A null [link] / [note] means "none"; at least one of them is set. */
data class Recipe(
    val id: String,
    val name: String,
    val link: String?,
    val note: String?,
    val category: RecipeCategory,
)

/** Validated and normalized recipe content, ready to be written: [name] is trimmed, [link] has a lowercase http(s) scheme. */
data class RecipeDraft(
    val name: String,
    val link: String?,
    val note: String?,
    val category: RecipeCategory,
)

/** What the recipe list shows: [query] matches the name (trimmed, ignoring case, blank = any); a null [category] is every category. */
data class RecipeFilter(
    val query: String = "",
    val category: RecipeCategory? = null,
)

/** Maximum lengths of the editor fields, e.g. for character counters; [RecipeValidation] enforces the same values. */
data class RecipeLimits(
    val maxNameLength: Int,
    val maxLinkLength: Int,
    val maxNoteLength: Int,
)

enum class RecipeValidationError {
    NameBlank,
    NameTooLong,
    LinkInvalid,
    LinkTooLong,
    NoteTooLong,
    LinkOrNoteRequired,
}

sealed interface RecipeValidationResult {
    data class Valid(
        val draft: RecipeDraft,
    ) : RecipeValidationResult

    /** Every applicable error at once, so each field can be marked. Never empty. */
    data class Invalid(
        val errors: Set<RecipeValidationError>,
    ) : RecipeValidationResult
}

/** Outcome of the repository write; the repository enforces the recipe limit. */
sealed interface AddRecipeResult {
    data class Added(
        val recipeId: String,
    ) : AddRecipeResult

    data class LimitReached(
        val limit: Int,
    ) : AddRecipeResult

    data object NotSignedIn : AddRecipeResult
}

/** Outcome of the repository update; the recipe may have been deleted by another member since the list was fetched. */
sealed interface UpdateRecipeResult {
    data object Updated : UpdateRecipeResult

    data object NotFound : UpdateRecipeResult
}

/** Outcome of saving the recipe editor; expected outcomes are results, unexpected failures are thrown. */
sealed interface SaveRecipeResult {
    data class Saved(
        val recipeId: String,
    ) : SaveRecipeResult

    data class Invalid(
        val errors: Set<RecipeValidationError>,
    ) : SaveRecipeResult

    /** Only when adding. */
    data class LimitReached(
        val limit: Int,
    ) : SaveRecipeResult

    /** Only when adding. */
    data object NotSignedIn : SaveRecipeResult

    /** Only when updating: another member deleted the recipe in the meantime. */
    data object NotFound : SaveRecipeResult
}
