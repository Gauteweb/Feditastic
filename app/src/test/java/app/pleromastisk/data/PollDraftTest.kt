package app.pleromastisk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PollDraftTest {
    @Test
    fun `tomme alternativer sendes ikke`() {
        val p = PollDraft(listOf(" Ja ", "", "Nei"))
        assertEquals(listOf("Ja", "Nei"), p.filled)
        assertTrue(p.valid)
    }

    @Test
    fun `ma ha to ulike alternativer`() {
        assertFalse(PollDraft().valid)
        assertFalse(PollDraft(listOf("Ja", " ")).valid)
        assertFalse(PollDraft(listOf("Ja", "Nei", "Ja ")).valid)
        assertTrue(PollDraft(listOf("Ja", "Nei", "Ja ")).hasDuplicates)
    }
}
