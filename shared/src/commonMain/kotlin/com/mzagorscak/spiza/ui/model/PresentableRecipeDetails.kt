package com.mzagorscak.spiza.ui.model

import com.mzagorscak.spiza.domain.model.Recipe
import com.mzagorscak.spiza.domain.model.RecipeCategory

private const val SCHEME_SEPARATOR = "://"
private const val WWW_PREFIX = "www."

/** [link] and [note] are null when the recipe has none; [note] keeps its line breaks. */
data class PresentableRecipeDetails(
    val name: String,
    val link: Link?,
    val note: String?,
    val category: RecipeCategory,
) {
    /** [label] is the [url] without its scheme, `www.` and trailing slash (host + path), for display only. */
    data class Link(
        val url: String,
        val label: String,
    )
}

fun Recipe.toPresentableDetails(): PresentableRecipeDetails =
    PresentableRecipeDetails(
        name = name,
        link = link?.let { url -> PresentableRecipeDetails.Link(url = url, label = url.toLinkLabel()) },
        note = note,
        category = category,
    )

// The link is validated http(s) with a lowercase scheme, so everything after "://" is host + path.
private fun String.toLinkLabel(): String =
    substringAfter(SCHEME_SEPARATOR)
        .removePrefix(WWW_PREFIX)
        .removeSuffix("/")
        .ifEmpty { this }
