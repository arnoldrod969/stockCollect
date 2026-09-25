package com.jdcosmetics.stockcollect.domain.service

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

/**
 * `num_document` des pré-commandes (SPEC §2.1), contre le motif de `validation/document.py` :
 * `^CMD-[A-Z0-9]+-[A-Z0-9]+-(\d{8})-\d{4}$`, date réelle, 50 caractères au plus.
 */
class NumeroDocumentTest {

    private val jour = LocalDate.of(2026, 9, 8)

    @Test
    fun `exemple de la SPEC`() {
        val prefixe = NumeroDocument.prefixe("22020104", "T2", jour)
        assertEquals("CMD-22020104-T2-20260908-", prefixe)
        assertEquals("CMD-22020104-T2-20260908-0007", NumeroDocument.formater(prefixe, 7))
        assertTrue(NumeroDocument.estBienForme("CMD-22020104-T2-20260908-0007"))
    }

    @Test
    fun `identifiant de tablette et code magasin passes en majuscules`() {
        assertEquals(
            "CMD-220301A1-T2-20260908-",
            NumeroDocument.prefixe(" 220301a1 ", "t2 ", jour)
        )
    }

    @Test
    fun `compteur sur 4 chiffres, en chiffres latins meme sous une locale arabe`() {
        val avant = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            val numero = NumeroDocument.formater(NumeroDocument.prefixe("22020104", "T2", jour), 42)
            assertEquals("CMD-22020104-T2-20260908-0042", numero)
            assertTrue(NumeroDocument.estBienForme(numero))
        } finally {
            Locale.setDefault(avant)
        }
    }

    @Test
    fun `compteur suivant repart a 1 et plafonne a 9999`() {
        assertEquals(1, NumeroDocument.compteurSuivant(null))
        assertEquals(8, NumeroDocument.compteurSuivant(7))
        assertEquals(9999, NumeroDocument.compteurSuivant(9998))
        assertNull(NumeroDocument.compteurSuivant(9999))
    }

    @Test
    fun `motif de l'API`() {
        assertFalse(NumeroDocument.estBienForme("CMD-22020104-t2-20260908-0007"))   // minuscule
        assertFalse(NumeroDocument.estBienForme("CMD-22020104-T-2-20260908-0007"))  // tiret en trop
        assertFalse(NumeroDocument.estBienForme("CMD-22020104-T2-20260908-007"))    // 3 chiffres
        assertFalse(NumeroDocument.estBienForme("CMD-22020104-T2-2026098-0007"))    // date courte
        assertFalse(NumeroDocument.estBienForme("CMD--T2-20260908-0007"))           // magasin vide
        assertFalse(NumeroDocument.estBienForme("INV-22020104-T2-20260908-0007"))
        assertFalse(NumeroDocument.estBienForme("CMD-22020104-T2-20260908-0007 "))
    }

    @Test
    fun `date du calendrier verifiee comme strptime`() {
        assertFalse(NumeroDocument.estBienForme("CMD-22020104-T2-20260231-0001"))   // 31 février
        assertFalse(NumeroDocument.estBienForme("CMD-22020104-T2-20261301-0001"))   // mois 13
        assertTrue(NumeroDocument.estBienForme("CMD-22020104-T2-20280229-0001"))    // bissextile
    }

    @Test
    fun `50 caracteres au plus`() {
        val long = "CMD-" + "A".repeat(10) + "-" + "B".repeat(21) + "-20260908-0001"
        assertEquals(50, long.length)
        assertTrue(NumeroDocument.estBienForme(long))
        val tropLong = "CMD-" + "A".repeat(10) + "-" + "B".repeat(22) + "-20260908-0001"
        assertFalse(NumeroDocument.estBienForme(tropLong))
    }

    @Test
    fun `reglages valides`() {
        assertNull(NumeroDocument.problemeReglages("22020104", "T2"))
        assertNull(NumeroDocument.problemeReglages("220301A1", "t2"))
    }

    @Test
    fun `reglages manquants ou invalides refuses avec un message`() {
        assertNotNull(NumeroDocument.problemeReglages("", "T2"))
        val sansTablette = NumeroDocument.problemeReglages("22020104", "  ")
        assertNotNull(sansTablette)
        assertTrue(sansTablette!!, sansTablette.contains("Paramètres"))
        assertNotNull(NumeroDocument.problemeReglages("22020104", "tablette-2"))
        assertNotNull(NumeroDocument.problemeReglages("22020104", "T 2"))
        assertNotNull(NumeroDocument.problemeReglages("22020104", "TÉ2"))
        assertNotNull(NumeroDocument.problemeReglages("2202 0104", "T2"))
        assertNotNull(NumeroDocument.problemeReglages("22020104", "T".repeat(25)))
    }
}
