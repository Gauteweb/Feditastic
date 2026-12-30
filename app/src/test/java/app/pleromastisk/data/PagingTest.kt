package app.pleromastisk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PagingTest {
    @Test
    fun `finner neste side uansett rekkefolge`() {
        val next = "<https://a.example/api/v1/mutes?limit=40&max_id=7>; rel=\"next\""
        val prev = "<https://a.example/api/v1/mutes?since_id=9>; rel=\"prev\""
        assertEquals("/api/v1/mutes?limit=40&max_id=7", nextPagePath("$next, $prev"))
        assertEquals("/api/v1/mutes?limit=40&max_id=7", nextPagePath("$prev, $next"))
    }

    @Test
    fun `ingen neste side`() {
        assertNull(nextPagePath(null))
        assertNull(nextPagePath(""))
        assertNull(nextPagePath("<https://a.example/api/v1/mutes?since_id=9>; rel=\"prev\""))
    }

    @Test
    fun `en annen tjener far aldri innloggingen`() {
        assertEquals("/api/v1/blocks?page=2", nextPagePath("<http://evil.example/api/v1/blocks?page=2>; rel=\"next\""))
        assertNull(nextPagePath("<https://evil.example>; rel=\"next\""))
        assertNull(nextPagePath("<@evil.example/api/v1/blocks>; rel=\"next\""))
    }
}
