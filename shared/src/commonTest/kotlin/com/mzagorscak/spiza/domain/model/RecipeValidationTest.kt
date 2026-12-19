package com.mzagorscak.spiza.domain.model

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl
import kotlin.test.Test

// What firestore.rules accept for a non-empty link; every link the app accepts must pass it.
private val RULES_LINK_PATTERN = Regex("https?://[^\\s]+")

class RecipeValidationTest {
    private val maxName = ConstraintsManagerImpl.maxRecipeNameLength
    private val maxLink = ConstraintsManagerImpl.maxRecipeLinkLength
    private val maxNote = ConstraintsManagerImpl.maxRecipeNoteLength

    private fun validate(
        name: String = "Sarma",
        link: String = "",
        note: String = "Pola sata",
        category: RecipeCategory = RecipeCategory.Savory,
    ) = RecipeValidation.validate(
        name = name,
        link = link,
        note = note,
        category = category,
        maxNameLength = maxName,
        maxLinkLength = maxLink,
        maxNoteLength = maxNote,
    )

    private fun invalid(vararg errors: RecipeValidationError) = RecipeValidationResult.Invalid(errors = errors.toSet())

    // A link of exactly [length] characters once `https://` is prepended.
    private fun linkWithoutSchemeNormalizedTo(length: Int): String {
        val host = "example.com/"
        return host + "a".repeat(length - "https://".length - host.length)
    }

    private fun rejected(vararg links: String) = links.filter { RecipeValidation.normalizeLink(it) != null }

    @Test
    fun validate_trimsNameAndNote_andNormalizesLink() {
        val result = validate(name = "  Sarma ", link = " coolinarika.com/recept/sarma ", note = "\n Pola sata  ")

        assertThat(result).isEqualTo(
            RecipeValidationResult.Valid(
                draft = RecipeDraft(
                    name = "Sarma",
                    link = "https://coolinarika.com/recept/sarma",
                    note = "Pola sata",
                    category = RecipeCategory.Savory,
                ),
            ),
        )
    }

    @Test
    fun validate_keepsTheCategory() {
        val result = validate(category = RecipeCategory.Sweet)

        assertThat(result).isEqualTo(
            RecipeValidationResult.Valid(
                draft = RecipeDraft(name = "Sarma", link = null, note = "Pola sata", category = RecipeCategory.Sweet),
            ),
        )
    }

    @Test
    fun hasRequiredFields_isTrue_whenNameAndLinkOrNoteAreGiven() {
        assertThat(RecipeValidation.hasRequiredFields(name = "Sarma", link = "kuhar.hr", note = "")).isTrue()
        assertThat(RecipeValidation.hasRequiredFields(name = "Sarma", link = "", note = "Pola sata")).isTrue()
    }

    // Only the shape: an invalid or too long link still enables saving, the full validation reports it on save.
    @Test
    fun hasRequiredFields_ignoresFormatsAndLengths() {
        assertThat(RecipeValidation.hasRequiredFields(name = "a".repeat(maxName + 1), link = "not a link", note = "")).isTrue()
    }

    @Test
    fun validate_isValidWithoutLink_whenOnlyNoteIsGiven() {
        val result = validate(link = "   ", note = "Pola sata")

        assertThat(
            result,
        ).isEqualTo(
            RecipeValidationResult.Valid(
                draft = RecipeDraft(name = "Sarma", link = null, note = "Pola sata", category = RecipeCategory.Savory),
            ),
        )
    }

    @Test
    fun validate_isValidWithoutNote_whenOnlyLinkIsGiven() {
        val result = validate(link = "https://kuhar.hr", note = " \t ")

        assertThat(result).isEqualTo(
            RecipeValidationResult.Valid(
                draft = RecipeDraft(name = "Sarma", link = "https://kuhar.hr", note = null, category = RecipeCategory.Savory),
            ),
        )
    }

    @Test
    fun validate_countsNameLengthAfterTrimming() {
        val name = "a".repeat(maxName)

        val result = validate(name = "  $name ")

        assertThat(
            result,
        ).isEqualTo(
            RecipeValidationResult.Valid(
                draft = RecipeDraft(name = name, link = null, note = "Pola sata", category = RecipeCategory.Savory),
            ),
        )
    }

    @Test
    fun validate_acceptsNoteOfMaxLength() {
        val note = "a".repeat(maxNote)

        val result = validate(note = note)

        assertThat(
            result,
        ).isEqualTo(
            RecipeValidationResult.Valid(draft = RecipeDraft(name = "Sarma", link = null, note = note, category = RecipeCategory.Savory)),
        )
    }

    @Test
    fun validate_acceptsLinkOfMaxLengthAfterNormalization() {
        val link = linkWithoutSchemeNormalizedTo(maxLink)

        val result = validate(link = link)

        assertThat(result).isEqualTo(
            RecipeValidationResult.Valid(
                draft = RecipeDraft(name = "Sarma", link = "https://$link", note = "Pola sata", category = RecipeCategory.Savory),
            ),
        )
    }

