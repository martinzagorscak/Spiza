import FirebaseFirestore
import Foundation
import Shared

final class SwiftMealPlanBridge: NSObject, IosMealPlanBridge {
    private func mealPlan(_ householdId: String) -> CollectionReference {
        Firestore.firestore()
            .collection(HouseholdFields.shared.COLLECTION_HOUSEHOLDS)
            .document(householdId)
            .collection(MealPlanFields.shared.MEAL_PLAN)
    }

    // Same query as FirestoreMealPlanDataSource: a range on a single field only needs the automatic single-field index.
    // Malformed documents are filtered and logged in Kotlin (IosMealPlanDataSource).
    func observeEntries(
        householdId: String,
        fromDate: String,
        untilDate: String,
        onChange: @escaping ([IosMealPlanEntryDocument]) -> Void,
        onError: @escaping (BridgeError) -> Void
    ) -> IosListenerHandle {
        let fields = MealPlanFields.shared
        let registration = mealPlan(householdId)
            .whereField(fields.DATE, isGreaterThanOrEqualTo: fromDate)
            .whereField(fields.DATE, isLessThan: untilDate)
            .addSnapshotListener { snapshot, error in
                if let error = error {
                    onError(error.toBridgeError())
                } else if let snapshot = snapshot {
                    onChange(snapshot.documents.map { $0.toIosMealPlanEntryDocument() })
                }
            }
        return FirestoreListenerHandle(registration)
    }

    func addEntry(
        householdId: String,
        recipeId: String,
        date: String,
        position: Double,
        onComplete: @escaping (BridgeError?) -> Void
    ) {
        let fields = MealPlanFields.shared
        mealPlan(householdId).document().setData([
            fields.RECIPE_ID: recipeId,
            fields.DATE: date,
            fields.POSITION: position,
        ]) { error in
            onComplete(error?.toBridgeError())
        }
    }

    func moveEntry(
        householdId: String,
        entryId: String,
        date: String,
        position: Double,
        onComplete: @escaping (BridgeError?) -> Void
    ) {
        let fields = MealPlanFields.shared
        mealPlan(householdId).document(entryId).updateData([
            fields.DATE: date,
            fields.POSITION: position,
        ]) { error in
            onComplete(error?.toBridgeError())
        }
    }

    func deleteEntry(householdId: String, entryId: String, onComplete: @escaping (BridgeError?) -> Void) {
        mealPlan(householdId).document(entryId).delete { error in
            onComplete(error?.toBridgeError())
        }
    }

    func deleteEntriesBefore(householdId: String, date: String, onComplete: @escaping (BridgeError?) -> Void) {
        mealPlan(householdId)
            .whereField(MealPlanFields.shared.DATE, isLessThan: date)
            .getDocuments { snapshot, error in
                if let error = error {
                    onComplete(error.toBridgeError())
                    return
                }

                guard let documents = snapshot?.documents, !documents.isEmpty else {
                    onComplete(nil)
                    return
                }

                let batch = Firestore.firestore().batch()
                documents.forEach { batch.deleteDocument($0.reference) }
                batch.commit { error in
                    onComplete(error?.toBridgeError())
                }
            }
    }
}

extension QueryDocumentSnapshot {
    // Any number is a valid position (like Android's `as? Number`), so an integer written by another client still reads.
    // Firestore booleans also arrive as NSNumber (CFBoolean); Android's `as? Number` rejects them, so they are rejected here too.
    fileprivate func toIosMealPlanEntryDocument() -> IosMealPlanEntryDocument {
        let fields = MealPlanFields.shared
        let data = self.data()
        var position: Double?
        if let number = data[fields.POSITION] as? NSNumber, CFGetTypeID(number) != CFBooleanGetTypeID() {
            position = number.doubleValue
        }
        return IosMealPlanEntryDocument(
            id: documentID,
            recipeId: data[fields.RECIPE_ID] as? String,
            date: data[fields.DATE] as? String,
            position: position ?? 0,
            hasPosition: position != nil
        )
    }
}
