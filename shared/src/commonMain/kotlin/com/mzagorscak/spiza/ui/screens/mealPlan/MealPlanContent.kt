package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mzagorscak.spiza.ui.components.IconButton
import com.mzagorscak.spiza.ui.components.IconButtonAppearance
import com.mzagorscak.spiza.ui.components.IconButtonSize
import com.mzagorscak.spiza.ui.components.IconButtonVariant
import com.mzagorscak.spiza.ui.model.PresentableMealPlanWeek
import com.mzagorscak.spiza.ui.theme.padding200
import com.mzagorscak.spiza.ui.theme.padding300
import com.mzagorscak.spiza.ui.theme.padding400
import com.mzagorscak.spiza.ui.theme.roundedShape300
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.ic_right_chevron
import spiza.shared.generated.resources.meal_plan_next_week
import spiza.shared.generated.resources.meal_plan_show_next_week
import spiza.shared.generated.resources.meal_plan_show_this_week
import spiza.shared.generated.resources.meal_plan_this_week

private const val PREVIOUS_ARROW_ROTATION_DEGREES = 180f
private const val DRAG_START_SCALE = 0.9f
private const val DRAG_SCALE = 1.08f
private const val PAGE_SWITCH_DELAY_MS = 600L

// The dragged chip floats above the finger, so the finger does not hide it.
private val DraggedChipFingerGap = 24.dp
private val DraggedChipElevation = 12.dp

// Holding the dragged recipe this close to an edge of the plan scrolls the days or switches the week.
private val AutoScrollEdge = 56.dp
private val AutoScrollMaxStep = 16.dp
private val PageSwitchEdge = 28.dp

/** The plan of the current and the next week (swipe or arrows), the recipe tray, and the chip being dragged on top. */
@Composable
internal fun MealPlanContent(
    content: MealPlanState.Body.Content,
    callbacks: MealPlanScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val dragState = remember { MealPlanDragState() }
    val pagerState = rememberPagerState { content.weeks.size }
    // Filled by each week's page with its own (saveable, keyed by the week) scroll state; read only by the drag loop.
    val scrollStates = remember { mutableMapOf<LocalDate, ScrollState>() }
    val scope = rememberCoroutineScope()
    val onDrop: (MealPlanDragItem, LocalDate) -> Unit = { item, date ->
        when (item) {
            is MealPlanDragItem.Recipe -> callbacks.onRecipeDropped(item.recipeId, date)
            is MealPlanDragItem.Entry -> callbacks.onEntryDropped(item.entryId, date)
        }
    }

    AutoScrollWhileDragging(
        dragState = dragState,
        pagerState = pagerState,
        currentScrollState = { content.weeks.getOrNull(pagerState.currentPage)?.let { scrollStates[it.start] } },
        onWeekSwitch = callbacks.onWeekSwitch,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { dragState.container = it },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            content.weeks.getOrNull(pagerState.currentPage)?.let { week ->
                WeekHeader(
                    week = week,
                    canGoBack = pagerState.currentPage > 0,
                    canGoForward = pagerState.currentPage < content.weeks.lastIndex,
                    onPreviousClick = {
                        callbacks.onWeekSwitch()
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    },
                    onNextClick = {
                        callbacks.onWeekSwitch()
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    },
                )
            }
            HorizontalPager(
                state = pagerState,
                key = { content.weeks[it].start.toString() },
                // Both weeks stay composed: a chip dragged to the other week must not leave the composition when the page
                // switches under it (that would end the drag). The drag state ignores the off-screen week's days.
                beyondViewportPageCount = 1,
                // While a recipe is dragged, the finger must not swipe the week (holding it at an edge switches it).
                userScrollEnabled = dragState.isDragging.not(),
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { dragState.dropArea = it },
            ) { page ->
                val week = content.weeks[page]
                val scrollState = rememberSaveable(week.start, saver = ScrollState.Saver) { ScrollState(initial = 0) }
                DisposableEffect(week.start, scrollState) {
                    scrollStates[week.start] = scrollState
                    onDispose { if (scrollStates[week.start] === scrollState) scrollStates.remove(week.start) }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(padding300),
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = padding400, vertical = padding200),
                ) {
                    week.days.forEach { day ->
                        key(day.date) {
                            MealPlanDayCard(
                                day = day,
                                maxRecipes = content.maxRecipesPerDay,
                                dragState = dragState,
                                onRecipeClick = { recipeId -> callbacks.onRecipeClick(content.householdId, recipeId) },
                                onRemoveEntry = callbacks.onRemoveEntry,
                                onAddClick = callbacks.onAddClick,
                                onDragStart = callbacks.onDragStart,
                                onDrop = onDrop,
                            )
                        }
                    }
                }
            }
            MealPlanRecipeTray(
                recipes = content.recipes,
                dragState = dragState,
                onDragStart = callbacks.onDragStart,
                onDrop = onDrop,
                onGoToRecipesClick = callbacks.onGoToRecipesClick,
            )
        }
        dragState.item?.let { item -> DraggedChipOverlay(item = item, dragState = dragState) }
    }
}

