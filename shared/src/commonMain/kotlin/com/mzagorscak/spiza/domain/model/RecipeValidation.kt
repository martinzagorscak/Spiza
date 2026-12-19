package com.mzagorscak.spiza.domain.model

private const val DEFAULT_LINK_SCHEME = "https"

/** Any scheme followed by `://`; matched case-insensitively so `HTTPS://` is recognised as a scheme rather than a host. */
private val SCHEME_PREFIX = Regex("^([a-zA-Z][a-zA-Z0-9+.-]*)://")

private val ALLOWED_SCHEMES = setOf("http", "https")

/**
 * A normalized link (lowercase scheme already applied):
 * - `https?://` — the only schemes the app opens;
 * - one or more labels followed by a dot: letters (any script, so `čokolada.hr` is fine) or digits, with inner hyphens,
 *   at most 63 characters, never starting or ending with a hyphen;
 * - a top-level domain of at least two letters — a dot is required, so `localhost` and bare words are rejected;
 * - an optional port, then an optional path, query or fragment (anything without whitespace).
 * No user info (`user@host`) and no IP addresses: recipe links point at websites.
 */
private val LINK_PATTERN =
    Regex(
        "^https?://" +
            "(?:[\\p{L}\\d](?:[\\p{L}\\d-]{0,61}[\\p{L}\\d])?\\.)+" +
            "\\p{L}{2,}" +
            "(?::\\d{1,5})?" +
            "(?:[/?#]\\S*)?$",
    )

/**
 * Turns raw editor input into a [RecipeDraft]. Must never be more lenient than `firestore.rules`
 * (name ≤ 100, link ≤ 2048 matching `https?://[^\s]+`, note ≤ 3000, link or note required): Kotlin `length` and the rules'
 * `size()` both count UTF-16 units (pinned by the non-ASCII length tests in firestore-tests), so the limits match exactly.
 */
object RecipeValidation {
    fun validate(
        name: String,
        link: String,
        note: String,
        category: RecipeCategory,
        maxNameLength: Int,
        maxLinkLength: Int,
        maxNoteLength: Int,
    ): RecipeValidationResult {
        val errors = mutableSetOf<RecipeValidationError>()

        val trimmedName = name.trim()
        when {
            trimmedName.isEmpty() -> errors += RecipeValidationError.NameBlank
            trimmedName.length > maxNameLength -> errors += RecipeValidationError.NameTooLong
        }

        val trimmedLink = link.trim().ifEmpty { null }
        val normalizedLink = trimmedLink?.let(::normalizeLink)
        when {
            trimmedLink == null -> Unit
            normalizedLink == null -> errors += RecipeValidationError.LinkInvalid
            normalizedLink.length > maxLinkLength -> errors += RecipeValidationError.LinkTooLong
        }

        val trimmedNote = note.trim().ifEmpty { null }
        if (trimmedNote != null && trimmedNote.length > maxNoteLength) errors += RecipeValidationError.NoteTooLong

        if (trimmedLink == null && trimmedNote == null) errors += RecipeValidationError.LinkOrNoteRequired

        return if (errors.isEmpty()) {
            RecipeValidationResult.Valid(
                draft = RecipeDraft(
                    name = trimmedName,
                    link = normalizedLink,
                    note = trimmedNote,
                    category = category,
                ),
            )
        } else {
            RecipeValidationResult.Invalid(errors = errors)
        }
    }

    /**
     * The basic shape a recipe needs before saving is worth trying: a non-blank name and a non-blank link or note. Formats and
     * lengths are left to [validate], which runs on save and marks the fields.
     */
    fun hasRequiredFields(
        name: String,
        link: String,
        note: String,
    ): Boolean = name.isNotBlank() && (link.isNotBlank() || note.isNotBlank())

    /**
     * Returns [link] with a lowercase `http`/`https` scheme (`https://` is prepended when it has none), or null when it is not
     * a web link. Input without `://` gets `https://` first, so `javascript:` or `mailto:` end up with an invalid host and are
     * rejected too. The length is not checked here.
     */
    fun normalizeLink(link: String): String? {
        val trimmed = link.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        val scheme = SCHEME_PREFIX.find(trimmed)?.groupValues?.get(1)
        val normalized =
            if (scheme == null) {
                "$DEFAULT_LINK_SCHEME://$trimmed"
            } else {
                val lowercaseScheme = scheme.lowercase()
                if (lowercaseScheme !in ALLOWED_SCHEMES) return null
                lowercaseScheme + trimmed.substring(scheme.length)
            }
        return normalized.takeIf { LINK_PATTERN.matches(it) }
    }
}
