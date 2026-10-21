package com.jdcosmetics.stockcollect.domain.service

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Le CSV d'export est lu par un système tiers : ses quantités gardent le format historique
 * (« 12.0 », « 1.25 ») même si l'écran affiche « 12 » et « 1,25 ».
 */
class CsvExportLigneTest {

    @Test
    fun `quantite entiere ecrite avec une decimale`() {
        assertEquals(
            "3600000000011,P1,CREME MAINS 50ML,12.0\r\n",
            ligneCsvExport("3600000000011", "P1", "CREME MAINS 50ML", 12.0),
        )
    }

    @Test
    fun `quantite decimale ecrite au point jusqu a trois decimales`() {
        assertEquals("CB,P2,SERUM,1.25\r\n", ligneCsvExport("CB", "P2", "SERUM", 1.25))
        assertEquals("CB,P2,SERUM,0.125\r\n", ligneCsvExport("CB", "P2", "SERUM", 0.125))
        assertEquals("CB,P2,SERUM,3.3\r\n", ligneCsvExport("CB", "P2", "SERUM", 1.1 + 2.2))
    }

    @Test
    fun `virgules du nom remplacees et code barre vide garde`() {
        assertEquals(
            ",P3,AL-NUAIM WHITE ORCHID 9 9ML,1.0\r\n",
            ligneCsvExport("", "P3", "AL-NUAIM WHITE ORCHID 9,9ML", 1.0),
        )
    }
}
