package com.mzagorscak.spiza.data.recipe.model

import com.mzagorscak.spiza.domain.model.Recipe

/** Firestore document `households/{householdId}/recipes/{id}`. */
data class RecipeDto(
    val id: String,
    val name: String,
    val link: String,
    val note: String,
)

// The data source stores "none" as an empty string (the rules require every field), the domain as null.
fun RecipeDto.toDomain(): Recipe =
    Recipe(
        id = id,
        name = name,
        link = link.ifEmpty { null },
        note = note.ifEmpty { null },
    )
