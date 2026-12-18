package com.mzagorscak.spiza.ui.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.mzagorscak.spiza.domain.model.Recipe
import kotlin.test.Test

class PresentableRecipeTest {
    @Test
    fun toPresentable_putsTheNoteOnOneLine_andKeepsTheLink() {
        val recipe = Recipe(id = "recipe-1", name = "Pancakes", link = "https://example.com", note = "  2 eggs\n\n250 ml\tmilk  ")

        assertThat(recipe.toPresentable()).isEqualTo(
            PresentableRecipe(id = "recipe-1", name = "Pancakes", notePreview = "2 eggs 250 ml milk", link = "https://example.com"),
        )
    }

    @Test
    fun toPresentable_hasNoPreviewAndNoLink_whenTheRecipeHasNeither() {
        val recipe = Recipe(id = "recipe-1", name = "Pancakes", link = null, note = null)

        assertThat(recipe.toPresentable()).isEqualTo(
            PresentableRecipe(id = "recipe-1", name = "Pancakes", notePreview = null, link = null),
        )
    }
}
