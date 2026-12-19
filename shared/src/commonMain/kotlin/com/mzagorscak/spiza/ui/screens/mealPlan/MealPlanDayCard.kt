package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.components.IconButton
import com.mzagorscak.spiza.ui.components.IconButtonAppearance
import com.mzagorscak.spiza.ui.components.IconButtonSize
import com.mzagorscak.spiza.ui.components.IconButtonVariant
import com.mzagorscak.spiza.ui.model.PresentableMealPlanDay
import com.mzagorscak.spiza.ui.model.PresentablePlannedRecipe
import com.mzagorscak.spiza.ui.screens.recipes.containerColor
import com.mzagorscak.spiza.ui.screens.recipes.contentColor
import com.mzagorscak.spiza.ui.screens.recipes.icon
import com.mzagorscak.spiza.ui.screens.recipes.label
import com.mzagorscak.spiza.ui.theme.TheAppTheme
import com.mzagorscak.spiza.ui.theme.padding050
import com.mzagorscak.spiza.ui.theme.padding200
import com.mzagorscak.spiza.ui.theme.padding300
import com.mzagorscak.spiza.ui.theme.padding400
import com.mzagorscak.spiza.ui.theme.roundedShape300
import com.mzagorscak.spiza.ui.theme.roundedShape400
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.ic_close
import spiza.shared.generated.resources.ic_plus
import spiza.shared.generated.resources.meal_plan_add_to_day
import spiza.shared.generated.resources.meal_plan_day_count
import spiza.shared.generated.resources.meal_plan_day_drop_hint
import spiza.shared.generated.resources.meal_plan_day_empty_past
import spiza.shared.generated.resources.meal_plan_remove_recipe
import spiza.shared.generated.resources.meal_plan_today

private const val SINGLE_LINE_COUNT = 1
private const val PAST_DAY_ALPHA = 0.6f
private const val DRAGGED_SOURCE_ALPHA = 0.35f
private const val HOVER_SCALE = 1.02f
private const val HOVER_TINT_ALPHA = 0.1f
private const val PLACEHOLDER_ACTIVE_ALPHA = 0.9f
private const val PLACEHOLDER_IDLE_ALPHA = 0.5f

private val HighlightBorderWidth = 2.dp
private val IdleBorderWidth = 1.dp
private val DashLength = 6.dp
private val ChipIconSize = 16.dp
private val ChipMaxWidth = 220.dp

// The height of the chip with its remove button, so chips of past days (without it) line up with the others.
private val ChipMinHeight = 32.dp
private val PlaceholderMinHeight = 48.dp

/**
 * One day of the plan: weekday and date, its planned recipes as chips, and a dashed drop zone when it is empty. Highlights as
 * a drop target while a recipe is dragged over it: primary when it takes the recipe, error when it would not.
 * A past day is read-only: dimmed, no add button, chips can only be opened (no remove, no drag), and it is never a drop target.
 */
