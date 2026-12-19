package com.mzagorscak.spiza.data.recipe.model

import com.mzagorscak.spiza.data.recipe.RecipeFields
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeCategory

/**
 * Firestore document `households/{householdId}/recipes/{id}`. [category] is the raw stored value, null when the document has
 * none (stored before categories existed) or it is not a string.
 */
data class RecipeDto(
    val id: String,
    val name: String,
    val link: String,
    val note: String,
    val category: String?,
)

/** A [category] other than the known `RecipeFields.CATEGORY_*` values, e.g. written by a newer app version. Missing is not unknown. */
val RecipeDto.hasUnknownCategory: Boolean
    get() = category != null && category.toRecipeCategory() == null

// The data source stores "none" as an empty string (the rules require every field), the domain as null.
// A missing or unknown category reads as savory, so old documents and newer values still show up.
fun RecipeDto.toDomain(): Recipe =
    Recipe(
        id = id,
        name = name,
        link = link.ifEmpty { null },
        note = note.ifEmpty { null },
        category = category?.toRecipeCategory() ?: RecipeCategory.Savory,
    )

fun RecipeCategory.toFieldValue(): String =
    when (this) {
        RecipeCategory.Savory -> RecipeFields.CATEGORY_SAVORY
        RecipeCategory.Sweet -> RecipeFields.CATEGORY_SWEET
    }

private fun String.toRecipeCategory(): RecipeCategory? =
    when (this) {
        RecipeFields.CATEGORY_SAVORY -> RecipeCategory.Savory
        RecipeFields.CATEGORY_SWEET -> RecipeCategory.Sweet
        else -> null
    }