    @Test
    fun normalizeLink_prependsHttps_whenLinkHasNoScheme() =
        assertThat(RecipeValidation.normalizeLink("coolinarika.com/recept/sarma")).isEqualTo("https://coolinarika.com/recept/sarma")

    @Test
    fun normalizeLink_lowercasesOnlyTheScheme() =
        assertThat(RecipeValidation.normalizeLink("HTTPS://Kuhar.hr")).isEqualTo("https://Kuhar.hr")

    @Test
    fun normalizeLink_keepsHttpPortPathQueryAndFragment() =
        assertThat(RecipeValidation.normalizeLink("http://ab.cd:8080/x?y=1#z")).isEqualTo("http://ab.cd:8080/x?y=1#z")

    @Test
    fun normalizeLink_acceptsNonAsciiDomainsAndLongTopLevelDomains() {
        assertThat(RecipeValidation.normalizeLink("čokolada.hr")).isEqualTo("https://čokolada.hr")
        assertThat(RecipeValidation.normalizeLink("www.example")).isEqualTo("https://www.example")
    }

    @Test
    fun normalizeLink_producesOnlyLinksTheFirestoreRulesAccept() {
        val links =
            listOf(
                "coolinarika.com/recept/sarma",
                "HTTPS://Kuhar.hr",
                "Http://ab.cd:8080/x?y=1#z",
                "čokolada.hr",
                "www.example",
                "  recepti.com/torta?vrsta=čoko  ",
                linkWithoutSchemeNormalizedTo(maxLink),
            ).map { RecipeValidation.normalizeLink(it) }

        assertThat(links.filter { it == null || RULES_LINK_PATTERN.matches(it).not() }).isEmpty()
    }

    // region Error handling

    @Test
    fun hasRequiredFields_isFalse_whenNameIsBlank() {
        assertThat(RecipeValidation.hasRequiredFields(name = " \t ", link = "kuhar.hr", note = "Pola sata")).isFalse()
    }

    @Test
    fun hasRequiredFields_isFalse_whenLinkAndNoteAreBlank() {
        assertThat(RecipeValidation.hasRequiredFields(name = "Sarma", link = "  ", note = "\n ")).isFalse()
    }

    @Test
    fun validate_rejectsName_whenItIsBlank() = assertThat(validate(name = " \n ")).isEqualTo(invalid(RecipeValidationError.NameBlank))

    @Test
    fun validate_rejectsName_whenItIsLongerThanTheLimitAfterTrimming() =
        assertThat(validate(name = " " + "a".repeat(maxName + 1) + " ")).isEqualTo(invalid(RecipeValidationError.NameTooLong))

    @Test
    fun validate_requiresLinkOrNote_whenBothAreBlank() =
        assertThat(validate(link = "  ", note = "\n")).isEqualTo(invalid(RecipeValidationError.LinkOrNoteRequired))

    @Test
    fun validate_rejectsNote_whenItIsLongerThanTheLimit() =
        assertThat(validate(note = "a".repeat(maxNote + 1))).isEqualTo(invalid(RecipeValidationError.NoteTooLong))

    @Test
    fun validate_rejectsLink_whenItIsInvalid() =
        assertThat(validate(link = "javascript:alert(1)")).isEqualTo(invalid(RecipeValidationError.LinkInvalid))

    // The input fits the limit, but not once `https://` is prepended.
    @Test
    fun validate_rejectsLink_whenItIsLongerThanTheLimitAfterNormalization() {
        val link = linkWithoutSchemeNormalizedTo(maxLink + 1)

        val result = validate(link = link)

        assertThat(link.length <= maxLink).isTrue()
        assertThat(result).isEqualTo(invalid(RecipeValidationError.LinkTooLong))
    }

    @Test
    fun validate_reportsEveryError_whenSeveralFieldsAreInvalid() =
        assertThat(validate(name = "", link = "ftp://x.com", note = "a".repeat(maxNote + 1)))
            .isEqualTo(invalid(RecipeValidationError.NameBlank, RecipeValidationError.LinkInvalid, RecipeValidationError.NoteTooLong))

    @Test
    fun normalizeLink_rejectsSchemesOtherThanHttp() = assertThat(rejected("ftp://x.com", "javascript:alert(1)", "mailto:a@b.com")).isEmpty()

    @Test
    fun normalizeLink_rejectsLinksWithoutAWebDomain() =
        assertThat(rejected("https://", "localhost", "http://a.b", "192.168.0.1", "user@host.com", "")).isEmpty()

    @Test
    fun normalizeLink_rejectsWhitespaceInsideTheLink() = assertThat(rejected("ex ample.com", "kuhar.hr/a b")).isEmpty()

    @Test
    fun normalizeLink_rejectsLabelsStartingOrEndingWithAHyphen() = assertThat(rejected("-a.com", "a-.com", "ok.-a.com")).isEmpty()

    // endregion
}
