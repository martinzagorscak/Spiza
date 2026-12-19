package com.mzagorscak.spiza.domain.model

// The first recipe of an empty day; later ones go after the last.
private const val FIRST_POSITION = 1.0
private const val POSITION_STEP = 1.0

/** Builds the [MealPlan] shown to the user from the raw plan entries and the household's recipes. */
object MealPlanJoining {
    /**
     * Groups [entries] by day into the weeks of [period], each day ordered by position (then id, so the order is stable).
     * Entries outside [period] are ignored. Entries whose recipe is not in [recipes] are not shown, but kept in
     * [PlannedDay.entries] and reported in [MealPlan.unknownRecipeIds]. [recipes] must already be in the order the plan offers
     * them (alphabetical).
     */
    fun join(
        period: MealPlanPeriod,
        entries: List<MealPlanEntry>,
        recipes: List<Recipe>,
    ): MealPlan {
        val recipesById = recipes.associateBy { it.id }
        val shownEntries = entries.filter { it.date >= period.start && it.date < period.end }
        val entriesByDate =
            shownEntries
                .sortedWith(compareBy<MealPlanEntry> { it.position }.thenBy { it.id })
                .groupBy { it.date }
        val weeks =
            period.weekStarts.map { weekStart ->
                MealPlanWeek(
                    days = MealPlanCalendar.weekDates(weekStart).map { date ->
                        val dayEntries = entriesByDate[date].orEmpty()
                        PlannedDay(
                            date = date,
                            recipes = dayEntries.mapNotNull { entry ->
                                recipesById[entry.recipeId]?.let { recipe ->
                                    PlannedRecipe(entryId = entry.id, recipe = recipe, position = entry.position)
                                }
                            },
                            entries = dayEntries,
                        )
                    },
                )
            }
        return MealPlan(
            period = period,
            weeks = weeks,
            recipes = recipes,
            unknownRecipeIds = unknownRecipeIds(entries = shownEntries, recipes = recipes),
        )
    }

    /** Recipe ids that [entries] refer to but [recipes] do not contain. */
    fun unknownRecipeIds(
        entries: List<MealPlanEntry>,
        recipes: List<Recipe>,
    ): Set<String> {
        val knownIds = recipes.mapTo(HashSet()) { it.id }
        return entries.mapNotNullTo(LinkedHashSet()) { entry -> entry.recipeId.takeIf { it !in knownIds } }
    }

    /** The position that puts a recipe after every entry of [day], hidden ones included. */
    fun appendPosition(day: PlannedDay): Double = day.entries.maxOfOrNull { it.position }?.plus(POSITION_STEP) ?: FIRST_POSITION
}
