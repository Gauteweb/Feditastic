package app.pleromastisk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MergeNewestTest {
    private fun merge(vararg pages: List<String>, limit: Int = 3) = mergeNewest(pages.toList(), limit) { it }

    @Test fun sammenlignerTallIdErEtterLengde() {
        assertTrue(compareIds("100", "99") > 0)
        assertTrue(compareIds("99", "100") < 0)
        assertEquals(0, compareIds("42", "42"))
    }

    @Test fun fletterNyesteFørstUtenDubletter() {
        // Siden med 8, 5 og 3 er full, men 3 er det eldste innlegget i begge
        assertEquals(listOf("9", "8", "5", "3"), merge(listOf("9", "5"), listOf("8", "5", "3")))
    }

    @Test fun stopperVedSisteInnleggPåEnFullSide() {
        // Side A er full (kan ha flere under 70); side B har eldre innlegg som ellers ville gitt hull
        val a = listOf("100", "90", "70")
        val b = listOf("95", "60", "50")
        assertEquals(listOf("100", "95", "90", "70"), merge(a, b))
    }

    @Test fun tommeSiderGirTomtResultat() {
        assertEquals(emptyList<String>(), merge(emptyList(), emptyList()))
    }
}
