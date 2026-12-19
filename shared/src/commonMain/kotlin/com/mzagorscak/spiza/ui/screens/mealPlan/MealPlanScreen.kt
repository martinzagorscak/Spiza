package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.components.FallbackState
import com.mzagorscak.spiza.ui.components.LoadingIndicator
import com.mzagorscak.spiza.ui.components.LoadingIndicatorSize
import com.mzagorscak.spiza.ui.components.TopBar
import com.mzagorscak.spiza.ui.components.animatable.SettingsIconButton
import com.mzagorscak.spiza.ui.components.common.CTA
import com.mzagorscak.spiza.ui.model.PresentableMealPlanDay
import com.mzagorscak.spiza.ui.model.PresentableMealPlanWeek
import com.mzagorscak.spiza.ui.model.PresentablePlannedRecipe
import com.mzagorscak.spiza.ui.model.PresentableRecipe
import com.mzagorscak.spiza.ui.screens.common.MainBottomBar
import com.mzagorscak.spiza.ui.screens.common.MainTab
import com.mzagorscak.spiza.ui.theme.TheAppTheme
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.error_generic
import spiza.shared.generated.resources.meal_plan_already_planned
import spiza.shared.generated.resources.meal_plan_create_household
import spiza.shared.generated.resources.meal_plan_limit_reached
import spiza.shared.generated.resources.meal_plan_loading_error_description
import spiza.shared.generated.resources.meal_plan_loading_error_title
import spiza.shared.generated.resources.meal_plan_no_household_description
import spiza.shared.generated.resources.meal_plan_no_household_title
import spiza.shared.generated.resources.meal_plan_title
import spiza.shared.generated.resources.retry

private const val ERROR_LOTTIE_PATH = "files/lottie_error.json"