@Composable
internal fun MealPlanDayCard(
    day: PresentableMealPlanDay,
    maxRecipes: Int,
    dragState: MealPlanDragState,
    onRecipeClick: (recipeId: String) -> Unit,
    onRemoveEntry: (entryId: String) -> Unit,
    onAddClick: (LocalDate) -> Unit,
    onDragStart: () -> Unit,
    onDrop: (MealPlanDragItem, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val draggedItem = dragState.item
    val isHovered = draggedItem != null && dragState.hoveredDate == day.date && day.isPast.not()
    val acceptsDrop = draggedItem?.canDropOn(day) == true
    val colors = MaterialTheme.colorScheme
    val accentColor = if (isHovered && acceptsDrop.not()) colors.error else colors.primary
    val borderColor by animateColorAsState(
        targetValue = when {
            isHovered -> accentColor
            day.isToday -> colors.primary
            else -> colors.outlineVariant
        },
        label = "dayBorderColor",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isHovered || day.isToday) HighlightBorderWidth else IdleBorderWidth,
        label = "dayBorderWidth",
    )
    val tint by animateColorAsState(
        targetValue = if (isHovered) accentColor.copy(alpha = HOVER_TINT_ALPHA) else Color.Transparent,
        label = "dayTint",
    )
    val scale by animateFloatAsState(targetValue = if (isHovered && acceptsDrop) HOVER_SCALE else 1f, label = "dayScale")

    DisposableEffect(day.date, day.isPast, dragState) {
        // A day that turns past at midnight stops being a drop target at once, without waiting for the next layout.
        if (day.isPast) dragState.setDayCoordinates(date = day.date, coordinates = null)
        onDispose { dragState.setDayCoordinates(date = day.date, coordinates = null) }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(padding200),
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { if (day.isPast.not()) dragState.setDayCoordinates(date = day.date, coordinates = it) }
            .scale(scale)
            .clip(roundedShape400)
            .background(colors.surface)
            .background(tint)
            .border(width = borderWidth, color = borderColor, shape = roundedShape400)
            .padding(start = padding400, end = padding200, top = padding200, bottom = padding300)
            .animateContentSize(),
    ) {
        DayHeader(day = day, maxRecipes = maxRecipes, onAddClick = onAddClick)
        if (day.recipes.isEmpty() && day.isPast) {
            Text(
                text = stringResource(Res.string.meal_plan_day_empty_past),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.alpha(PAST_DAY_ALPHA),
            )
        } else if (day.recipes.isEmpty()) {
            DropPlaceholder(
                text = stringResource(Res.string.meal_plan_day_drop_hint),
                isActive = draggedItem != null,
                color = if (isHovered) accentColor else colors.onSurfaceVariant,
                modifier = Modifier.padding(end = padding200),
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(padding200),
                verticalArrangement = Arrangement.spacedBy(padding200),
                modifier = Modifier.padding(end = padding200),
            ) {
                day.recipes.forEach { recipe ->
                    key(recipe.entryId) {
                        if (day.isPast) {
                            PlannedRecipeChip(
                                recipe = recipe,
                                onClick = { if (dragState.isDragging.not()) onRecipeClick(recipe.recipeId) },
                                onRemoveClick = null,
                            )
                        } else {
                            val isDraggedSource = (draggedItem as? MealPlanDragItem.Entry)?.entryId == recipe.entryId
                            val item = MealPlanDragItem.Entry(
                                entryId = recipe.entryId,
                                fromDate = day.date,
                                recipeId = recipe.recipeId,
                                name = recipe.name,
                                category = recipe.category,
                            )
                            MealPlanDragSource(
                                item = item,
                                dragState = dragState,
                                onDragStart = onDragStart,
                                onDrop = onDrop,
                            ) {
                                // A long press that is released without moving still ends as a click on the chip, delivered
                                // before the drag ends: while a drag is active, the click is not the user's intent.
                                PlannedRecipeChip(
                                    recipe = recipe,
                                    onClick = { if (dragState.isDragging.not()) onRecipeClick(recipe.recipeId) },
                                    onRemoveClick = { if (dragState.isDragging.not()) onRemoveEntry(recipe.entryId) },
                                    modifier = Modifier.alpha(if (isDraggedSource) DRAGGED_SOURCE_ALPHA else 1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeader(
    day: PresentableMealPlanDay,
    maxRecipes: Int,
    onAddClick: (LocalDate) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(padding200),
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (day.isPast) PAST_DAY_ALPHA else 1f),
    ) {
        Column(modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { heading() }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(padding200),
            ) {
                Text(
                    text = stringResource(day.date.dayOfWeek.label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (day.isToday) colors.primary else colors.onSurface,
                )
                if (day.isToday) TodayBadge()
            }
            Text(
                text = day.date.shortDateLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        if (day.recipes.isNotEmpty()) {
            Text(
                text = stringResource(Res.string.meal_plan_day_count, day.recipes.size, maxRecipes),
                style = MaterialTheme.typography.labelMedium,
                color = if (day.isFull) colors.primary else colors.onSurfaceVariant,
            )
        }
        if (day.isPast.not()) {
            val addDescription = stringResource(Res.string.meal_plan_add_to_day, day.date.dayLabel())
            IconButton(
                resource = Res.drawable.ic_plus,
                onClick = { onAddClick(day.date) },
                isEnabled = day.isFull.not(),
                appearance = IconButtonAppearance(
                    variant = IconButtonVariant.IconBased,
                    size = IconButtonSize.Medium,
                    tintColor = if (day.isFull) colors.onSurfaceVariant.copy(alpha = PAST_DAY_ALPHA) else colors.primary,
                ),
                modifier = Modifier.semantics { contentDescription = addDescription },
            )
        }
    }
}

@Composable
private fun TodayBadge() {
    Text(
        text = stringResource(Res.string.meal_plan_today),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = padding200, vertical = padding050),
    )
}

@Composable
private fun DropPlaceholder(
    text: String,
    isActive: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (isActive) PLACEHOLDER_ACTIVE_ALPHA else PLACEHOLDER_IDLE_ALPHA,
        label = "placeholderAlpha",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = PlaceholderMinHeight)
            .drawBehind {
                val dash = DashLength.toPx()
                drawRoundRect(
                    color = color.copy(alpha = alpha),
                    cornerRadius = CornerRadius(padding300.toPx()),
                    style = Stroke(width = IdleBorderWidth.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))),
                )
            }.padding(padding200),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = color.copy(alpha = alpha),
        )
    }
}

/**
 * A planned recipe: tap opens it, the x removes it from the day, a long press drags it to another day.
 * Without [onRemoveClick] (a past, read-only day) there is no x.
 */
@Composable
internal fun PlannedRecipeChip(
    recipe: PresentablePlannedRecipe,
    onClick: () -> Unit,
    onRemoveClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val contentColor = recipe.category.contentColor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .widthIn(max = ChipMaxWidth)
            .clip(roundedShape300)
            .background(recipe.category.containerColor)
            .clickable(onClick = onClick)
            .padding(start = padding300, end = if (onRemoveClick == null) padding300 else 0.dp)
            .heightIn(min = ChipMinHeight),
    ) {
        Icon(
            painter = painterResource(recipe.category.icon),
            contentDescription = stringResource(recipe.category.label),
            tint = contentColor,
            modifier = Modifier.size(ChipIconSize),
        )
        Text(
            text = recipe.name,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            overflow = TextOverflow.Ellipsis,
            maxLines = SINGLE_LINE_COUNT,
            modifier = Modifier.padding(start = padding200).weight(1f, fill = false),
        )
        onRemoveClick?.let {
            val removeDescription = stringResource(Res.string.meal_plan_remove_recipe, recipe.name)
            IconButton(
                resource = Res.drawable.ic_close,
                onClick = it,
                appearance = IconButtonAppearance(
                    variant = IconButtonVariant.IconBased,
                    size = IconButtonSize.Small,
                    tintColor = contentColor,
                ),
                modifier = Modifier.semantics { contentDescription = removeDescription },
            )
        }
    }
}

/** The chip under the finger while a recipe is dragged. */
@Composable
internal fun DraggedRecipeChip(
    item: MealPlanDragItem,
    modifier: Modifier = Modifier,
) {
    val contentColor = item.category.contentColor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(padding200),
        modifier = modifier
            .widthIn(max = ChipMaxWidth)
            .clip(roundedShape300)
            .background(item.category.containerColor)
            .padding(horizontal = padding300, vertical = padding200),
    ) {
        Icon(
            painter = painterResource(item.category.icon),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(ChipIconSize),
        )
        Text(
            text = item.name,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            overflow = TextOverflow.Ellipsis,
            maxLines = SINGLE_LINE_COUNT,
        )
    }
}

private val PreviewDay =
    PresentableMealPlanDay(
        date = LocalDate(year = 2026, month = 12, day = 22),
        isToday = true,
        isPast = false,
        isFull = false,
        recipes = listOf(
            PresentablePlannedRecipe(entryId = "1", recipeId = "a", name = "Sarma", category = RecipeCategory.Savory),
            PresentablePlannedRecipe(entryId = "2", recipeId = "b", name = "Palačinke", category = RecipeCategory.Sweet),
        ),
    )

@Composable
private fun DayCardsPreview() {
    Column(
        verticalArrangement = Arrangement.spacedBy(padding200),
        modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(padding400),
    ) {
        listOf(PreviewDay, PreviewDay.copy(date = LocalDate(2026, 12, 23), isToday = false, recipes = emptyList())).forEach { day ->
            MealPlanDayCard(
                day = day,
                maxRecipes = 5,
                dragState = MealPlanDragState(),
                onRecipeClick = {},
                onRemoveEntry = {},
                onAddClick = {},
                onDragStart = {},
                onDrop = { _, _ -> },
            )
        }
    }
}

@Preview
@Composable
private fun MealPlanDayCardPreviewLightMode() {
    TheAppTheme {
        DayCardsPreview()
    }
}

@Preview
@Composable
private fun MealPlanDayCardPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        DayCardsPreview()
    }
}
