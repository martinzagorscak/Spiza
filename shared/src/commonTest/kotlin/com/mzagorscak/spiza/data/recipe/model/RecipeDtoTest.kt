package com.mzagorscak.spiza.data.recipe.model

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.fakes.recipeDto
import kotlin.test.Test

class RecipeDtoTest {
    @Test
    fun toDomain_mapsTheStoredCategories() {
        assertThat(recipeDto(id = "1", category = "savory").toDomain().category).isEqualTo(RecipeCategory.Savory)
        assertThat(recipeDto(id = "2", category = "sweet").toDomain().category).isEqualTo(RecipeCategory.Sweet)
    }

    // Stored before categories existed.
    @Test
    fun toDomain_readsAMissingCategoryAsSavory_withoutCountingItAsUnknown() {
        val dto = recipeDto(id = "1", category = null)

        assertThat(dto.toDomain().category).isEqualTo(RecipeCategory.Savory)
        assertThat(dto.hasUnknownCategory).isFalse()
    }

    @Test
    fun toDomain_readsAnUnknownCategoryAsSavory_andCountsItAsUnknown() {
        // Values are case-sensitive, like the rules' `in ['savory', 'sweet']`.
        val dtos = listOf(recipeDto(id = "1", category = "dessert"), recipeDto(id = "2", category = "Sweet"))

        dtos.forEach { dto ->
            assertThat(dto.toDomain().category).isEqualTo(RecipeCategory.Savory)
            assertThat(dto.hasUnknownCategory).isTrue()
        }
    }

    @Test
    fun toFieldValue_writesTheValuesTheRulesAccept() {
        assertThat(RecipeCategory.Savory.toFieldValue()).isEqualTo("savory")
        assertThat(RecipeCategory.Sweet.toFieldValue()).isEqualTo("sweet")
    }
}
