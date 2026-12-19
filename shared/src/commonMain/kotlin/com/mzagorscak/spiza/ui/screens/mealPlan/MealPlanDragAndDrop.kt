package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.model.PresentableMealPlanDay
import kotlinx.datetime.LocalDate

/** What is being dragged: a recipe from the tray, or a recipe already planned on [Entry.fromDate]. */
internal sealed interface MealPlanDragItem {
    val recipeId: String
    val name: String
    val category: RecipeCategory

    data class Recipe(
        override val recipeId: String,
        override val name: String,
        override val category: RecipeCategory,
    ) : MealPlanDragItem

    data class Entry(
        val entryId: String,
        val fromDate: LocalDate,
        override val recipeId: String,
        override val name: String,
        override val category: RecipeCategory,
    ) : MealPlanDragItem
}

/**
 * Whether dropping the item on [day] changes the plan. The ViewModel checks the same again; this only colors the target, so the
 * user sees before letting go that a full day or a day that already has the recipe will not take it. A past day is read-only and
 * never a target (it is not even registered for hovering).
 */
internal fun MealPlanDragItem.canDropOn(day: PresentableMealPlanDay): Boolean =
    when {
        day.isPast -> false
        this is MealPlanDragItem.Entry && fromDate == day.date -> false
        else -> day.isFull.not() && day.hasRecipe(recipeId).not()
    }

/**
 * The state of one drag on the meal plan screen. Positions are in the coordinates of the [container] (the screen's content box),
 * which also draws the dragged chip. Day cards register their layout with [setDayCoordinates]; their visible bounds are computed
 * when the finger moves, so the day under it is found without any library and also after the list scrolled.
 */
@Stable
internal class MealPlanDragState {
    var item: MealPlanDragItem? by mutableStateOf(null)
        private set

    /** The finger, in [container] coordinates. */
    var pointer: Offset by mutableStateOf(Offset.Zero)
        private set

    /** The day under the finger, null when it is over none. */
    var hoveredDate: LocalDate? by mutableStateOf(null)
        private set

    var container: LayoutCoordinates? = null

    /**
     * The visible viewport of the days (the pager). Both weeks stay composed, so a drag that started on one week survives the
     * switch to the other; only days inside this viewport can be hovered, never the laid-out but off-screen week.
     */
    var dropArea: LayoutCoordinates? = null

    private val dayCoordinates = mutableMapOf<LocalDate, LayoutCoordinates>()
    private var source: Any? = null

    val isDragging: Boolean get() = item != null

    /** [sourceKey] identifies the composable that started the drag, so it can end the drag when it leaves the composition. */
    fun start(
        item: MealPlanDragItem,
        sourceKey: Any,
        pointer: Offset,
    ) {
        this.item = item
        this.source = sourceKey
        this.pointer = pointer
        updateHoveredDate()
    }

    fun drag(delta: Offset) {
        pointer += delta
        updateHoveredDate()
    }

    /** Ends the drag; returns the item and the day it was dropped on, or null when it was dropped outside every day. */
    fun drop(): Pair<MealPlanDragItem, LocalDate>? {
        val dropped = item?.let { item -> hoveredDate?.let { item to it } }
        cancel()
        return dropped
    }

    fun cancel() {
        item = null
        source = null
        hoveredDate = null
    }

    fun cancelIfStartedBy(sourceKey: Any) {
        if (source == sourceKey) cancel()
    }

    /** Null removes the day (it left the composition). */
    fun setDayCoordinates(
        date: LocalDate,
        coordinates: LayoutCoordinates?,
    ) {
        if (coordinates == null) dayCoordinates.remove(date) else dayCoordinates[date] = coordinates
    }

    /** Finds the day under a still finger again, after the list scrolled under it (auto-scroll, week switch). */
    fun refreshHoveredDate() {
        if (isDragging) updateHoveredDate()
    }

    /** Converts [position] in [coordinates] to [container] coordinates. */
    fun toContainer(
        coordinates: LayoutCoordinates?,
        position: Offset,
    ): Offset? {
        val container = container ?: return null
        val source = coordinates?.takeIf { it.isAttached } ?: return null
        return container.localPositionOf(source, position)
    }

    /** Visible bounds of [coordinates] in [container] coordinates, clipped by the scrolling list it is in. */
    fun boundsInContainer(coordinates: LayoutCoordinates?): Rect? {
        val container = container?.takeIf { it.isAttached } ?: return null
        val source = coordinates?.takeIf { it.isAttached } ?: return null
        return container.localBoundingBoxOf(source, clipBounds = true)
    }

    // Day bounds are intersected with the viewport, so the off-screen week (and days scrolled out of view) never match.
    private fun updateHoveredDate() {
        val viewport = boundsInContainer(dropArea)?.takeIf { it.isEmpty.not() && it.contains(pointer) }
        hoveredDate =
            viewport?.let {
                dayCoordinates.entries
                    .firstOrNull { (_, coordinates) ->
                        boundsInContainer(coordinates)
                            ?.intersect(viewport)
                            ?.let { bounds -> bounds.isEmpty.not() && bounds.contains(pointer) } == true
                    }?.key
            }
    }
}

/**
 * Makes [content] draggable after a long press. [onDragStart] fires when the drag begins (e.g. for haptics) and [onDrop] when
 * it is released over a day. Leaving the composition mid-drag (e.g. another member removed the planned recipe) ends the drag.
 */
@Composable
internal fun MealPlanDragSource(
    item: MealPlanDragItem,
    dragState: MealPlanDragState,
    onDragStart: () -> Unit,
    onDrop: (MealPlanDragItem, LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val currentItem by rememberUpdatedState(item)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDrop by rememberUpdatedState(onDrop)
    val sourceKey = remember { Any() }
    val coordinates = remember { CoordinatesHolder() }
    DisposableEffect(dragState) {
        onDispose { dragState.cancelIfStartedBy(sourceKey) }
    }
    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates.value = it }
            .pointerInput(dragState) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset ->
                        dragState.toContainer(coordinates.value, offset)?.let { pointer ->
                            dragState.start(item = currentItem, sourceKey = sourceKey, pointer = pointer)
                            currentOnDragStart()
                        }
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragState.drag(dragAmount)
                    },
                    onDragEnd = { dragState.drop()?.let { (item, date) -> currentOnDrop(item, date) } },
                    onDragCancel = { dragState.cancel() },
                )
            },
    ) {
        content()
    }
}

/** Not state: the coordinates are only read while dragging, so updating them must not recompose. */
private class CoordinatesHolder {
    var value: LayoutCoordinates? = null
}
