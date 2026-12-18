package com.mzagorscak.spiza.ui.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.mzagorscak.spiza.domain.model.Recipe
import kotlin.test.Test

class PresentableRecipeDetailsTest {
    @Test
    fun toPresentableDetails_keepsTheNoteAndUrl_andLabelsTheLinkWithHostAndPath() {
        val recipe = Recipe(
            id = "recipe-1",
            name = "Risotto",
            link = "https://www.example.com/recipes/risotto/",
            note = "300 g rice\n\n1 l stock",
        )

        assertThat(recipe.toPresentableDetails()).isEqualTo(
            PresentableRecipeDetails(
                name = "Risotto",
                link = PresentableRecipeDetails.Link(
                    url = "https://www.example.com/recipes/risotto/",
                    label = "example.com/recipes/risotto",
                ),
                note = "300 g rice\n\n1 l stock",
            ),
        )
    }

    @Test
    fun toPresentableDetails_labelsAnHttpLinkWithoutPath_withItsHost() {
        val recipe = Recipe(id = "recipe-1", name = "Risotto", link = "http://example.com", note = null)

        assertThat(recipe.toPresentableDetails().link?.label).isEqualTo("example.com")
    }

    @Test
    fun toPresentableDetails_hasNoLink_whenTheRecipeHasNone() {
        val recipe = Recipe(id = "recipe-1", name = "Pancakes", link = null, note = "2 eggs")

        assertThat(recipe.toPresentableDetails()).isEqualTo(
            PresentableRecipeDetails(name = "Pancakes", link = null, note = "2 eggs"),
        )
    }
}
