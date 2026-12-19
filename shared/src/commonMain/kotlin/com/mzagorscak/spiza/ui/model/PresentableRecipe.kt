package com.mzagorscak.spiza.ui.model

import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeCategory

private val WhitespaceRun = Regex("\\s+")

/**
 * [notePreview] is the note on a single line (line breaks collapsed), null when the recipe has no note.
 * [link] is the http(s) link of the recipe, null when it has none.
 */
data class PresentableRecipe(
    val id: String,
    val name: String,
    val notePreview: String?,
    val link: String?,
    val category: RecipeCategory,
)

fun Recipe.toPresentable(): PresentableRecipe =
    PresentableRecipe(
        id = id,
        name = name,
        notePreview = note?.replace(WhitespaceRun, " ")?.trim()?.takeIf { it.isNotEmpty() },
        link = link,
        category = category,
    )