@Composable
private fun WeekHeader(
    week: PresentableMealPlanWeek,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPreviousClick: () -> Unit,
    onNextClick: () -> Unit,
) {
    val arrowAppearance = IconButtonAppearance(
        variant = IconButtonVariant.IconBased,
        size = IconButtonSize.Medium,
        tintColor = MaterialTheme.colorScheme.primary,
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = padding200, vertical = padding400),
    ) {
        val showThisWeek = stringResource(Res.string.meal_plan_show_this_week)
        IconButton(
            resource = Res.drawable.ic_right_chevron,
            onClick = onPreviousClick,
            isEnabled = canGoBack,
            appearance = arrowAppearance,
            modifier = Modifier
                .rotate(PREVIOUS_ARROW_ROTATION_DEGREES)
                .graphicsLayer { alpha = if (canGoBack) 1f else 0f }
                .semantics { contentDescription = showThisWeek },
        )
        AnimatedContent(
            targetState = week,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = Alignment.Center,
            label = "weekHeader",
            modifier = Modifier.weight(1f),
        ) { shownWeek ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(if (shownWeek.isCurrentWeek) Res.string.meal_plan_this_week else Res.string.meal_plan_next_week),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = dateRangeLabel(start = shownWeek.start, end = shownWeek.end),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val showNextWeek = stringResource(Res.string.meal_plan_show_next_week)
        IconButton(
            resource = Res.drawable.ic_right_chevron,
            onClick = onNextClick,
            isEnabled = canGoForward,
            appearance = arrowAppearance,
            modifier = Modifier
                .graphicsLayer { alpha = if (canGoForward) 1f else 0f }
                .semantics { contentDescription = showNextWeek },
        )
    }
}

/** The dragged recipe, centred above the finger, lifted with a shadow and a slight scale that springs in. */
@Composable
private fun DraggedChipOverlay(
    item: MealPlanDragItem,
    dragState: MealPlanDragState,
) {
    val scale = remember(item) { Animatable(DRAG_START_SCALE) }
    LaunchedEffect(item) {
        scale.animateTo(targetValue = DRAG_SCALE, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    val fingerGap = with(LocalDensity.current) { DraggedChipFingerGap.roundToPx() }
    DraggedRecipeChip(
        item = item,
        modifier = Modifier
            // Placement reads the pointer, so a move only re-places the chip instead of recomposing it.
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(placeable.width, placeable.height) {
                    placeable.place(
                        x = dragState.pointer.x.toInt() - placeable.width / 2,
                        y = dragState.pointer.y.toInt() - placeable.height - fingerGap,
                    )
                }
            }.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                shadowElevation = DraggedChipElevation.toPx()
                shape = roundedShape300
                clip = true
            },
    )
}

/**
 * While a recipe is dragged: near the top or bottom edge of the plan the days scroll (faster closer to the edge), and holding it
 * at the left or right edge for a moment switches the week, so every day can be reached in one drag.
 */
@Composable
private fun AutoScrollWhileDragging(
    dragState: MealPlanDragState,
    pagerState: PagerState,
    currentScrollState: () -> ScrollState?,
    onWeekSwitch: () -> Unit,
) {
    val density = LocalDensity.current
    val scrollEdge = with(density) { AutoScrollEdge.toPx() }
    val maxStep = with(density) { AutoScrollMaxStep.toPx() }
    val pageEdge = with(density) { PageSwitchEdge.toPx() }
    LaunchedEffect(dragState.isDragging) {
        if (dragState.isDragging.not()) return@LaunchedEffect
        var edgeDirection = 0
        var edgeSinceMs = 0L
        while (isActive && dragState.isDragging) {
            val now = withFrameMillis { it }
            val bounds = dragState.boundsInContainer(dragState.dropArea)?.takeIf { it.isEmpty.not() } ?: continue
            val pointer = dragState.pointer
            if (pointer.x !in bounds.left..bounds.right || pointer.y !in bounds.top..bounds.bottom) {
                edgeDirection = 0
                continue
            }
            val step = when {
                pointer.y < bounds.top + scrollEdge -> -maxStep * (1f - (pointer.y - bounds.top) / scrollEdge)
                pointer.y > bounds.bottom - scrollEdge -> maxStep * (1f - (bounds.bottom - pointer.y) / scrollEdge)
                else -> 0f
            }
            if (step != 0f) {
                currentScrollState()?.scrollBy(step)
                dragState.refreshHoveredDate()
            }

            val direction = when {
                pointer.x < bounds.left + pageEdge -> -1
                pointer.x > bounds.right - pageEdge -> 1
                else -> 0
            }
            if (direction != edgeDirection) {
                edgeDirection = direction
                edgeSinceMs = now
            }
            val target = pagerState.currentPage + direction
            if (direction != 0 && target in 0 until pagerState.pageCount && now - edgeSinceMs >= PAGE_SWITCH_DELAY_MS) {
                onWeekSwitch()
                pagerState.animateScrollToPage(target)
                dragState.refreshHoveredDate()
                edgeSinceMs = withFrameMillis { it }
            }
        }
    }
}
