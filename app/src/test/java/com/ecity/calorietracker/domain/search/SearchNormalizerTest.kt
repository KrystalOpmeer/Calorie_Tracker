package com.ecity.calorietracker.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchNormalizerTest {

    @Test fun `lowercases and strips punctuation`() {
        assertEquals("chicken 65 dry", SearchNormalizer.normalize("Chicken-65 (Dry)!"))
        assertEquals("tea coffee", SearchNormalizer.normalize("  Tea / coffee "))
    }

    @Test fun `maps every spelling variant`() {
        val cases = mapOf(
            "Idly" to "idli",
            "Masala Dosai" to "masala dosa",
            "Kerala Porotta" to "kerala parotta",
            "Parota" to "parotta",
            "Porota" to "parotta",
            "Aloo Gobhi" to "aloo gobi",
            "Chapathi" to "chapati",
            "Chappathi" to "chapati",
            "Daal Tadka" to "dal tadka",
            "Chicken Biriyani" to "chicken biryani",
            "Kheema Pav" to "keema pav",
            "Sambhar" to "sambar",
        )
        cases.forEach { (input, expected) -> assertEquals(input, expected, SearchNormalizer.normalize(input)) }
    }

    @Test fun `variants are matched as whole words only`() {
        // "idlyx" is not a variant, and "daal" inside another word is not rewritten
        assertEquals("idlyx madaal", SearchNormalizer.normalize("Idlyx Madaal"))
    }

    @Test fun `fts query makes every word a prefix term`() {
        assertEquals("masa* do*", SearchNormalizer.buildFtsQuery("masa do"))
        assertEquals("masa* do*", SearchNormalizer.buildFtsQuery("  Masa,   DO "))
    }

    @Test fun `fts query applies variants`() {
        assertEquals("idli* sambar*", SearchNormalizer.buildFtsQuery("idly sambhar"))
    }

    @Test fun `fts query neutralises query syntax characters`() {
        assertEquals("a* b* c*", SearchNormalizer.buildFtsQuery("\"a\" -b c:"))
        assertEquals("near* or* and*", SearchNormalizer.buildFtsQuery("NEAR OR AND"))
    }

    @Test fun `blank or punctuation-only query gives null`() {
        assertNull(SearchNormalizer.buildFtsQuery(""))
        assertNull(SearchNormalizer.buildFtsQuery("   "))
        assertNull(SearchNormalizer.buildFtsQuery("*()-\""))
    }

    @Test fun `fts query caps word count`() {
        val query = SearchNormalizer.buildFtsQuery("a b c d e f g h i j")
        assertEquals(8, query?.split(" ")?.size)
    }
}
