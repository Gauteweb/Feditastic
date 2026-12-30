package app.pleromastisk

import app.pleromastisk.data.Account
import app.pleromastisk.data.Status
import app.pleromastisk.data.Tag
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiaryReminderTest {
    private fun at(s: String) = ZonedDateTime.parse("$s[Europe/Oslo]")
    private val me = Account(id = "1")
    private val since = at("2026-12-29T21:00:00+01:00").toInstant().toEpochMilli()
    private fun post(at: String) = Status(id = "p", createdAt = at, account = me)
    private fun posted(s: Status) = hasPostedSince(listOf(s), "1", since)

    @Test fun senereIDag() =
        assertEquals(at("2026-12-30T21:30:00+01:00"), nextDiaryTime(at("2026-12-30T20:00:00+01:00"), 21 * 60 + 30))

    @Test fun passertEllerAkkuratNåGirNesteDag() {
        assertEquals(at("2026-12-31T21:00:00+01:00"), nextDiaryTime(at("2026-12-30T21:00:00+01:00"), 21 * 60))
        assertEquals(at("2027-01-01T00:00:00+01:00"), nextDiaryTime(at("2026-12-31T23:59:00+01:00"), 0))
    }

    @Test fun sammeKlokkeslettNårKlokkenStilles() =
        assertEquals(at("2026-03-29T21:00:00+02:00"), nextDiaryTime(at("2026-03-28T21:00:00+01:00"), 21 * 60))

    @Test fun nyttInnleggTellerGammeltTellerIkke() {
        assertTrue(posted(post("2026-12-30T10:00:00.000Z")))
        assertFalse(posted(post("2026-12-29T19:59:00.000Z")))
        assertFalse(hasPostedSince(emptyList(), "1", since))
    }

    @Test fun medEmneknaggTellerBareInnleggMedDen() {
        val new = post("2026-12-30T10:00:00.000Z")
        assertFalse(hasPostedSince(listOf(new), "1", since, "dagbok"))
        assertFalse(hasPostedSince(listOf(new.copy(tags = listOf(Tag("katt")))), "1", since, "dagbok"))
        assertTrue(hasPostedSince(listOf(new.copy(tags = listOf(Tag("Dagbok")))), "1", since, "dagbok"))
    }

    @Test fun emneknaggenRenses() {
        assertEquals("dagbok", cleanTag("#dagbok "))
        assertEquals("min_år2026", cleanTag("#min_år-2026!"))
    }

    @Test fun delingerOgSvarTilAndreTellerIkke() {
        val new = post("2026-12-30T10:00:00.000Z")
        assertFalse(posted(new.copy(reblog = new)))
        assertFalse(posted(new.copy(inReplyToId = "x", inReplyToAccountId = "2")))
        // Fortsettelse på egen tråd
        assertTrue(posted(new.copy(inReplyToId = "x", inReplyToAccountId = "1")))
    }
}
