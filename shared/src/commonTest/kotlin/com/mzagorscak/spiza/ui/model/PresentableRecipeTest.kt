package com.mzagorscak.spiza.ui.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeCategory
import kotlin.test.Test

class PresentableRecipeTest {
    @Test
    fun toPresentable_putsTheNoteOnOneLine_andKeepsTheLinkAndCategory() {
        val recipe =
            Recipe(
                id = "recipe-1",
                name = "Pancakes",
                link = "https://example.com",
                note = "  2 eggs\n\n250 ml\tmilk  ",
                category = RecipeCategory.Sweet,
            )

        assertThat(recipe.toPresentable()).isEqualTo(
            PresentableRecipe(
                id = "recipe-1",
                name = "Pancakes",
                notePreview = "2 eggs 250 ml milk",
                link = "https://example.com",
                category = RecipeCategory.Sweet,
            ),
        )
    }

    @Test
    fun toPresentable_hasNoPreviewAndNoLink_whenTheRecipeHasNeither() {
        val recipe = Recipe(id = "recipe-1", name = "Pancakes", link = null, note = null, category = RecipeCategory.Savory)

        assertThat(recipe.toPresentable()).isEqualTo(
            PresentableRecipe(id = "recipe-1", name = "Pancakes", notePreview = null, link = null, category = RecipeCategory.Savory),
        )
    }
}
