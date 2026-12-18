package com.mzagorscak.spiza.data.recipe.model

/** Firestore document `households/{householdId}/recipes/{id}`. */
data class RecipeDto(
    val id: String,
    val name: String,
    val link: String,
    val note: String,
)
