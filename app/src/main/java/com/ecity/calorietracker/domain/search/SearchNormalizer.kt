package com.ecity.calorietracker.domain.search

/**
 * Normalises food names and user queries so that common spelling variants
 * ("idly", "dosai", "porotta", ...) all meet in the same search terms.
 *
 * Pure Kotlin, no Android dependencies.
 */
object SearchNormalizer {

    /** Whole-word spelling variants mapped to the canonical spelling. */
    val VARIANTS: Map<String, String> = mapOf(
        "idly" to "idli",
        "dosai" to "dosa",
        "porotta" to "parotta",
        "parota" to "parotta",
        "porota" to "parotta",
        "gobhi" to "gobi",
        "chapathi" to "chapati",
        "chappathi" to "chapati",
        "daal" to "dal",
        "biriyani" to "biryani",
        "kheema" to "keema",
        "sambhar" to "sambar",
    )

    /** Maximum number of words turned into FTS terms; guards against pathological input. */
    private const val MAX_QUERY_WORDS = 8

    private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

    /** Lowercase, strip punctuation, collapse whitespace, map spelling variants. */
    fun normalize(text: String): String = words(text).joinToString(" ")

    /** The normalised words of [text], in order. */
    fun words(text: String): List<String> =
        text.lowercase()
            .split(NON_WORD)
            .filter { it.isNotEmpty() }
            .map { VARIANTS[it] ?: it }

    /**
     * Builds an FTS4 MATCH expression where every query word becomes a prefix term:
     * "masa do" -> "masa* do*". Returns null when the query has no searchable words.
     */
    fun buildFtsQuery(query: String): String? {
        val terms = words(query)
            // FTS4's default tokenizer only splits on ASCII; keep terms to plain tokens so no
            // character can be read as query syntax (quotes, '-', ':', '^', ...).
            .map { word -> word.filter { it.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }
            .take(MAX_QUERY_WORDS)
        if (terms.isEmpty()) return null
        return terms.joinToString(" ") { "$it*" }
    }
}
