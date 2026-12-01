package com.jdcosmetics.stockcollect.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Test

class RedimensionnementLogoTest {

    @Test
    fun `petite image ni echantillonnee ni agrandie`() {
        assertEquals(1, RedimensionnementLogo.facteurEchantillonnage(200, 100))
        assertEquals(200 to 100, RedimensionnementLogo.dimensionsCibles(200, 100))
        assertEquals(512 to 512, RedimensionnementLogo.dimensionsCibles(512, 512))
    }

    @Test
    fun `facteur garde au moins la taille cible`() {
        // 4000 px : /4 = 1000 ≥ 512, /8 = 500 < 512 → 4.
        assertEquals(4, RedimensionnementLogo.facteurEchantillonnage(4000, 3000))
        assertEquals(2, RedimensionnementLogo.facteurEchantillonnage(1024, 10))
        assertEquals(1, RedimensionnementLogo.facteurEchantillonnage(1023, 10))
        assertEquals(1, RedimensionnementLogo.facteurEchantillonnage(513, 513))
    }

    @Test
    fun `dimensions finales proportionnelles et bornees`() {
        assertEquals(512 to 384, RedimensionnementLogo.dimensionsCibles(1000, 750))
        assertEquals(384 to 512, RedimensionnementLogo.dimensionsCibles(750, 1000))
        assertEquals(512 to 1, RedimensionnementLogo.dimensionsCibles(5000, 2))
    }
}
