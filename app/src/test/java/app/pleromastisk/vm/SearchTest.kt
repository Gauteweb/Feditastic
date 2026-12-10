package app.pleromastisk.vm

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    @Test fun skrevetEmneknaggKommerFørst() {
        assertEquals(listOf("nytt", "linux"), withTypedTag("nytt", listOf("linux")))
    }

    @Test fun ingenDuplikatOgTreffFlyttesFørst() {
        assertEquals(listOf("Linux", "linuxqc"), withTypedTag("linux", listOf("linuxqc", "Linux")))
    }

    @Test fun ugyldigNavnLeggesIkkeTil() {
        assertEquals(listOf("a"), withTypedTag("to ord", listOf("a")))
        assertEquals(listOf("a"), withTypedTag("a-b!", listOf("a")))
    }

    @Test fun historikkNyesteFørstUtenDuplikater() {
        assertEquals(listOf("Linux", "#foo"), addToHistory(listOf("#foo", "linux"), " Linux "))
    }

    @Test fun historikkHoldesPåTi() {
        val full = (1..10).map { "s$it" }
        assertEquals(listOf("ny") + full.take(9), addToHistory(full, "ny"))
    }

    @Test fun tomtSøkLagresIkke() {
        assertEquals(listOf("a"), addToHistory(listOf("a"), "  "))
        assertEquals(listOf("a"), addToHistory(listOf("a"), "#"))
    }

    @Test fun støtterNorskeBokstaverOgTall() {
        assertEquals(listOf("høst2026"), withTypedTag("høst2026", emptyList()))
    }
}
