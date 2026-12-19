package com.mzagorscak.spiza.domain.usecase

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl
import com.mzagorscak.spiza.domain.model.AddRecipeResult
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.model.RecipeDraft
import com.mzagorscak.spiza.domain.model.RecipeLimits
import com.mzagorscak.spiza.domain.model.RecipeValidationError
import com.mzagorscak.spiza.domain.model.RecipeValidationResult
import com.mzagorscak.spiza.domain.model.SaveRecipeResult
import com.mzagorscak.spiza.fakes.FakeConstraintsManager
import com.mzagorscak.spiza.fakes.FakeRecipeRepository
import com.mzagorscak.spiza.fakes.recipe
import kotlinx.coroutines.test.runTest
import kotlin.test.Test

// Distinct, small limits, so a limit passed to the wrong field changes the outcome.
private const val NAME_LIMIT = 3
private const val NOTE_LIMIT = 5
private const val LINK_LIMIT = 20

class RecipeUseCasesTest {
    private val repository = FakeRecipeRepository()
    private val validateRecipe = ValidateRecipeUseCaseImpl(constraintsManager = ConstraintsManagerImpl)
    private val getRecipes = GetRecipesUseCaseImpl(repository = repository)
    private val addRecipe = AddRecipeUseCaseImpl(repository = repository, validateRecipe = validateRecipe)
    private val updateRecipe = UpdateRecipeUseCaseImpl(repository = repository, validateRecipe = validateRecipe)

    private val validateWithSmallLimits =
        ValidateRecipeUseCaseImpl(
            constraintsManager =
                FakeConstraintsManager(
                    maxRecipeNameLength = NAME_LIMIT,
                    maxRecipeLinkLength = LINK_LIMIT,
                    maxRecipeNoteLength = NOTE_LIMIT,
                ),
        )

    // A link of exactly [length] characters.
    private fun link(length: Int) = "https://" + "a".repeat(length - "https://".length - ".hr".length) + ".hr"

    @Test
    fun getRecipes_returnsRecipesInAlphabeticalOrder() =
        runTest {
            repository.recipes +=
                listOf(recipe(id = "1", name = "Sarma"), recipe(id = "2", name = "čorba"), recipe(id = "3", name = "Burek"))

            assertThat(getRecipes("household-1").map { it.name }).containsExactly("Burek", "čorba", "Sarma")
        }

    @Test
    fun getRecipeLimits_returnsEachFieldsOwnLimit() {
        val getRecipeLimits =
            GetRecipeLimitsUseCaseImpl(
                constraintsManager =
                    FakeConstraintsManager(
                        maxRecipeNameLength = NAME_LIMIT,
                        maxRecipeLinkLength = LINK_LIMIT,
                        maxRecipeNoteLength = NOTE_LIMIT,
                    ),
            )

        assertThat(getRecipeLimits()).isEqualTo(
            RecipeLimits(maxNameLength = NAME_LIMIT, maxLinkLength = LINK_LIMIT, maxNoteLength = NOTE_LIMIT),
        )
    }

    @Test
    fun validateRecipe_acceptsEachFieldAtItsOwnLimit() {
        val result = validateWithSmallLimits(
            name = "a".repeat(NAME_LIMIT),
            link = link(LINK_LIMIT),
            note = "b".repeat(NOTE_LIMIT),
            category = RecipeCategory.Savory,
        )

        assertThat(result).isEqualTo(
            RecipeValidationResult.Valid(
                draft = RecipeDraft(
                    name = "a".repeat(NAME_LIMIT),
                    link = link(LINK_LIMIT),
                    note = "b".repeat(NOTE_LIMIT),
                    category = RecipeCategory.Savory,
                ),
            ),
        )
    }

    @Test
    fun validateRecipe_rejectsEachFieldOverItsOwnLimit() {
        val result = validateWithSmallLimits(
            name = "a".repeat(NAME_LIMIT + 1),
            link = link(LINK_LIMIT + 1),
            note = "b".repeat(
                NOTE_LIMIT + 1,
            ),
            category = RecipeCategory.Savory,
        )

        assertThat(result).isEqualTo(
            RecipeValidationResult.Invalid(
                errors = setOf(RecipeValidationError.NameTooLong, RecipeValidationError.LinkTooLong, RecipeValidationError.NoteTooLong),
            ),
        )
    }

