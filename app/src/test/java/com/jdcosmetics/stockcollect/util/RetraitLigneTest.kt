package com.jdcosmetics.stockcollect.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TASK-29 : quand le « − » d'une ligne de brouillon devient la corbeille « Retirer <produit> »
 * ([moinsRetireLaLigne]), jugé sur la valeur affichée, frappe comprise ([quantiteAffichee]).
 */
class RetraitLigneTest {

    @Test
    fun `au dernier pas le moins retire la ligne`() {
        assertTrue(moinsRetireLaLigne(1.0, minimum = 0.0, pas = 1.0))
        assertTrue(moinsRetireLaLigne(0.5, minimum = 0.0, pas = 1.0))
        assertTrue(moinsRetireLaLigne(0.001, minimum = 0.0, pas = 1.0))
        // Une ligne à 0 (comptée absente au clavier) se retire aussi, sans « − » mort.
        assertTrue(moinsRetireLaLigne(0.0, minimum = 0.0, pas = 1.0))
    }

    @Test
    fun `au-dessus du dernier pas le moins reste un moins`() {
        assertFalse(moinsRetireLaLigne(2.0, minimum = 0.0, pas = 1.0))
        assertFalse(moinsRetireLaLigne(1.001, minimum = 0.0, pas = 1.0))
        assertFalse(moinsRetireLaLigne(1.5, minimum = 0.0, pas = 1.0))
    }

    @Test
    fun `la derive des doubles ne cache pas la corbeille`() {
        // 0.1 + 0.2 + 0.7 = 1.0000000000000002 : normalisé avant d'être comparé.
        assertTrue(moinsRetireLaLigne(0.1 + 0.2 + 0.7, minimum = 0.0, pas = 1.0))
        assertTrue(moinsRetireLaLigne(1.5, minimum = 0.0, pas = 1.5))
    }

    @Test
    fun `la valeur affichee suit la frappe seulement si le champ est edite`() {
        assertEquals(5.0, quantiteAffichee("1", quantiteEnBase = 5.0, modifiee = false), 0.0)
        assertEquals(1.0, quantiteAffichee("1", quantiteEnBase = 5.0, modifiee = true), 0.0)
        assertEquals(1.25, quantiteAffichee("1.25", quantiteEnBase = 5.0, modifiee = true), 0.0)
        // Champ vidé pendant la frappe : la quantité en base, pas un retrait implicite.
        assertEquals(5.0, quantiteAffichee("", quantiteEnBase = 5.0, modifiee = true), 0.0)
        assertEquals(5.0, quantiteAffichee(".", quantiteEnBase = 5.0, modifiee = true), 0.0)
    }

    @Test
    fun `taper 3 sur une ligne a 1 rend le moins`() {
        val affichee = quantiteAffichee("3", quantiteEnBase = 1.0, modifiee = true)
        assertFalse(moinsRetireLaLigne(affichee, minimum = 0.0, pas = 1.0))
    }
}
