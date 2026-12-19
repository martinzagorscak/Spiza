package com.mzagorscak.spiza.data.mealPlan

import com.mzagorscak.spiza.auth.AuthService
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.crash.dataErrorReason
import com.mzagorscak.spiza.crash.isQuotaExceeded
import com.mzagorscak.spiza.data.mealPlan.model.MealPlanEntryDto
import com.mzagorscak.spiza.data.mealPlan.model.toDomain
import com.mzagorscak.spiza.data.mealPlan.model.toFieldValue
import com.mzagorscak.spiza.domain.constraints.ConstraintsManager
import com.mzagorscak.spiza.domain.model.MealPlanEntry
import com.mzagorscak.spiza.domain.model.PlanRecipeResult
import com.mzagorscak.spiza.domain.repository.MealPlanRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.milliseconds

// Firestore completes writes only once the server acknowledged them, which never happens while offline. Offline the
// write is already applied locally (the listener shows it at once) and synced later, so a timeout is not a failure.
private const val WRITE_TIMEOUT_MS = 10_000L
private const val ENTRIES_RETRY_COUNT = 3
private const val OBSERVATION_RETRY_DELAY_MS = 1_000L

internal class MealPlanRepositoryImpl(
    private val dataSource: MealPlanDataSource,
    private val authService: AuthService,
    private val constraintsManager: ConstraintsManager,
    private val crashLogger: CrashLogger,
) : MealPlanRepository {
    override fun observeEntries(
        householdId: String,
        from: LocalDate,
        until: LocalDate,
    ): Flow<List<MealPlanEntry>> {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to observe the meal plan of household $householdId")
                .let { return flowOf(emptyList()) }

        return dataSource
            .observeEntries(householdId = householdId, fromDate = from.toFieldValue(), untilDate = until.toFieldValue())
            .map { entries -> entries.mapNotNull { it.toDomain(householdId) } }
            // Like the items listener: right after joining or creating a household the rules can reject the first listener
            // (they read the parent document, which the server may not have committed yet). Retrying resolves it.
            .retryWhen { cause, attempt ->
                crashLogger.logWarning(
                    message = "Meal plan listener of household $householdId failed (attempt $attempt): ${cause.message}",
                )
                shouldRetryObservation(cause = cause, attempt = attempt)
            }
    }

    override suspend fun addEntry(
        householdId: String,
        recipeId: String,
        date: LocalDate,
        position: Double,
        dayRecipeCount: Int,
    ): PlanRecipeResult {
        val userId = authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to plan a recipe in household $householdId")
                .let { return PlanRecipeResult.NotSignedIn }

        if (constraintsManager.canAddRecipeToMealPlanDay(recipeCount = dayRecipeCount).not()) {
            logLimitReached(userId = userId, householdId = householdId)
            return PlanRecipeResult.LimitReached(limit = constraintsManager.maxRecipesPerMealPlanDay)
        }

        withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
            dataSource.addEntry(householdId = householdId, recipeId = recipeId, date = date.toFieldValue(), position = position)
        }
            ?: crashLogger.logWarning(
                message = "Planning recipe $recipeId in household $householdId timed out, it will sync when online",
            )
        return PlanRecipeResult.Planned
    }

    override suspend fun moveEntry(
        householdId: String,
        entryId: String,
        date: LocalDate,
        position: Double,
        dayRecipeCount: Int,
    ): PlanRecipeResult {
        val userId = authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to move meal plan entry $entryId of household $householdId")
                .let { return PlanRecipeResult.NotSignedIn }

        if (constraintsManager.canAddRecipeToMealPlanDay(recipeCount = dayRecipeCount).not()) {
            logLimitReached(userId = userId, householdId = householdId)
            return PlanRecipeResult.LimitReached(limit = constraintsManager.maxRecipesPerMealPlanDay)
        }

        try {
            withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
                dataSource.moveEntry(householdId = householdId, entryId = entryId, date = date.toFieldValue(), position = position)
            }
                ?: crashLogger.logWarning(
                    message = "Moving meal plan entry $entryId of household $householdId timed out, it will sync when online",
                )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            // Another member removed the entry while it was being dragged: an expected outcome, not an error.
            if (error.dataErrorReason() != DataException.Reason.NotFound) throw error
            crashLogger.logWarning(message = "Meal plan entry $entryId of household $householdId was not found when moving it")
            return PlanRecipeResult.Unchanged
        }
        return PlanRecipeResult.Planned
    }

    // Deleting a missing entry succeeds in Firestore, so an entry another member already removed needs no special case.
    override suspend fun removeEntry(
        householdId: String,
        entryId: String,
    ) {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to remove meal plan entry $entryId of household $householdId")
                .let { return }

        withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
            dataSource.deleteEntry(householdId = householdId, entryId = entryId)
        }
            ?: crashLogger.logWarning(
                message = "Removing meal plan entry $entryId of household $householdId timed out, it will sync when online",
            )
    }

    override suspend fun deleteEntriesBefore(
        householdId: String,
        date: LocalDate,
    ) {
        authService.currentUser?.uid
            ?: recordNonAuthenticatedError(message = "User tried to delete past meal plan entries of household $householdId")
                .let { return }

        withTimeoutOrNull(WRITE_TIMEOUT_MS.milliseconds) {
            dataSource.deleteEntriesBefore(householdId = householdId, date = date.toFieldValue())
        }
            ?: crashLogger.logWarning(
                message = "Deleting past meal plan entries of household $householdId timed out, it will sync when online",
            )
    }

    // The rules only check the date's shape, so an impossible date (e.g. 2026-02-31) is skipped like a malformed document.
    private fun MealPlanEntryDto.toDomain(householdId: String): MealPlanEntry? {
        val entry = toDomain()
        if (entry == null) {
            crashLogger.logWarning(message = "Skipped meal plan entry $id of household $householdId with an invalid date")
        }
        return entry
    }

    private fun logLimitReached(
        userId: String,
        householdId: String,
    ) = crashLogger.logWarning(
        message = "User $userId tried to plan a recipe on a full day of household $householdId",
    )

    // Every retry re-reads the whole query, so a used-up quota is not retried: it burns more reads and can not succeed.
    private suspend fun shouldRetryObservation(
        cause: Throwable,
        attempt: Long,
    ): Boolean {
        if (cause.isQuotaExceeded()) return false
        return (attempt < ENTRIES_RETRY_COUNT).also { if (it) delay(OBSERVATION_RETRY_DELAY_MS.milliseconds) }
    }

    private fun recordNonAuthenticatedError(message: String) =
        crashLogger.recordException(Throwable(message = "Non-authenticated user error: $message"))
}