    @Test
    fun addRecipe_addsTheValidatedDraftWithItsCategory_andReturnsItsId() =
        runTest {
            val result =
                addRecipe(
                    householdId = "household-1",
                    name = " Krempita ",
                    link = "kuhar.hr/krempita",
                    note = " ",
                    category = RecipeCategory.Sweet,
                )

            assertThat(result).isEqualTo(SaveRecipeResult.Saved(recipeId = "recipe-new-1"))
            assertThat(repository.addedDrafts).containsExactly(
                "household-1" to
                    RecipeDraft(name = "Krempita", link = "https://kuhar.hr/krempita", note = null, category = RecipeCategory.Sweet),
            )
        }

    @Test
    fun updateRecipe_updatesTheRecipeWithTheValidatedDraftAndItsCategory() =
        runTest {
            repository.recipes += recipe(id = "recipe-1", name = "Sarma")

            val result =
                updateRecipe(
                    householdId = "household-1",
                    recipeId = "recipe-1",
                    name = " Sarma ",
                    link = "",
                    note = " Kiselo zelje ",
                    category = RecipeCategory.Sweet,
                )

            assertThat(result).isEqualTo(SaveRecipeResult.Saved(recipeId = "recipe-1"))
            assertThat(repository.updatedRecipes).containsExactly(
                FakeRecipeRepository.UpdatedRecipe(
                    householdId = "household-1",
                    recipeId = "recipe-1",
                    draft = RecipeDraft(name = "Sarma", link = null, note = "Kiselo zelje", category = RecipeCategory.Sweet),
                ),
            )
        }

    // region Error handling

    @Test
    fun addRecipe_returnsErrorsWithoutWriting_whenInputIsInvalid() =
        runTest {
            val result = addRecipe(householdId = "household-1", name = " ", link = "", note = "", category = RecipeCategory.Savory)

            assertThat(result).isEqualTo(
                SaveRecipeResult.Invalid(errors = setOf(RecipeValidationError.NameBlank, RecipeValidationError.LinkOrNoteRequired)),
            )
            assertThat(repository.addedDrafts).isEmpty()
        }

    @Test
    fun addRecipe_returnsLimitReached_whenRepositoryReportsTheLimit() =
        runTest {
            repository.addResult = AddRecipeResult.LimitReached(limit = 7)

            val result = addRecipe(householdId = "household-1", name = "Sarma", link = "", note = "Note", category = RecipeCategory.Savory)

            assertThat(result).isEqualTo(SaveRecipeResult.LimitReached(limit = 7))
        }

    @Test
    fun addRecipe_returnsNotSignedIn_whenRepositoryReportsNotSignedIn() =
        runTest {
            repository.addResult = AddRecipeResult.NotSignedIn

            val result = addRecipe(householdId = "household-1", name = "Sarma", link = "", note = "Note", category = RecipeCategory.Savory)

            assertThat(result).isEqualTo(SaveRecipeResult.NotSignedIn)
        }

    @Test
    fun updateRecipe_returnsErrorsWithoutWriting_whenInputIsInvalid() =
        runTest {
            repository.recipes += recipe(id = "recipe-1")

            val result =
                updateRecipe(
                    householdId = "household-1",
                    recipeId = "recipe-1",
                    name = "Sarma",
                    link = "not a link",
                    note = "",
                    category = RecipeCategory.Savory,
                )

            assertThat(result).isEqualTo(SaveRecipeResult.Invalid(errors = setOf(RecipeValidationError.LinkInvalid)))
            assertThat(repository.updatedRecipes).isEmpty()
        }

    @Test
    fun updateRecipe_returnsNotFound_whenRecipeWasDeletedMeanwhile() =
        runTest {
            val result =
                updateRecipe(
                    householdId = "household-1",
                    recipeId = "recipe-1",
                    name = "Sarma",
                    link = "",
                    note = "Note",
                    category = RecipeCategory.Savory,
                )

            assertThat(result).isEqualTo(SaveRecipeResult.NotFound)
        }

    // endregion
}
