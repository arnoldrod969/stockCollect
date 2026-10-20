package com.jdcosmetics.stockcollect.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Filtre de frappe et séparateur décimal de `StepperQuantite` (TASK-25). La décision d'écriture,
 * [quantiteAEcrire], est couverte par `LignesCollecteAdapterTest`.
 */
class SaisieQuantiteTest {

    @Test
    fun `la virgule decimale devient un point`() {
        assertEquals("2.5", normaliserSaisieDecimale("2,5"))
        assertEquals("2.5", normaliserSaisieDecimale(" 2.5 "))
        assertEquals(2.5, quantiteAEcrire(normaliserSaisieDecimale("2,5"), 3.0, modifiee = true)!!, 0.0)
    }

    @Test
    fun `les saisies en cours de frappe sont acceptees`() {
        listOf("", "0", "12", "12.", "12,", "1.2", "1,25", "1.250", "1234567", ".5").forEach {
            assertTrue(it, saisieQuantiteAcceptable(it))
        }
    }

    @Test
    fun `une frappe qui ne donne plus une quantite est refusee`() {
        listOf(
            "12345678",        // 8 chiffres : un code-barres de douchette, pas une quantité
            "1.2345",          // plus de 3 décimales
            "1.2.3", "1,2,3",  // deux séparateurs
            "-1", "1e3", "abc", "12a", " 1",
        ).forEach { assertFalse(it, saisieQuantiteAcceptable(it)) }
    }

    @Test
    fun `une saisie acceptee mais incomplete n ecrit rien`() {
        // « . » seul passe le filtre (on peut taper « .5 ») mais n'est pas une quantité.
        assertEquals(null, quantiteAEcrire(normaliserSaisieDecimale("."), 3.0, modifiee = true))
        assertEquals(12.0, quantiteAEcrire(normaliserSaisieDecimale("12,"), 3.0, modifiee = true)!!, 0.0)
    }
}
