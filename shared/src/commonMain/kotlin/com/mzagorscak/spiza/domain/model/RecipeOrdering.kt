package com.mzagorscak.spiza.domain.model

// Each letter gets a slot of LETTER_SLOTS keys, so Croatian letters fit right after their base letter.
private const val LETTER_SLOTS = 4

/**
 * Croatian letters that sort right after their base letter (c < č < ć < d, d < đ, s < š, z < ž).
 * Kotlin common has no Collator, so names are compared by a key per character.
 */
private val CROATIAN_LETTER_KEYS: Map<Char, Int> =
    mapOf(
        'č' to 'c'.code * LETTER_SLOTS + 1,
        'ć' to 'c'.code * LETTER_SLOTS + 2,
        'đ' to 'd'.code * LETTER_SLOTS + 1,
        'š' to 's'.code * LETTER_SLOTS + 1,
        'ž' to 'z'.code * LETTER_SLOTS + 1,
    )

/**
 * Alphabetical, case-insensitive order by the Croatian alphabet; other characters compare by their lowercase character.
 * The digraphs dž, lj and nj are deliberately treated as two letters (as most users expect from a phone list), so "nj"
 * sorts among the "n…" names. Equal keys fall back to the original name, then the id, so the order is stable.
 */
object RecipeOrdering {
    val comparator: Comparator<Recipe> =
        Comparator<Recipe> { first, second -> compareNames(first.name, second.name) }
            .thenBy { it.name }
            .thenBy { it.id }

    fun sort(recipes: List<Recipe>): List<Recipe> = recipes.sortedWith(comparator)

    /** Compares by the Croatian alphabet ignoring case; equal only when the names differ at most in case. */
    fun compareNames(
        first: String,
        second: String,
    ): Int {
        val length = minOf(first.length, second.length)
        for (index in 0 until length) {
            val difference = first[index].sortKey().compareTo(second[index].sortKey())
            if (difference != 0) return difference
        }
        return first.length.compareTo(second.length)
    }

    private fun Char.sortKey(): Int {
        val lowercase = lowercaseChar()
        return CROATIAN_LETTER_KEYS[lowercase] ?: (lowercase.code * LETTER_SLOTS)
    }
}
