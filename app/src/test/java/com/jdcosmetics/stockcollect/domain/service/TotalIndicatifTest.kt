package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import org.junit.Assert.*
import org.junit.Test

class TotalIndicatifTest {

    private fun ligne(quantite: Double, prix: Double?) = LigneCollecteEntity(
        idSession = 1, codeProduit = "P", nomProduitSnap = "P", quantite = quantite,
        dateSaisie = "2026-09-08T10:00:00", prixVenteSnap = prix
    )

    @Test
    fun `somme des quantites par prix`() {
        assertEquals(7000.0, totalIndicatif(listOf(ligne(2.0, 2000.0), ligne(1.5, 2000.0)))!!, 0.0)
    }

    @Test
    fun `pas de derive des Double`() {
        assertEquals(0.3, totalIndicatif(listOf(ligne(3.0, 0.1)))!!, 0.0)
    }

    @Test
    fun `aucun prix - pas de total (inventaire, liste vide)`() {
        assertNull(totalIndicatif(listOf(ligne(2.0, null))))
        assertNull(totalIndicatif(emptyList()))
    }

    @Test
    fun `une ligne sans prix ne compte pas`() {
        assertEquals(4000.0, totalIndicatif(listOf(ligne(2.0, 2000.0), ligne(5.0, null)))!!, 0.0)
    }
}
