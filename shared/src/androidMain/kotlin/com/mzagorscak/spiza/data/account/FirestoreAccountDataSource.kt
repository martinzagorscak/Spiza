package com.mzagorscak.spiza.data.account

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.mzagorscak.spiza.crash.DataException
import com.mzagorscak.spiza.data.dataCall
import com.mzagorscak.spiza.data.household.HouseholdFields
import com.mzagorscak.spiza.data.mealPlan.MealPlanFields
import com.mzagorscak.spiza.data.recipe.RecipeFields
import com.mzagorscak.spiza.data.user.UserFields
import kotlinx.coroutines.tasks.await

class FirestoreAccountDataSource(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : AccountDataSource {
    // Not one batch: 3 owned households (ConstraintsManager), each with up to 100 items, 100 recipes and its meal plan (105 entries:
    // two shown weeks and one kept past week), exceed the 500 writes limit. So each owned household is deleted atomically with its
    // subcollections in its own batch (<= 306 writes), one after another, and a final batch deletes the join keys, the memberships and the
    // profile. If a batch fails, the owned households deleted before it stay deleted, but the account (profile, join key, other
    // memberships) is untouched and a retry resumes, because everything is re-queried. Server reads only: the batches must act
    // on the current data, never on a stale cache.
    // The join keys are read before the memberships, so a key consumed in between makes the final batch fail (see the KDoc).
    override suspend fun deleteAccountData(userId: String) {
        val joinKeys =
            dataCall("query joinKeys where userId == $userId") {
                firestore
                    .collection(HouseholdFields.COLLECTION_JOIN_KEYS)
                    .whereEqualTo(HouseholdFields.USER_ID, userId)
                    .get(Source.SERVER)
                    .await()
                    .documents
            }
        val households =
            dataCall("query households where joinedMembers contains $userId") {
                firestore
                    .collection(HouseholdFields.COLLECTION_HOUSEHOLDS)
                    .whereArrayContains(HouseholdFields.JOINED_MEMBERS, userId)
                    .get(Source.SERVER)
                    .await()
                    .documents
            }

        val ownedHouseholds = mutableListOf<DocumentReference>()
        val joinedHouseholds = mutableListOf<DocumentReference>()
        households.forEach { household ->
            // Unlike the listeners, a malformed household is not skipped: it would stay behind with the user in it.
            val ownerId =
                household.get(HouseholdFields.OWNER_ID) as? String
                    ?: throw DataException(
                        reason = DataException.Reason.Unknown,
                        message = "Household ${household.id} has no readable owner",
                    )
            if (ownerId == userId) ownedHouseholds += household.reference else joinedHouseholds += household.reference
        }

        // Also for the other members: a household can not exist without its owner.
        ownedHouseholds.forEach { household -> deleteOwnedHousehold(household = household, userId = userId) }

        val batch = firestore.batch()
        joinKeys.forEach { batch.delete(it.reference) }
        joinedHouseholds.forEach { batch.update(it, HouseholdFields.JOINED_MEMBERS, FieldValue.arrayRemove(userId)) }
        batch.delete(firestore.collection(UserFields.COLLECTION_USERS).document(userId))
        dataCall("batch delete account data of user $userId") { batch.commit().await() }
    }

    // Firestore does not delete subcollections, so the items, recipes and meal plan go in the same batch as the household.
    private suspend fun deleteOwnedHousehold(
        household: DocumentReference,
        userId: String,
    ) {
        val items =
            dataCall("query households/${household.id}/items") {
                household
                    .collection(HouseholdFields.ITEMS)
                    .get(Source.SERVER)
                    .await()
                    .documents
            }
        val recipes =
            dataCall("query households/${household.id}/recipes") {
                household
                    .collection(RecipeFields.RECIPES)
                    .get(Source.SERVER)
                    .await()
                    .documents
            }
        val mealPlan =
            dataCall("query households/${household.id}/mealPlan") {
                household
                    .collection(MealPlanFields.MEAL_PLAN)
                    .get(Source.SERVER)
                    .await()
                    .documents
            }

        val batch = firestore.batch()
        items.forEach { batch.delete(it.reference) }
        recipes.forEach { batch.delete(it.reference) }
        mealPlan.forEach { batch.delete(it.reference) }
        batch.delete(household)
        dataCall("batch delete owned household ${household.id} of user $userId") { batch.commit().await() }
    }
}
