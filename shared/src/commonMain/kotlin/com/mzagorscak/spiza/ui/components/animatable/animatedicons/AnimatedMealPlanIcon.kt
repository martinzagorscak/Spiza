package com.mzagorscak.spiza.ui.components.animatable.animatedicons

import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.Group
import androidx.compose.ui.graphics.vector.Path
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.tooling.preview.Preview
import com.mzagorscak.spiza.ui.components.IconButton
import com.mzagorscak.spiza.ui.components.IconButtonAppearance
import com.mzagorscak.spiza.ui.components.IconButtonSize
import com.mzagorscak.spiza.ui.components.IconButtonVariant
import com.mzagorscak.spiza.ui.theme.TheAppTheme
import com.mzagorscak.spiza.ui.theme.padding050
import com.mzagorscak.spiza.ui.theme.padding200
import kotlin.math.PI
import kotlin.math.sin

private const val ANIMATION_DURATION_MS = 500
private const val RING_LIFT = 1.5f
private const val MARKER_POP = 0.45f
private const val MARKER_CENTER_X = 9f
private const val MARKER_CENTER_Y = 14.5f

// The page with a solid header band; the even-odd fill cuts the day area out of it.
private val CalendarPath =
    addPathNodes(
        "M5,4H19A2,2 0,0 1,21 6V19A2,2 0,0 1,19 21H5A2,2 0,0 1,3 19V6A2,2 0,0 1,5 4Z" +
            "M5,10V19H19V10Z",
    )

private val RingsPath =
    addPathNodes(
        "M7,2.5A1,1 0,0 1,9 2.5V5.5A1,1 0,0 1,7 5.5Z" +
            "M15,2.5A1,1 0,0 1,17 2.5V5.5A1,1 0,0 1,15 5.5Z",
    )

// Today's marker in the first cell of the day area.
private val MarkerPath = addPathNodes("M8,12.5H10A1,1 0,0 1,11 13.5V15.5A1,1 0,0 1,10 16.5H8A1,1 0,0 1,7 15.5V13.5A1,1 0,0 1,8 12.5Z")

/**
 * The meal plan tab icon: a calendar whose rings hop and whose day marker pops once when it becomes selected ([isSelected]),
 * also when the tab's screen appears. Losing the selection resets it at once.
 */
@Composable
fun rememberAnimatedMealPlanPainter(isSelected: Boolean): Painter =
    rememberAnimatedIconPainter(
        targetProgress = if (isSelected) 1f else 0f,
        label = "mealPlanSelection",
        animationSpec = if (isSelected) tween(durationMillis = ANIMATION_DURATION_MS) else snap(),
        // Each tab screen draws its own bar, so a selected icon is composed already selected: start from rest to still play.
        initialProgress = 0f,
    ) { progress ->
        val hop = sin(PI * progress).toFloat()
        Path(pathData = CalendarPath, fill = AnimatedIconFill, pathFillType = PathFillType.EvenOdd)
        Group(translationY = -RING_LIFT * hop) {
            Path(pathData = RingsPath, fill = AnimatedIconFill)
        }
        Group(
            scaleX = 1f + MARKER_POP * hop,
            scaleY = 1f + MARKER_POP * hop,
            pivotX = MARKER_CENTER_X,
            pivotY = MARKER_CENTER_Y,
        ) {
            Path(pathData = MarkerPath, fill = AnimatedIconFill)
        }
    }

@Composable
private fun MealPlanIconLayoutPreview() {
    var isSelected by remember { mutableStateOf(false) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(padding050),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(padding200),
    ) {
        IconButton(
            painter = rememberAnimatedMealPlanPainter(isSelected = isSelected),
            appearance = IconButtonAppearance(
                variant = IconButtonVariant.IconBased,
                size = IconButtonSize.Large,
            ),
            onClick = { isSelected = isSelected.not() },
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFFFFFF)
@Composable
private fun AnimatedMealPlanIconPreviewLightMode() {
    TheAppTheme {
        MealPlanIconLayoutPreview()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun AnimatedMealPlanIconPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        MealPlanIconLayoutPreview()
    }
}
