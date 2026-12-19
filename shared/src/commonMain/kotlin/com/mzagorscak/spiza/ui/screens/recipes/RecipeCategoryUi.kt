package com.mzagorscak.spiza.ui.screens.recipes

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.theme.recipeCategoryColors
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.ic_recipe_savory
import spiza.shared.generated.resources.ic_recipe_sweet
import spiza.shared.generated.resources.recipe_category_savory
import spiza.shared.generated.resources.recipe_category_sweet

// Shared by the recipe list, details and editor, so a category looks the same everywhere.

/** Every category, in the order the editor and the filters show them. */
internal val RecipeCategoryOptions: List<RecipeCategory> = listOf(RecipeCategory.Savory, RecipeCategory.Sweet)

internal val RecipeCategory.icon: DrawableResource
    get() = when (this) {
        RecipeCategory.Savory -> Res.drawable.ic_recipe_savory
        RecipeCategory.Sweet -> Res.drawable.ic_recipe_sweet
    }

/** Also the content description of [icon]. */
internal val RecipeCategory.label: StringResource
    get() = when (this) {
        RecipeCategory.Savory -> Res.string.recipe_category_savory
        RecipeCategory.Sweet -> Res.string.recipe_category_sweet
    }

internal val RecipeCategory.containerColor: Color
    @Composable
    @ReadOnlyComposable
    get() = when (this) {
        RecipeCategory.Savory -> MaterialTheme.recipeCategoryColors.savoryContainer
        RecipeCategory.Sweet -> MaterialTheme.recipeCategoryColors.sweetContainer
    }

/** Text and icon color on [containerColor]. */
internal val RecipeCategory.contentColor: Color
    @Composable
    @ReadOnlyComposable
    get() = when (this) {
        RecipeCategory.Savory -> MaterialTheme.recipeCategoryColors.onSavoryContainer
        RecipeCategory.Sweet -> MaterialTheme.recipeCategoryColors.onSweetContainer
    }
