package com.jdcosmetics.stockcollect.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

/** TASK-33.3 : en mode Odoo, l'onglet Stock (stock Nirgescom) disparaît, le reste ne bouge pas. */
class OngletsModeOdooTest {

    @Test
    fun `mode Nirgescom garde les quatre onglets dans l ordre`() {
        assertEquals(Routes.PRINCIPALES, destinationsPrincipales(modeOdoo = false).map { it.route })
    }

    @Test
    fun `mode Odoo retire l onglet Stock seulement`() {
        assertEquals(
            listOf(Routes.ACCUEIL, Routes.SESSIONS, Routes.REGLAGES),
            destinationsPrincipales(modeOdoo = true).map { it.route },
        )
    }
}
