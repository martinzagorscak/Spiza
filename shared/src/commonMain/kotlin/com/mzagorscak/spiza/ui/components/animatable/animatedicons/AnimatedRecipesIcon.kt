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
private const val LIFT = 2f
private const val TILT_DEGREES = -12f
private const val CENTER = 12f
private const val HAT_BRIM_Y = 20.5f

// Every subpath runs clockwise, so the overlapping puffs and the crown merge into one shape under the non-zero fill.
private val ChefHatPath =
    addPathNodes(
        "M4.5,9A3.5,3.5 0,1 1,11.5 9A3.5,3.5 0,1 1,4.5 9Z" +
            "M8,7A4,4 0,1 1,16 7A4,4 0,1 1,8 7Z" +
            "M12.5,9A3.5,3.5 0,1 1,19.5 9A3.5,3.5 0,1 1,12.5 9Z" +
            "M6,9H18V15H6Z" +
            "M6,16.5H18V19.5A1,1 0,0 1,17 20.5H7A1,1 0,0 1,6 19.5Z",
    )

/**
 * The recipes tab icon: the chef hat is tipped once, lifted and tilted like a greeting, when it becomes selected
 * ([isSelected]), also when the tab's screen appears. Losing the selection resets it at once.
 */
@Composable
fun rememberAnimatedRecipesPainter(isSelected: Boolean): Painter =
    rememberAnimatedIconPainter(
        targetProgress = if (isSelected) 1f else 0f,
        label = "recipesSelection",
        animationSpec = if (isSelected) tween(durationMillis = ANIMATION_DURATION_MS) else snap(),
        // Each tab screen draws its own bar, so a selected icon is composed already selected: start from rest to still play.
        initialProgress = 0f,
    ) { progress ->
        val tip = sin(PI * progress).toFloat()
        Group(
            rotation = TILT_DEGREES * tip,
            translationY = -LIFT * tip,
            pivotX = CENTER,
            pivotY = HAT_BRIM_Y,
        ) {
            Path(pathData = ChefHatPath, fill = AnimatedIconFill)
        }
    }

@Composable
private fun RecipesIconLayoutPreview() {
    var isSelected by remember { mutableStateOf(false) }
    Row(
        horizontalArrangement = Arrangement.spacedBy(padding050),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(padding200),
    ) {
        IconButton(
            painter = rememberAnimatedRecipesPainter(isSelected = isSelected),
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
private fun AnimatedRecipesIconPreviewLightMode() {
    TheAppTheme {
        RecipesIconLayoutPreview()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun AnimatedRecipesIconPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        RecipesIconLayoutPreview()
    }
}
