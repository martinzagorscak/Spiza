package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.components.Button
import com.mzagorscak.spiza.ui.components.ButtonAppearance
import com.mzagorscak.spiza.ui.components.ButtonSize
import com.mzagorscak.spiza.ui.components.ButtonVariant
import com.mzagorscak.spiza.ui.model.PresentableRecipe
import com.mzagorscak.spiza.ui.screens.recipes.containerColor
import com.mzagorscak.spiza.ui.screens.recipes.contentColor
import com.mzagorscak.spiza.ui.screens.recipes.icon
import com.mzagorscak.spiza.ui.screens.recipes.label
import com.mzagorscak.spiza.ui.theme.TheAppTheme
import com.mzagorscak.spiza.ui.theme.padding200
import com.mzagorscak.spiza.ui.theme.padding300
import com.mzagorscak.spiza.ui.theme.padding400
import com.mzagorscak.spiza.ui.theme.roundedShape300
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.meal_plan_go_to_recipes
import spiza.shared.generated.resources.meal_plan_tray_empty
import spiza.shared.generated.resources.meal_plan_tray_hint

private const val NAME_MAX_LINES = 2
private const val DRAGGED_SOURCE_ALPHA = 0.35f

private val TrayCardWidth = 136.dp
private val TrayCardHeight = 64.dp
private val TrayIconSize = 20.dp
private val TrayElevation = 6.dp
private val TrayShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

/**
 * The household's recipes in a horizontal carousel at the bottom of the plan: long-press one and drag it onto a day.
 * Without recipes it points to the recipes tab instead.
 */
@Composable
internal fun MealPlanRecipeTray(
    recipes: List<PresentableRecipe>,
    dragState: MealPlanDragState,
    onDragStart: () -> Unit,
    onDrop: (MealPlanDragItem, LocalDate) -> Unit,
    onGoToRecipesClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = TrayShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = TrayElevation,
        modifier = modifier.fillMaxWidth(),
    ) {
        if (recipes.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(padding300),
                modifier = Modifier.padding(horizontal = padding400, vertical = padding300),
            ) {
                Text(
                    text = stringResource(Res.string.meal_plan_tray_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    label = stringResource(Res.string.meal_plan_go_to_recipes),
                    onClick = onGoToRecipesClick,
                    appearance = ButtonAppearance(variant = ButtonVariant.Primary, size = ButtonSize.Small),
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(padding200),
                modifier = Modifier.padding(vertical = padding300),
            ) {
                Text(
                    text = stringResource(Res.string.meal_plan_tray_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = padding400),
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(padding200),
                    contentPadding = PaddingValues(horizontal = padding400),
                    // While a recipe is dragged, the finger must not scroll the carousel.
                    userScrollEnabled = dragState.isDragging.not(),
                ) {
                    items(items = recipes, key = PresentableRecipe::id) { recipe ->
                        val isDragged = (dragState.item as? MealPlanDragItem.Recipe)?.recipeId == recipe.id
                        MealPlanDragSource(
                            item = MealPlanDragItem.Recipe(recipeId = recipe.id, name = recipe.name, category = recipe.category),
                            dragState = dragState,
                            onDragStart = onDragStart,
                            onDrop = onDrop,
                            modifier = Modifier.animateItem(),
                        ) {
                            TrayRecipeCard(
                                recipe = recipe,
                                modifier = Modifier.alpha(if (isDragged) DRAGGED_SOURCE_ALPHA else 1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrayRecipeCard(
    recipe: PresentableRecipe,
    modifier: Modifier = Modifier,
) {
    val contentColor = recipe.category.contentColor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(padding200),
        modifier = modifier
            .width(TrayCardWidth)
            .height(TrayCardHeight)
            .clip(roundedShape300)
            .background(recipe.category.containerColor)
            .padding(horizontal = padding300),
    ) {
        Icon(
            painter = painterResource(recipe.category.icon),
            contentDescription = stringResource(recipe.category.label),
            tint = contentColor,
            modifier = Modifier.size(TrayIconSize),
        )
        Text(
            text = recipe.name,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            overflow = TextOverflow.Ellipsis,
            maxLines = NAME_MAX_LINES,
        )
    }
}

private val PreviewRecipes =
    listOf(
        PresentableRecipe(id = "1", name = "Sarma", notePreview = null, link = null, category = RecipeCategory.Savory),
        PresentableRecipe(id = "2", name = "Palačinke s čokoladom", notePreview = null, link = null, category = RecipeCategory.Sweet),
        PresentableRecipe(id = "3", name = "Rižoto", notePreview = null, link = null, category = RecipeCategory.Savory),
    )

@Composable
private fun TrayPreview() {
    Column(verticalArrangement = Arrangement.spacedBy(padding400)) {
        MealPlanRecipeTray(
            recipes = PreviewRecipes,
            dragState = MealPlanDragState(),
            onDragStart = {},
            onDrop = { _, _ -> },
            onGoToRecipesClick = {},
        )
        MealPlanRecipeTray(
            recipes = emptyList(),
            dragState = MealPlanDragState(),
            onDragStart = {},
            onDrop = { _, _ -> },
            onGoToRecipesClick = {},
        )
    }
}

@Preview
@Composable
private fun MealPlanRecipeTrayPreviewLightMode() {
    TheAppTheme {
        TrayPreview()
    }
}

@Preview
@Composable
private fun MealPlanRecipeTrayPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        TrayPreview()
    }
}
