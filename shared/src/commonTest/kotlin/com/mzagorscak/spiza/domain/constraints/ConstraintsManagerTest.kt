package com.mzagorscak.spiza.domain.constraints

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import kotlin.test.Test

private const val HOUSEHOLDS_PER_USER_CONTRAINT: Int = 3
private const val ITEMS_PER_HOUSEHOLD_CONSTRAINT: Int = 100
private const val MEMBERS_PER_HOUSEHOLD_CONSTRAINT: Int = 10

// The recipe length limits of firestore.rules (`validRecipe`): the app must never accept more than the server.
private const val RULES_RECIPE_NAME_MAX_LENGTH: Int = 100
private const val RULES_RECIPE_LINK_MAX_LENGTH: Int = 2048
private const val RULES_RECIPE_NOTE_MAX_LENGTH: Int = 3000

class ConstraintsManagerTest {
    private val constraintsManager: ConstraintsManager = ConstraintsManagerImpl

    @Test
    fun canUserCreateOrJoinHousehold_isTrueOnlyBelowTheLimit() {
        assertThat(constraintsManager.canUserCreateOrJoinHousehold(HOUSEHOLDS_PER_USER_CONTRAINT - 1)).isTrue()
        assertThat(constraintsManager.canUserCreateOrJoinHousehold(HOUSEHOLDS_PER_USER_CONTRAINT)).isFalse()
        assertThat(constraintsManager.canUserCreateOrJoinHousehold(HOUSEHOLDS_PER_USER_CONTRAINT + 1)).isFalse()
    }

    @Test
    fun canAddItemToHousehold_isTrueOnlyBelowTheLimit() {
        assertThat(constraintsManager.canAddItemToHousehold(ITEMS_PER_HOUSEHOLD_CONSTRAINT - 1)).isTrue()
        assertThat(constraintsManager.canAddItemToHousehold(ITEMS_PER_HOUSEHOLD_CONSTRAINT)).isFalse()
        assertThat(constraintsManager.canAddItemToHousehold(ITEMS_PER_HOUSEHOLD_CONSTRAINT + 1)).isFalse()
    }

    @Test
    fun canAddMemberToHousehold_isTrueOnlyBelowTheLimit() {
        assertThat(constraintsManager.canAddMemberToHousehold(MEMBERS_PER_HOUSEHOLD_CONSTRAINT - 1)).isTrue()
        assertThat(constraintsManager.canAddMemberToHousehold(MEMBERS_PER_HOUSEHOLD_CONSTRAINT)).isFalse()
        assertThat(constraintsManager.canAddMemberToHousehold(MEMBERS_PER_HOUSEHOLD_CONSTRAINT + 1)).isFalse()
    }

    @Test
    fun canAddRecipeToHousehold_isTrueOnlyBelowMaxRecipesPerHousehold() {
        val limit = constraintsManager.maxRecipesPerHousehold

        assertThat(constraintsManager.canAddRecipeToHousehold(limit - 1)).isTrue()
        assertThat(constraintsManager.canAddRecipeToHousehold(limit)).isFalse()
        assertThat(constraintsManager.canAddRecipeToHousehold(limit + 1)).isFalse()
    }

    @Test
    fun canAddRecipeToMealPlanDay_isTrueOnlyBelowMaxRecipesPerMealPlanDay() {
        val limit = constraintsManager.maxRecipesPerMealPlanDay

        assertThat(constraintsManager.canAddRecipeToMealPlanDay(limit - 1)).isTrue()
        assertThat(constraintsManager.canAddRecipeToMealPlanDay(limit)).isFalse()
        assertThat(constraintsManager.canAddRecipeToMealPlanDay(limit + 1)).isFalse()
    }

    @Test
    fun recipeLengthLimits_matchFirestoreRules() {
        assertThat(constraintsManager.maxRecipeNameLength).isEqualTo(RULES_RECIPE_NAME_MAX_LENGTH)
        assertThat(constraintsManager.maxRecipeLinkLength).isEqualTo(RULES_RECIPE_LINK_MAX_LENGTH)
        assertThat(constraintsManager.maxRecipeNoteLength).isEqualTo(RULES_RECIPE_NOTE_MAX_LENGTH)
    }
}
