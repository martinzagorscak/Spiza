package com.mzagorscak.spiza.domain.model

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import com.mzagorscak.spiza.fakes.recipe
import kotlin.test.Test

class RecipeFilteringTest {
    // Not alphabetical on purpose: filtering must keep the order it gets.
    private val recipes =
        listOf(
            recipe(id = "sarma", name = "Sarma", category = RecipeCategory.Savory),
            recipe(id = "krempita", name = "Krempita", category = RecipeCategory.Sweet),
            recipe(id = "cokolada", name = "Torta od čokolade", category = RecipeCategory.Sweet),
            recipe(id = "corba", name = "Čorba", category = RecipeCategory.Savory),
        )

    private fun filter(
        query: String = "",
        category: RecipeCategory? = null,
    ) = RecipeFiltering.filter(recipes = recipes, filter = RecipeFilter(query = query, category = category)).map { it.id }

    @Test
    fun filter_keepsEveryRecipeInOrder_whenNothingIsFiltered() {
        assertThat(filter()).containsExactly("sarma", "krempita", "cokolada", "corba")
    }

    @Test
    fun filter_matchesAnyPartOfTheName_ignoringCase_andTrimsTheQuery() {
        assertThat(filter(query = "  ČOKO ")).containsExactly("cokolada")
        assertThat(filter(query = "ar")).containsExactly("sarma")
    }

    @Test
    fun filter_treatsABlankQueryAsNoSearch() {
        assertThat(filter(query = " \t ", category = RecipeCategory.Savory)).containsExactly("sarma", "corba")
    }

    @Test
    fun filter_keepsOnlyTheCategory() {
        assertThat(filter(category = RecipeCategory.Sweet)).containsExactly("krempita", "cokolada")
    }

    @Test
    fun filter_combinesTheSearchAndTheCategory() {
        assertThat(filter(query = "or", category = RecipeCategory.Savory)).containsExactly("corba")
    }

    // Only the name is searched, never the note or the link.
    @Test
    fun filter_doesNotMatchTheNote() {
        assertThat(filter(query = "note")).isEmpty()
    }
}