@Composable
fun MealPlanScreen(
    state: MealPlanState,
    mainTabs: List<MainTab>,
    callbacks: MealPlanScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage = when (val snackbar = state.snackbar) {
        is MealPlanState.Snackbar.LimitReached -> stringResource(Res.string.meal_plan_limit_reached, snackbar.limit)
        MealPlanState.Snackbar.AlreadyPlanned -> stringResource(Res.string.meal_plan_already_planned)
        MealPlanState.Snackbar.WriteFailed -> stringResource(Res.string.error_generic)
        null -> null
    }
    LaunchedEffect(state.snackbar) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            callbacks.onSnackbarShown()
        }
    }

    Scaffold(
        topBar = {
            TopBar(
                title = state.householdName ?: stringResource(Res.string.meal_plan_title),
                trailingContent = {
                    SettingsIconButton(
                        onClick = callbacks.onSettingsClick,
                        tintColor = MaterialTheme.colorScheme.onPrimary,
                    )
                },
            )
        },
        bottomBar = {
            MainBottomBar(
                tabs = mainTabs,
                selectedTab = MainTab.MealPlan,
                onTabClick = callbacks.onTabClick,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            when (val body = state.body) {
                MealPlanState.Body.Loading -> {
                    LoadingIndicator(
                        size = LoadingIndicatorSize.Large,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                MealPlanState.Body.Error -> {
                    FallbackState(
                        title = stringResource(Res.string.meal_plan_loading_error_title),
                        description = stringResource(Res.string.meal_plan_loading_error_description),
                        lottiePath = ERROR_LOTTIE_PATH,
                        cta = CTA(
                            label = stringResource(Res.string.retry),
                            onClick = callbacks.onRetryClick,
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                MealPlanState.Body.NoHousehold -> {
                    FallbackState(
                        title = stringResource(Res.string.meal_plan_no_household_title),
                        description = stringResource(Res.string.meal_plan_no_household_description),
                        cta = CTA(
                            label = stringResource(Res.string.meal_plan_create_household),
                            onClick = callbacks.onCreateHouseholdClick,
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                is MealPlanState.Body.Content -> {
                    MealPlanContent(
                        content = body,
                        callbacks = callbacks,
                    )
                }
            }
        }
    }

    state.picker?.let { picker ->
        MealPlanRecipePicker(
            picker = picker,
            onQueryChange = callbacks.onPickerQueryChange,
            onRecipeClick = callbacks.onPickerRecipeClick,
            onDismiss = callbacks.onPickerDismiss,
        )
    }
}

/**
 * [onDragStart] and [onWeekSwitch] carry no data: they are for haptic feedback. [onRecipeDropped] / [onEntryDropped] are called
 * when a dragged recipe is released over a day.
 */
data class MealPlanScreenCallbacks(
    val onSettingsClick: () -> Unit,
    val onTabClick: (MainTab) -> Unit,
    val onCreateHouseholdClick: () -> Unit,
    val onRetryClick: () -> Unit,
    val onGoToRecipesClick: () -> Unit,
    val onRecipeClick: (householdId: String, recipeId: String) -> Unit,
    val onWeekSwitch: () -> Unit,
    val onDragStart: () -> Unit,
    val onRecipeDropped: (recipeId: String, date: LocalDate) -> Unit,
    val onEntryDropped: (entryId: String, date: LocalDate) -> Unit,
    val onRemoveEntry: (entryId: String) -> Unit,
    val onAddClick: (date: LocalDate) -> Unit,
    val onPickerQueryChange: (String) -> Unit,
    val onPickerRecipeClick: (recipeId: String) -> Unit,
    val onPickerDismiss: () -> Unit,
    val onSnackbarShown: () -> Unit,
)

private val PreviewMonday = LocalDate(year = 2026, month = 12, day = 21)

private val PreviewRecipes =
    listOf(
        PresentableRecipe(id = "a", name = "Sarma", notePreview = null, link = null, category = RecipeCategory.Savory),
        PresentableRecipe(id = "b", name = "Palačinke", notePreview = null, link = null, category = RecipeCategory.Sweet),
        PresentableRecipe(id = "c", name = "Rižoto", notePreview = null, link = null, category = RecipeCategory.Savory),
    )

private fun previewWeek(
    start: LocalDate,
    isCurrentWeek: Boolean,
): PresentableMealPlanWeek =
    PresentableMealPlanWeek(
        start = start,
        end = start.plus(6, DateTimeUnit.DAY),
        isCurrentWeek = isCurrentWeek,
        days = List(7) { index ->
            val date = start.plus(index, DateTimeUnit.DAY)
            PresentableMealPlanDay(
                date = date,
                isToday = isCurrentWeek && index == 1,
                isPast = isCurrentWeek && index == 0,
                isFull = false,
                recipes = if (index % 2 == 0) {
                    emptyList()
                } else {
                    PreviewRecipes.take(index % 3 + 1).map {
                        PresentablePlannedRecipe(entryId = "$date-${it.id}", recipeId = it.id, name = it.name, category = it.category)
                    }
                },
            )
        },
    )

private val PreviewContentState =
    MealPlanState(
        householdName = "My Household",
        body = MealPlanState.Body.Content(
            householdId = "household",
            weeks = listOf(
                previewWeek(start = PreviewMonday, isCurrentWeek = true),
                previewWeek(start = PreviewMonday.plus(7, DateTimeUnit.DAY), isCurrentWeek = false),
            ),
            recipes = PreviewRecipes,
            maxRecipesPerDay = 5,
        ),
    )

private val PreviewCallbacks =
    MealPlanScreenCallbacks(
        onSettingsClick = {},
        onTabClick = {},
        onCreateHouseholdClick = {},
        onRetryClick = {},
        onGoToRecipesClick = {},
        onRecipeClick = { _, _ -> },
        onWeekSwitch = {},
        onDragStart = {},
        onRecipeDropped = { _, _ -> },
        onEntryDropped = { _, _ -> },
        onRemoveEntry = {},
        onAddClick = {},
        onPickerQueryChange = {},
        onPickerRecipeClick = {},
        onPickerDismiss = {},
        onSnackbarShown = {},
    )

@Preview
@Composable
private fun MealPlanScreenPreviewLightMode() {
    TheAppTheme {
        MealPlanScreen(
            state = PreviewContentState,
            mainTabs = MainTab.entries,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun MealPlanScreenPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        MealPlanScreen(
            state = PreviewContentState,
            mainTabs = MainTab.entries,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun MealPlanScreenNoRecipesPreview() {
    TheAppTheme {
        MealPlanScreen(
            state = PreviewContentState.copy(
                body = (PreviewContentState.body as MealPlanState.Body.Content).copy(recipes = emptyList()),
            ),
            mainTabs = MainTab.entries,
            callbacks = PreviewCallbacks,
        )
    }
}
