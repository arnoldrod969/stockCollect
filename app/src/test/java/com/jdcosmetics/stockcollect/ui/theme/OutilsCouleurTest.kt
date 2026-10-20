package com.jdcosmetics.stockcollect.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutilsCouleurTest {

    @Test
    fun `hexadecimal a six chiffres avec ou sans diese`() {
        assertEquals(0xFF185FA5.toInt(), OutilsCouleur.couleurDepuisHex("#185FA5"))
        assertEquals(0xFF185FA5.toInt(), OutilsCouleur.couleurDepuisHex("185fa5"))
        assertEquals(0xFF185FA5.toInt(), OutilsCouleur.couleurDepuisHex("  #185Fa5 "))
    }

    @Test
    fun `forme courte a trois chiffres doublee`() {
        assertEquals(0xFF1188AA.toInt(), OutilsCouleur.couleurDepuisHex("#18A"))
        assertEquals(0xFFFFFFFF.toInt(), OutilsCouleur.couleurDepuisHex("fff"))
    }

    @Test
    fun `saisies invalides refusees`() {
        listOf(
            "", "#", "185FA", "#185FA5A", "#FF185FA5", "#GGGGGG", "185 FA5", "##185FA5",
            "0x185FA5", "rgb(24,95,165)", "#185FA5;",
        ).forEach { assertNull("« $it » aurait dû être refusé", OutilsCouleur.couleurDepuisHex(it)) }
    }

    @Test
    fun `aller retour hexadecimal`() {
        OutilsCouleur.PALETTE_PREDEFINIE.forEach {
            assertEquals(it.argb, OutilsCouleur.couleurDepuisHex(OutilsCouleur.versHex(it.argb)))
        }
        assertEquals("#185FA5", OutilsCouleur.versHex(OutilsCouleur.BLEU_JD))
        assertEquals("#000000", OutilsCouleur.versHex(0x00000000))
    }

    @Test
    fun `palette predefinie bleu JD en tete et sans doublon`() {
        val palette = OutilsCouleur.PALETTE_PREDEFINIE
        assertEquals(OutilsCouleur.BLEU_JD, palette.first().argb)
        assertTrue(palette.size in 6..7)
        assertEquals(palette.size, palette.map { it.argb }.toSet().size)
        assertEquals(palette.size, palette.map { it.nom }.toSet().size)
        palette.forEach { assertEquals("${it.nom} doit être opaque", 0xFF, it.argb ushr 24) }
    }

    @Test
    fun `opaque force l alpha`() {
        assertEquals(0xFF123456.toInt(), OutilsCouleur.opaque(0x00123456))
        assertEquals(0xFF123456.toInt(), OutilsCouleur.opaque(0x80123456.toInt()))
    }

    @Test
    fun `contraste WCAG valeurs de reference`() {
        val noir = 0xFF000000.toInt()
        val blanc = 0xFFFFFFFF.toInt()
        assertEquals(21.0, OutilsCouleur.ratioContraste(noir, blanc), 0.01)
        assertEquals(1.0, OutilsCouleur.ratioContraste(blanc, blanc), 0.0001)
        // #767676 sur blanc : 4,54:1, le gris le plus clair admis pour du texte courant.
        assertEquals(4.54, OutilsCouleur.ratioContraste(0xFF767676.toInt(), blanc), 0.01)
        // Symétrique.
        assertEquals(
            OutilsCouleur.ratioContraste(OutilsCouleur.BLEU_JD, blanc),
            OutilsCouleur.ratioContraste(blanc, OutilsCouleur.BLEU_JD),
            0.0,
        )
    }

    @Test
    fun `texte blanc lisible sur le bleu JD`() {
        assertTrue(OutilsCouleur.ratioContraste(OutilsCouleur.BLEU_JD, 0xFFFFFFFF.toInt()) >= 4.5)
    }
}
