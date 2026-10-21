package com.jdcosmetics.stockcollect.ui.stock

import com.jdcosmetics.stockcollect.data.db.entity.MagasinEntity
import com.jdcosmetics.stockcollect.domain.service.LigneStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ModeStockEnLigne
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AffichageStockTest {

    private fun ligne(code: String, nom: String?, depot: String, nomDepot: String?, q: Double?) =
        LigneStockEnLigne(code, nom, depot, nomDepot, q, estDepotRegle = false)

    @Test
    fun `inconnu n'est jamais zero, negatif tel quel`() {
        assertEquals("inconnu", AffichageStock.quantite(null))
        assertEquals("0", AffichageStock.quantite(0.0))
        assertEquals("-3", AffichageStock.quantite(-3.0))
        assertEquals("1.25", AffichageStock.quantite(1.25))
        assertTrue(AffichageStock.estNegative(-0.5))
        assertFalse(AffichageStock.estNegative(null))
        assertFalse(AffichageStock.estNegative(0.0))
    }

    @Test
    fun `filtre mode depot - sur le produit, insensible a la casse`() {
        val lignes = listOf(
            ligne("1001", "SÉRUM ÉCLAT", "D1", null, 3.0),
            ligne("2002", null, "D1", null, 1.0),
            ligne("3003", "LAIT KARITÉ", "D1", null, 0.0),
        )
        assertEquals(listOf("1001"), AffichageStock.filtrer(lignes, ModeStockEnLigne.DEPOT, "sérum").map { it.codeProduit })
        assertEquals(listOf("2002"), AffichageStock.filtrer(lignes, ModeStockEnLigne.DEPOT, " 200 ").map { it.codeProduit })
        assertEquals(lignes, AffichageStock.filtrer(lignes, ModeStockEnLigne.DEPOT, "  "))
    }

    @Test
    fun `filtre mode article - sur le depot, nom ou code`() {
        val lignes = listOf(
            ligne("1001", "X", "22020104", "DEPOT GARE", 3.0),
            ligne("1001", "X", "220301A1", null, 1.0),
        )
        assertEquals(1, AffichageStock.filtrer(lignes, ModeStockEnLigne.ARTICLE, "gare").size)
        assertEquals("220301A1", AffichageStock.filtrer(lignes, ModeStockEnLigne.ARTICLE, "a1").single().codeMagasin)
    }

    @Test
    fun `zeros masques et lignes ignorees accordes`() {
        assertEquals("1 article à zéro masqué", AffichageStock.zerosMasques(1, ModeStockEnLigne.DEPOT))
        assertEquals("7 dépôts à zéro masqués", AffichageStock.zerosMasques(7, ModeStockEnLigne.ARTICLE))
        assertEquals("1 ligne incomplète ignorée", AffichageStock.lignesIgnorees(1))
        assertEquals("2 lignes incomplètes ignorées", AffichageStock.lignesIgnorees(2))
    }

    @Test
    fun `depot sans nom consultable par son code, mon depot signale`() {
        val sansNom = MagasinEntity("22020104", null, "")
        assertEquals("22020104", AffichageStock.libelleDepot(sansNom))
        assertEquals("22020104 · sans nom dans Nirgescom · Mon dépôt", AffichageStock.detailDepot(sansNom, "22020104"))
        val nomme = MagasinEntity("D2", "DEPOT SUPER MARCHE PREVA", "")
        assertEquals("DEPOT SUPER MARCHE PREVA", AffichageStock.libelleDepot(nomme))
        assertEquals("D2", AffichageStock.detailDepot(nomme, ""))
    }
}
