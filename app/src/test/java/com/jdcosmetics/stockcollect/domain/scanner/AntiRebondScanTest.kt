package com.jdcosmetics.stockcollect.domain.scanner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lectures répétées de la caméra (TASK-25). */
class AntiRebondScanTest {

    private val antiRebond = AntiRebondScan(delaiMs = 2_000)

    @Test
    fun `le meme code relu pendant le delai est ignore`() {
        assertTrue(antiRebond.accepter("123", 10_000))
        assertFalse(antiRebond.accepter("123", 10_033))
        assertFalse(antiRebond.accepter("123", 11_999))
    }

    @Test
    fun `le meme code passe de nouveau apres le delai`() {
        assertTrue(antiRebond.accepter("123", 10_000))
        assertTrue(antiRebond.accepter("123", 12_000))
    }

    @Test
    fun `un code different passe tout de suite`() {
        assertTrue(antiRebond.accepter("123", 10_000))
        assertTrue(antiRebond.accepter("456", 10_010))
        // …et le premier redevient « nouveau » une fois un autre lu.
        assertTrue(antiRebond.accepter("123", 10_020))
    }

    @Test
    fun `le delai repart des lectures acceptees seulement`() {
        assertTrue(antiRebond.accepter("123", 10_000))
        assertFalse(antiRebond.accepter("123", 11_500))   // ignorée : ne prolonge pas le délai
        assertTrue(antiRebond.accepter("123", 12_000))
    }

    @Test
    fun `reinitialiser laisse passer le meme code`() {
        assertTrue(antiRebond.accepter("123", 10_000))
        antiRebond.reinitialiser()
        assertTrue(antiRebond.accepter("123", 10_100))
    }

    @Test
    fun `une horloge qui recule ne bloque pas le code`() {
        assertTrue(antiRebond.accepter("123", 10_000))
        assertTrue(antiRebond.accepter("123", 9_000))
    }
}
