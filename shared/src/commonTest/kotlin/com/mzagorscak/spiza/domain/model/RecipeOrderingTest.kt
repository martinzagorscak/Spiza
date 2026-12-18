package com.mzagorscak.spiza.domain.model

import assertk.assertThat
import assertk.assertions.containsExactly
import com.mzagorscak.spiza.fakes.recipe
import kotlin.test.Test

class RecipeOrderingTest {
    private fun sortedNames(vararg names: String) =
        RecipeOrdering.sort(names.mapIndexed { index, name -> recipe(id = "$index", name = name) }).map { it.name }

    @Test
    fun sort_putsCroatianLettersRightAfterTheirBaseLetter() =
        assertThat(sortedNames("ž", "z", "t", "š", "s", "e", "đ", "d", "ć", "č", "c"))
            .containsExactly("c", "č", "ć", "d", "đ", "e", "s", "š", "t", "z", "ž")

    @Test
    fun sort_ignoresCase_includingCroatianLetters() =
        assertThat(sortedNames("Ćevapi", "burek", "čaj", "ANANAS", "Đuveč", "dinstani kupus"))
            .containsExactly("ANANAS", "burek", "čaj", "Ćevapi", "dinstani kupus", "Đuveč")

    @Test
    fun sort_putsDigitsAndPunctuationBeforeLetters() =
        assertThat(sortedNames("Arancini", "10 minuta", "(Brzi) ručak")).containsExactly("(Brzi) ručak", "10 minuta", "Arancini")

    @Test
    fun sort_putsAPrefixBeforeLongerNames_includingTheEmptyName() =
        assertThat(sortedNames("Sarma s mesom", "Sarma", "")).containsExactly("", "Sarma", "Sarma s mesom")

    // Names equal ignoring case fall back to the exact name, then the id, so the order never depends on the input order.
    @Test
    fun sort_breaksTiesByExactNameThenId() {
        val recipes = listOf(recipe(id = "a", name = "ćevapi"), recipe(id = "c", name = "Ćevapi"), recipe(id = "b", name = "Ćevapi"))

        assertThat(RecipeOrdering.sort(recipes).map { it.id }).containsExactly("b", "c", "a")
    }
}
