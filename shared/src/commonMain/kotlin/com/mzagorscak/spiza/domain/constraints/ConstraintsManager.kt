package com.mzagorscak.spiza.domain.constraints

interface ConstraintsManager {
    fun canUserCreateOrJoinHousehold(householdCount: Int): Boolean

    /** The number of households [canUserCreateOrJoinHousehold] allows, shown to the user when the limit blocks an action. */
    val maxHouseholdsPerUser: Int

    fun canAddItemToHousehold(itemCount: Int): Boolean

    fun canAddMemberToHousehold(memberCount: Int): Boolean

    /** Enforced atomically by the repository write, so it is a number rather than a `can…` check. */
    val maxLoyaltyCardShortcuts: Int

    fun canAddRecipeToHousehold(recipeCount: Int): Boolean

    /** The number of recipes [canAddRecipeToHousehold] allows, shown to the user when the limit blocks an action. */
    val maxRecipesPerHousehold: Int

    /** Counted after trimming. */
    val maxRecipeNameLength: Int

    /** Counted after normalization (a missing scheme is prepended before counting). */
    val maxRecipeLinkLength: Int

    /** Counted after trimming. */
    val maxRecipeNoteLength: Int

    fun canAddRecipeToMealPlanDay(recipeCount: Int): Boolean

    /** The number of recipes [canAddRecipeToMealPlanDay] allows on one day, shown to the user when the limit blocks an action. */
    val maxRecipesPerMealPlanDay: Int
}

internal object ConstraintsManagerImpl : ConstraintsManager {
    private const val HOUSEHOLDS_PER_USER_CONTRAINT: Int = 3
    private const val ITEMS_PER_HOUSEHOLD_CONSTRAINT: Int = 100
    private const val MEMBERS_PER_HOUSEHOLD_CONSTRAINT: Int = 10

    // Launchers show only ~4 shortcuts per app, so a small limit keeps every pinned card visible.
    private const val LOYALTY_CARD_SHORTCUTS_CONSTRAINT: Int = 3

    // The recipe limits mirror firestore.rules, so a draft that passes here is never rejected by the server.
    // 100 recipes keep one household (100 items + 100 recipes + the household itself) within a single 500-write batch
    // when a household or an account is deleted.
    private const val RECIPES_PER_HOUSEHOLD_CONSTRAINT: Int = 100
    private const val RECIPE_NAME_MAX_LENGTH: Int = 100
    private const val RECIPE_LINK_MAX_LENGTH: Int = 2048
    private const val RECIPE_NOTE_MAX_LENGTH: Int = 3000

    // The plan keeps three weeks (one past week of slack + the two shown), so at most 105 entries: a household (100 items +
    // 100 recipes + 105 entries + itself = 306) still fits in a single 500-write batch when it or its owner's account is deleted.
    private const val RECIPES_PER_MEAL_PLAN_DAY_CONSTRAINT: Int = 5

    override fun canUserCreateOrJoinHousehold(householdCount: Int): Boolean = householdCount < HOUSEHOLDS_PER_USER_CONTRAINT

    override val maxHouseholdsPerUser: Int = HOUSEHOLDS_PER_USER_CONTRAINT

    override fun canAddItemToHousehold(itemCount: Int): Boolean = itemCount < ITEMS_PER_HOUSEHOLD_CONSTRAINT

    override fun canAddMemberToHousehold(memberCount: Int): Boolean = memberCount < MEMBERS_PER_HOUSEHOLD_CONSTRAINT

    override val maxLoyaltyCardShortcuts: Int = LOYALTY_CARD_SHORTCUTS_CONSTRAINT

    override fun canAddRecipeToHousehold(recipeCount: Int): Boolean = recipeCount < RECIPES_PER_HOUSEHOLD_CONSTRAINT

    override val maxRecipesPerHousehold: Int = RECIPES_PER_HOUSEHOLD_CONSTRAINT

    override val maxRecipeNameLength: Int = RECIPE_NAME_MAX_LENGTH

    override val maxRecipeLinkLength: Int = RECIPE_LINK_MAX_LENGTH

    override val maxRecipeNoteLength: Int = RECIPE_NOTE_MAX_LENGTH

    override fun canAddRecipeToMealPlanDay(recipeCount: Int): Boolean = recipeCount < RECIPES_PER_MEAL_PLAN_DAY_CONSTRAINT

    override val maxRecipesPerMealPlanDay: Int = RECIPES_PER_MEAL_PLAN_DAY_CONSTRAINT
}
