import FirebaseFirestore
import Foundation
import Shared

final class SwiftRecipeBridge: NSObject, IosRecipeBridge {
    private func recipes(_ householdId: String) -> CollectionReference {
        Firestore.firestore()
            .collection(HouseholdFields.shared.COLLECTION_HOUSEHOLDS)
            .document(householdId)
            .collection(RecipeFields.shared.RECIPES)
    }

    private func mealPlan(_ householdId: String) -> CollectionReference {
        Firestore.firestore()
            .collection(HouseholdFields.shared.COLLECTION_HOUSEHOLDS)
            .document(householdId)
            .collection(MealPlanFields.shared.MEAL_PLAN)
    }

    // Default source on purpose: online it reads the server, offline it falls back to the cache (including
    // pending local writes) instead of failing. Malformed documents are filtered and logged in Kotlin (IosRecipeDataSource).
    func getRecipes(householdId: String, onComplete: @escaping ([IosRecipeDocument], BridgeError?) -> Void) {
        recipes(householdId).getDocuments { snapshot, error in
            if let error = error {
                onComplete([], error.toBridgeError())
            } else {
                onComplete(snapshot?.documents.map { $0.toIosRecipeDocument() } ?? [], nil)
            }
        }
    }

    // Firestore generates the auto-id locally without I/O, so the id is known before the (possibly offline) write.
    // Kotlin's newRecipeId is exported as doNewRecipeId: Objective-C reserves the "new" prefix for ownership semantics.
    func doNewRecipeId(householdId: String) -> String {
        recipes(householdId).document().documentID
    }

    func addRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
        onComplete: @escaping (BridgeError?) -> Void
    ) {
        let fields = RecipeFields.shared
        recipes(householdId).document(recipeId).setData([
            fields.NAME: name,
            fields.LINK: link,
            fields.NOTE: note,
            fields.CATEGORY: category,
        ]) { error in
            onComplete(error?.toBridgeError())
        }
    }

    func updateRecipe(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: String,
        onComplete: @escaping (BridgeError?) -> Void
    ) {
        let fields = RecipeFields.shared
        recipes(householdId).document(recipeId).updateData([
            fields.NAME: name,
            fields.LINK: link,
            fields.NOTE: note,
            fields.CATEGORY: category,
        ]) { error in
            onComplete(error?.toBridgeError())
        }
    }

    // Same as FirestoreRecipeDataSource: the recipe's meal plan entries (on any date) go in the same batch, so the plan never
    // refers to a deleted recipe.
    func deleteRecipe(householdId: String, recipeId: String, onComplete: @escaping (BridgeError?) -> Void) {
        mealPlan(householdId)
            .whereField(MealPlanFields.shared.RECIPE_ID, isEqualTo: recipeId)
            .getDocuments { snapshot, error in
                if let error = error {
                    onComplete(error.toBridgeError())
                    return
                }

                let batch = Firestore.firestore().batch()
                snapshot?.documents.forEach { batch.deleteDocument($0.reference) }
                batch.deleteDocument(self.recipes(householdId).document(recipeId))
                batch.commit { error in
                    onComplete(error?.toBridgeError())
                }
            }
    }
}

extension QueryDocumentSnapshot {
    fileprivate func toIosRecipeDocument() -> IosRecipeDocument {
        let fields = RecipeFields.shared
        let data = self.data()
        return IosRecipeDocument(
            id: documentID,
            name: data[fields.NAME] as? String,
            link: data[fields.LINK] as? String,
            note: data[fields.NOTE] as? String,
            category: data[fields.CATEGORY] as? String
        )
    }
}
