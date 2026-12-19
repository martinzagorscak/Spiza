package com.mzagorscak.spiza.domain.usecase

import com.mzagorscak.spiza.domain.constraints.ConstraintsManager
import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.model.RecipeFilter
import com.mzagorscak.spiza.domain.model.RecipeFiltering
import com.mzagorscak.spiza.domain.model.RecipeLimits
import com.mzagorscak.spiza.domain.model.RecipeOrdering
import com.mzagorscak.spiza.domain.model.RecipeValidation
import com.mzagorscak.spiza.domain.model.RecipeValidationResult
import com.mzagorscak.spiza.domain.model.SaveRecipeResult
import com.mzagorscak.spiza.domain.model.UpdateRecipeResult
import com.mzagorscak.spiza.domain.repository.RecipeRepository

/** Recipes of the household, in alphabetical order. */
interface GetRecipesUseCase {
    suspend operator fun invoke(householdId: String): List<Recipe>
}

class GetRecipesUseCaseImpl(
    private val repository: RecipeRepository,
) : GetRecipesUseCase {
    override suspend operator fun invoke(householdId: String): List<Recipe> = RecipeOrdering.sort(repository.getRecipes(householdId))
}

/** The [recipes] that match [filter], in their original order (so the alphabetical order of [GetRecipesUseCase] is kept). */
interface FilterRecipesUseCase {
    operator fun invoke(
        recipes: List<Recipe>,
        filter: RecipeFilter,
    ): List<Recipe>
}

class FilterRecipesUseCaseImpl : FilterRecipesUseCase {
    override operator fun invoke(
        recipes: List<Recipe>,
        filter: RecipeFilter,
    ): List<Recipe> = RecipeFiltering.filter(recipes = recipes, filter = filter)
}

/** Null when the recipe no longer exists. */
interface GetRecipeUseCase {
    suspend operator fun invoke(
        householdId: String,
        recipeId: String,
    ): Recipe?
}

class GetRecipeUseCaseImpl(
    private val repository: RecipeRepository,
) : GetRecipeUseCase {
    override suspend operator fun invoke(
        householdId: String,
        recipeId: String,
    ): Recipe? = repository.getRecipe(householdId = householdId, recipeId = recipeId)
}

interface GetRecipeLimitsUseCase {
    operator fun invoke(): RecipeLimits
}

class GetRecipeLimitsUseCaseImpl(
    private val constraintsManager: ConstraintsManager,
) : GetRecipeLimitsUseCase {
    override operator fun invoke(): RecipeLimits =
        RecipeLimits(
            maxNameLength = constraintsManager.maxRecipeNameLength,
            maxLinkLength = constraintsManager.maxRecipeLinkLength,
            maxNoteLength = constraintsManager.maxRecipeNoteLength,
        )
}

/** Validates raw editor input (also live, while typing); [link] and [note] may be blank. */
interface ValidateRecipeUseCase {
    operator fun invoke(
        name: String,
        link: String,
        note: String,
        category: RecipeCategory,
    ): RecipeValidationResult
}

class ValidateRecipeUseCaseImpl(
    private val constraintsManager: ConstraintsManager,
) : ValidateRecipeUseCase {
    override operator fun invoke(
        name: String,
        link: String,
        note: String,
        category: RecipeCategory,
    ): RecipeValidationResult =
        RecipeValidation.validate(
            name = name,
            link = link,
            note = note,
            category = category,
            maxNameLength = constraintsManager.maxRecipeNameLength,
            maxLinkLength = constraintsManager.maxRecipeLinkLength,
            maxNoteLength = constraintsManager.maxRecipeNoteLength,
        )
}

/** Whether the editor input has a name and a link or note, so saving can be offered; [ValidateRecipeUseCase] still runs on save. */
interface CanSaveRecipeUseCase {
    operator fun invoke(
        name: String,
        link: String,
        note: String,
    ): Boolean
}

class CanSaveRecipeUseCaseImpl : CanSaveRecipeUseCase {
    override operator fun invoke(
        name: String,
        link: String,
        note: String,
    ): Boolean = RecipeValidation.hasRequiredFields(name = name, link = link, note = note)
}

/** Validates raw input and adds the recipe; expected outcomes are results, a failed write throws. */
interface AddRecipeUseCase {
    suspend operator fun invoke(
        householdId: String,
        name: String,
        link: String,
        note: String,
        category: RecipeCategory,
    ): SaveRecipeResult
}

class AddRecipeUseCaseImpl(
    private val repository: RecipeRepository,
    private val validateRecipe: ValidateRecipeUseCase,
) : AddRecipeUseCase {
    override suspend operator fun invoke(
        householdId: String,
        name: String,
        link: String,
        note: String,
        category: RecipeCategory,
    ): SaveRecipeResult =
        when (val validation = validateRecipe(name = name, link = link, note = note, category = category)) {
            is RecipeValidationResult.Invalid -> SaveRecipeResult.Invalid(errors = validation.errors)
            is RecipeValidationResult.Valid ->
                when (val result = repository.addRecipe(householdId = householdId, draft = validation.draft)) {
                    is AddRecipeResult.Added -> SaveRecipeResult.Saved(recipeId = result.recipeId)
                    is AddRecipeResult.LimitReached -> SaveRecipeResult.LimitReached(limit = result.limit)
                    AddRecipeResult.NotSignedIn -> SaveRecipeResult.NotSignedIn
                }
        }
}

/** Validates raw input and updates the recipe; returns [SaveRecipeResult.Saved], [SaveRecipeResult.Invalid] or [SaveRecipeResult.NotFound]. */
interface UpdateRecipeUseCase {
    suspend operator fun invoke(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: RecipeCategory,
    ): SaveRecipeResult
}

class UpdateRecipeUseCaseImpl(
    private val repository: RecipeRepository,
    private val validateRecipe: ValidateRecipeUseCase,
) : UpdateRecipeUseCase {
    override suspend operator fun invoke(
        householdId: String,
        recipeId: String,
        name: String,
        link: String,
        note: String,
        category: RecipeCategory,
    ): SaveRecipeResult =
        when (val validation = validateRecipe(name = name, link = link, note = note, category = category)) {
            is RecipeValidationResult.Invalid -> SaveRecipeResult.Invalid(errors = validation.errors)
            is RecipeValidationResult.Valid ->
                when (repository.updateRecipe(householdId = householdId, recipeId = recipeId, draft = validation.draft)) {
                    UpdateRecipeResult.Updated -> SaveRecipeResult.Saved(recipeId = recipeId)
                    UpdateRecipeResult.NotFound -> SaveRecipeResult.NotFound
                }
        }
}

interface DeleteRecipeUseCase {
    suspend operator fun invoke(
        householdId: String,
        recipeId: String,
    )
}

class DeleteRecipeUseCaseImpl(
    private val repository: RecipeRepository,
) : DeleteRecipeUseCase {
    override suspend operator fun invoke(
        householdId: String,
        recipeId: String,
    ) = repository.deleteRecipe(householdId = householdId, recipeId = recipeId)
}
