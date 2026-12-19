package com.mzagorscak.spiza.data.mealPlan.model

import com.mzagorscak.spiza.domain.model.MealPlanEntry
import kotlinx.datetime.LocalDate

/** Firestore document `households/{householdId}/mealPlan/{id}`. [date] is the raw stored value, `YYYY-MM-DD` when valid. */
data class MealPlanEntryDto(
    val id: String,
    val recipeId: String,
    val date: String,
    val position: Double,
)

/** Null when [MealPlanEntryDto.date] is not a valid `YYYY-MM-DD` date. */
fun MealPlanEntryDto.toDomain(): MealPlanEntry? {
    val localDate = LocalDate.Formats.ISO.parseOrNull(date) ?: return null
    return MealPlanEntry(id = id, recipeId = recipeId, date = localDate, position = position)
}

/** `YYYY-MM-DD`, the format the rules require and that sorts chronologically as a string. */
fun LocalDate.toFieldValue(): String = toString()
