package com.mzagorscak.spiza.data.account

/** Firestore data of a whole account. Field and collection names are in `HouseholdFields` and `UserFields`. */
interface AccountDataSource {
    /**
     * Reads from the server only (never the cache, so it throws when offline), then deletes every household [userId] owns
     * together with all its `items`, `recipes` and `mealPlan`, one batch per household, one after another; then, in a final
     * batch, every `joinKeys` document of [userId], [userId] from `joinedMembers` of the households they only joined, and
     * `users/{userId}`. Throws at the first failed read or commit (later batches are not attempted), or before deleting anything
     * when the owner of one of the households can not be read. A failure can leave owned households deleted, but the rest of the
     * account intact.
     *
     * Idempotent, so it can be called again and resumes where it failed. The reads and the batches are not one transaction.
     * A household the user is added to with their join key in the meantime makes the final batch fail (the rules only delete an
     * existing key, and adding a member consumes it), so a retry sees it. An item, recipe or plan entry added to an owned
     * household in the meantime is left orphaned (a tiny window).
     */
    suspend fun deleteAccountData(userId: String)
}
