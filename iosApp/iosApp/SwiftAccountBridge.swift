import FirebaseFirestore
import Foundation
import Shared

final class SwiftAccountBridge: NSObject, IosAccountBridge {
    // Same as FirestoreAccountDataSource. Not one batch: 3 owned households, each with up to 100 items, 100 recipes and its meal
    // plan (105 entries: two shown weeks and one kept past week), exceed the 500 writes limit. So each owned household is deleted
    // atomically with its subcollections in its own batch (<= 306 writes), one after another, and a final batch deletes the join
    // keys, the memberships and the profile. If a batch fails, the owned households deleted before it stay deleted, but the account
    // (profile, join key, other memberships) is untouched and a retry resumes, because everything is re-queried. Server reads only;
    // the first error is reported and nothing after it is attempted.
    // The join keys are read before the memberships, so a key consumed in between makes the final batch fail.
    func deleteAccountData(userId: String, onComplete: @escaping (BridgeError?) -> Void) {
        let fields = HouseholdFields.shared
        let firestore = Firestore.firestore()
        firestore.collection(fields.COLLECTION_JOIN_KEYS)
            .whereField(fields.USER_ID, isEqualTo: userId)
            .getDocuments(source: .server) { joinKeySnapshot, error in
                if let error = error {
                    onComplete(error.toBridgeError())
                    return
                }
                firestore.collection(fields.COLLECTION_HOUSEHOLDS)
                    .whereField(fields.JOINED_MEMBERS, arrayContains: userId)
                    .getDocuments(source: .server) { householdSnapshot, error in
                        if let error = error {
                            onComplete(error.toBridgeError())
                            return
                        }
                        var ownedHouseholds: [DocumentReference] = []
                        var joinedHouseholds: [DocumentReference] = []
                        for household in householdSnapshot?.documents ?? [] {
                            // Unlike the listeners, a malformed household is not skipped: it would stay behind with the user in it.
                            guard let ownerId = household.data()[fields.OWNER_ID] as? String else {
                                onComplete(
                                    BridgeError(reason: "Unknown", message: "Household \(household.documentID) has no readable owner"))
                                return
                            }
                            if ownerId == userId {
                                ownedHouseholds.append(household.reference)
                            } else {
                                joinedHouseholds.append(household.reference)
                            }
                        }
                        // Also for the other members: a household can not exist without its owner.
                        Self.deleteOwnedHouseholds(ownedHouseholds[...]) { error in
                            if let error = error {
                                onComplete(error.toBridgeError())
                                return
                            }
                            let batch = firestore.batch()
                            joinKeySnapshot?.documents.forEach { batch.deleteDocument($0.reference) }
                            joinedHouseholds.forEach {
                                batch.updateData([fields.JOINED_MEMBERS: FieldValue.arrayRemove([userId])], forDocument: $0)
                            }
                            batch.deleteDocument(firestore.collection(UserFields.shared.COLLECTION_USERS).document(userId))
                            batch.commit { error in
                                onComplete(error?.toBridgeError())
                            }
                        }
                    }
            }
    }

    /// One household after another, each in its own batch; stops at the first error.
    private static func deleteOwnedHouseholds(
        _ households: ArraySlice<DocumentReference>,
        completion: @escaping (Error?) -> Void
    ) {
        guard let household = households.first else {
            completion(nil)
            return
        }
        Self.deleteOwnedHousehold(household) { error in
            if let error = error {
                completion(error)
                return
            }
            Self.deleteOwnedHouseholds(households.dropFirst(), completion: completion)
        }
    }

    /// Firestore does not delete subcollections, so the items, recipes and meal plan go in the same batch as the household.
    private static func deleteOwnedHousehold(_ household: DocumentReference, completion: @escaping (Error?) -> Void) {
        household.collection(HouseholdFields.shared.ITEMS).getDocuments(source: .server) { itemSnapshot, error in
            if let error = error {
                completion(error)
                return
            }
            household.collection(RecipeFields.shared.RECIPES).getDocuments(source: .server) { recipeSnapshot, error in
                if let error = error {
                    completion(error)
                    return
                }
                household.collection(MealPlanFields.shared.MEAL_PLAN).getDocuments(source: .server) { mealPlanSnapshot, error in
                    if let error = error {
                        completion(error)
                        return
                    }
                    let batch = Firestore.firestore().batch()
                    itemSnapshot?.documents.forEach { batch.deleteDocument($0.reference) }
                    recipeSnapshot?.documents.forEach { batch.deleteDocument($0.reference) }
                    mealPlanSnapshot?.documents.forEach { batch.deleteDocument($0.reference) }
                    batch.deleteDocument(household)
                    batch.commit(completion: completion)
                }
            }
        }
    }
}
