package com.mzagorscak.spiza.domain.repository

import com.mzagorscak.spiza.domain.model.MealPlanEntry
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** The meal plan of a household, live-synced between its members. Streams fail and calls throw on unexpected failures. */
interface MealPlanRepository {
    /** Entries planned on [from] up to, but not including, [until]; unordered (grouping and ordering are the use case's job). */
    fun observeEntries(
        householdId: String,
        from: LocalDate,
        until: LocalDate,
    ): Flow<List<MealPlanEntry>>

    /**
     * Plans [recipeId] on [date] at [position]. Enforces the per-day limit on [dayRecipeCount], the number of recipes the day
     * has now. Returns [PlanRecipeResult.Planned], [PlanRecipeResult.LimitReached] or [PlanRecipeResult.NotSignedIn].
     */
    suspend fun addEntry(
        householdId: String,
        recipeId: String,
        date: LocalDate,
        position: Double,
        dayRecipeCount: Int,
    ): PlanRecipeResult

    /**
     * Moves the entry [entryId] to [date] at [position]. Enforces the per-day limit on [dayRecipeCount], the number of recipes
     * [date] has now. Returns [PlanRecipeResult.Planned], [PlanRecipeResult.LimitReached] or [PlanRecipeResult.NotSignedIn].
     */
    suspend fun moveEntry(
        householdId: String,
        entryId: String,
        date: LocalDate,
        position: Double,
        dayRecipeCount: Int,
    ): PlanRecipeResult

    suspend fun removeEntry(
        householdId: String,
        entryId: String,
    )

    /** Deletes every entry planned before [date], which the plan never shows again. */
    suspend fun deleteEntriesBefore(
        householdId: String,
        date: LocalDate,
    )
}
