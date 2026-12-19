package com.mzagorscak.spiza.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val CardColorRed = Color(0xFFE53935)
val CardColorBlue = Color(0xFF1E88E5)
val CardColorGreen = Color(0xFF43A047)
val CardColorOrange = Color(0xFFFB8C00)
val CardColorPurple = Color(0xFF8E24AA)
val CardColorPink = Color(0xFFE91E63)
val CardColorTeal = Color(0xFF00ACC1)
val CardColorYellow = Color(0xFFFDD835)
val CardColorIndigo = Color(0xFF3F51B5)
val CardColorDeepOrange = Color(0xFFF4511E)
val CardColorMint = Color(0xFF00897B)
val CardColorBrown = Color(0xFF6D4C41)
val CardColorDarkGray = Color(0xFF37474F)

object LoyaltyCardColors {
    val defaultColor: Color = CardColorRed

    val palette: List<Color> = listOf(
        CardColorRed,
        CardColorBlue,
        CardColorGreen,
        CardColorOrange,
        CardColorPurple,
        CardColorPink,
        CardColorTeal,
        CardColorYellow,
        CardColorIndigo,
        CardColorDeepOrange,
        CardColorMint,
        CardColorBrown,
        CardColorDarkGray,
    )
}

// Recipe categories, warm tones. Every content color has at least a 6:1 contrast on its container (WCAG AA asks 4.5:1).
private val SavoryContainerLight = Color(0xFFF3D3B5)
private val OnSavoryContainerLight = Color(0xFF6B3A12)
private val SweetContainerLight = Color(0xFFF9D6E1)
private val OnSweetContainerLight = Color(0xFF7A1F45)
private val SavoryContainerDark = Color(0xFF5A3519)
private val OnSavoryContainerDark = Color(0xFFFFD8B8)
private val SweetContainerDark = Color(0xFF5C2238)
private val OnSweetContainerDark = Color(0xFFFFD6E4)

/** Colors of the recipe categories; every "onX" is the text/icon color on top of "X". */
@Immutable
data class RecipeCategoryColors(
    val savoryContainer: Color,
    val onSavoryContainer: Color,
    val sweetContainer: Color,
    val onSweetContainer: Color,
)

internal val LightRecipeCategoryColors =
    RecipeCategoryColors(
        savoryContainer = SavoryContainerLight,
        onSavoryContainer = OnSavoryContainerLight,
        sweetContainer = SweetContainerLight,
        onSweetContainer = OnSweetContainerLight,
    )

internal val DarkRecipeCategoryColors =
    RecipeCategoryColors(
        savoryContainer = SavoryContainerDark,
        onSavoryContainer = OnSavoryContainerDark,
        sweetContainer = SweetContainerDark,
        onSweetContainer = OnSweetContainerDark,
    )

internal val LocalRecipeCategoryColors = staticCompositionLocalOf { LightRecipeCategoryColors }

/** Provided by [TheAppTheme] for its light or dark mode, next to [MaterialTheme.colorScheme]. */
val MaterialTheme.recipeCategoryColors: RecipeCategoryColors
    @Composable
    @ReadOnlyComposable
    get() = LocalRecipeCategoryColors.current
