package app.pleromastisk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FeedPositionTest {
    private val ids = listOf("110", "105", "101", "99", "95")

    @Test
    fun `finner innlegget man leste`() = assertEquals(2, resumeIndex(ids, "101"))

    @Test
    fun `slettet innlegg gir det neste eldre`() = assertEquals(3, resumeIndex(ids, "100"))

    @Test
    fun `listen nar ikke langt nok`() {
        assertNull(resumeIndex(ids, "90"))
        assertNull(resumeIndex(emptyList(), "90"))
    }

    @Test
    fun `teller bare innlegg som er nyere enn det nyeste sett`() {
        assertEquals(2, unseenCount(ids, "101"))
        assertEquals(0, unseenCount(ids, "110"))
        assertEquals(5, unseenCount(ids, "1"))
        assertEquals(0, unseenCount(ids, null))
    }
}
