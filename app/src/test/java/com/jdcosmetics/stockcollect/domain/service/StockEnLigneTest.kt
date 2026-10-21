package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.remote.LigneStockDistante
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.data.remote.StockDistant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Décisions de la consultation du stock en ligne (TASK-23), sans réseau ni base. */
class StockEnLigneTest {

    private val maintenant = LocalDateTime.of(2026, 10, 20, 16, 0)
    private val arrete = "2026-10-20T14:20:00"

    private fun stock(vararg lignes: LigneStockDistante, arreteLe: String? = arrete) =
        StockDistant(lignes.toList(), arreteLe)

    private fun succes(r: ResultatStockEnLigne): StockConsulte {
        assertTrue("attendu Succes, obtenu $r", r is ResultatStockEnLigne.Succes)
        return (r as ResultatStockEnLigne.Succes).stock
    }

    // --- Mode dépôt ----------------------------------------------------------------------------

    @Test
    fun `depot, nom de l'API puis du catalogue puis aucun`() {
        val s = succes(
            StockEnLigne.depot(
                "22020104", "DEPOT PREVA", "",
                stock(
                    LigneStockDistante("A", 1.0, "22020104", "BAUME"),
                    LigneStockDistante("B", 2.0, "22020104", null),
                    LigneStockDistante("C", 3.0, "22020104", " ")
                ),
                mapOf("A" to "NOM CATALOGUE A", "B" to "NOM CATALOGUE B")
            )
        )
        val parCode = s.toutes.associateBy { it.codeProduit }
        assertEquals("BAUME", parCode.getValue("A").nomProduit)
        assertEquals("NOM CATALOGUE B", parCode.getValue("B").nomProduit)
        assertNull(parCode.getValue("C").nomProduit)
        assertEquals("C", parCode.getValue("C").libelleProduit)
        assertEquals("DEPOT PREVA", s.libelle)
        assertEquals(ModeStockEnLigne.DEPOT, s.mode)
        assertEquals("22020104", s.code)
    }

    @Test
    fun `depot, tri par nom puis code, sans nom en dernier`() {
        val s = succes(
            StockEnLigne.depot(
                "D", null, "",
                stock(
                    LigneStockDistante("3", 1.0, "D", null),
                    LigneStockDistante("2", 1.0, "D", "beta"),
                    LigneStockDistante("1", 1.0, "D", "Beta"),
                    LigneStockDistante("9", 1.0, "D", "ALPHA")
                ),
                emptyMap()
            )
        )
        assertEquals(listOf("9", "1", "2", "3"), s.toutes.map { it.codeProduit })
        // Sans nom au cache, le dépôt garde son code brut.
        assertEquals("D", s.libelle)
    }

    @Test
    fun `zeros masques par defaut, comptes, reaffichables, inconnu n'est pas zero`() {
        val s = succes(
            StockEnLigne.depot(
                "D", null, "",
                stock(
                    LigneStockDistante("A", 0.0, "D", "A"),
                    LigneStockDistante("B", -0.0, "D", "B"),
                    LigneStockDistante("C", null, "D", "C"),
                    LigneStockDistante("E", -3.0, "D", "E"),
                    LigneStockDistante("F", Double.NaN, "D", "F")
                ),
                emptyMap()
            )
        )
        assertEquals(2, s.nbZeros)
        assertEquals(listOf("C", "E", "F"), s.visibles().map { it.codeProduit })
        assertEquals(2, s.zerosMasques())
        assertEquals(5, s.visibles(afficherZeros = true).size)
        assertEquals(0, s.zerosMasques(afficherZeros = true))

        val parCode = s.toutes.associateBy { it.codeProduit }
        assertEquals("inconnu", parCode.getValue("C").quantiteTexte)
        assertNull(parCode.getValue("F").quantite)
        assertEquals("-3", parCode.getValue("E").quantiteTexte)
        assertEquals("0", parCode.getValue("A").quantiteTexte)
    }

    @Test
    fun `depot, lignes sans code produit ecartees et comptees, pas de dedoublonnage`() {
        val s = succes(
            StockEnLigne.depot(
                "D", null, "",
                stock(
                    LigneStockDistante(null, 1.0, "D", "X"),
                    LigneStockDistante("", 1.0, "D", "X"),
                    LigneStockDistante("A", 1.0, "D", "A"),
                    LigneStockDistante("A", 2.0, "D", "A")
                ),
                emptyMap()
            )
        )
        assertEquals(2, s.lignesIgnorees)
        assertEquals(2, s.toutes.size)
    }

    @Test
    fun `depot regle signale`() {
        val regle = succes(StockEnLigne.depot("D", null, "D", stock(LigneStockDistante("A", 1.0)), emptyMap()))
        assertTrue(regle.depotRegle)
        assertTrue(regle.toutes.single().estDepotRegle)
        val autre = succes(StockEnLigne.depot("D", null, "E", stock(LigneStockDistante("A", 1.0)), emptyMap()))
        assertFalse(autre.depotRegle)
        val aucun = succes(StockEnLigne.depot("D", null, "", stock(LigneStockDistante("A", 1.0)), emptyMap()))
        assertFalse(aucun.depotRegle)
    }

    @Test
    fun `depot vide est un message distinct d'une erreur`() {
        assertEquals(
            ResultatStockEnLigne.Vide(ModeStockEnLigne.DEPOT, "X1", StockEnLigne.MESSAGE_VIDE_DEPOT, arrete),
            StockEnLigne.depot("X1", null, "", stock(), emptyMap())
        )
        assertEquals("Aucun stock connu pour ce dépôt dans Nirgescom.", StockEnLigne.MESSAGE_VIDE_DEPOT)
    }

    @Test
    fun `depot aux lignes toutes inexploitables est un echec`() {
        val r = StockEnLigne.depot("D", null, "", stock(LigneStockDistante(null, 1.0)), emptyMap())
        assertEquals(ResultatStockEnLigne.Echec(StockEnLigne.MESSAGE_ILLISIBLE), r)
    }

    @Test
    fun `codes sans nom, distincts, sans code vide`() {
        assertEquals(
            listOf("B", "C"),
            StockEnLigne.codesSansNom(
                listOf(
                    LigneStockDistante("A", 1.0, "D", "a"),
                    LigneStockDistante("B", 1.0, "D", null),
                    LigneStockDistante("B", 1.0, "E", null),
                    LigneStockDistante("C", 1.0, "D", ""),
                    LigneStockDistante(null, 1.0, "D", null)
                )
            )
        )
    }

    // --- Mode article --------------------------------------------------------------------------

    @Test
    fun `article, une ligne par depot, tri quantite decroissante puis nom du depot`() {
        val s = succes(
            StockEnLigne.article(
                "1001", null, "D2",
                stock(
                    LigneStockDistante("1001", 5.0, "D1", "CREME"),
                    LigneStockDistante("1001", null, "D2", "CREME"),
                    LigneStockDistante("1001", 12.0, "D3", "CREME"),
                    LigneStockDistante("1001", 5.0, "D4", "CREME"),
                    LigneStockDistante("1001", -2.0, "D5", "CREME")
                ),
                mapOf("D1" to "ZOO", "D2" to "PREVA", "D4" to "AKWA", "D5" to null)
            )
        )
        assertEquals(listOf("D3", "D4", "D1", "D5", "D2"), s.toutes.map { it.codeMagasin })
        val parDepot = s.toutes.associateBy { it.codeMagasin }
        assertEquals("AKWA", parDepot.getValue("D4").libelleDepot)
        // Dépôt absent du cache, ou sans nom : son code brut.
        assertEquals("D3", parDepot.getValue("D3").libelleDepot)
        assertEquals("D5", parDepot.getValue("D5").libelleDepot)
        assertTrue(parDepot.getValue("D2").estDepotRegle)
        assertEquals(1, s.toutes.count { it.estDepotRegle })
        assertEquals("inconnu", parDepot.getValue("D2").quantiteTexte)
        assertEquals("CREME", s.libelle)
        assertEquals(ModeStockEnLigne.ARTICLE, s.mode)
    }

    @Test
    fun `article, nom du catalogue en repli, code sinon`() {
        val avecCatalogue = succes(
            StockEnLigne.article("1001", "NOM LOCAL", "", stock(LigneStockDistante("1001", 1.0, "D1", null)), emptyMap())
        )
        assertEquals("NOM LOCAL", avecCatalogue.libelle)
        assertEquals("NOM LOCAL", avecCatalogue.toutes.single().nomProduit)

        val sansNom = succes(
            StockEnLigne.article("1001", null, "", stock(LigneStockDistante("1001", 1.0, "D1", null)), emptyMap())
        )
        assertEquals("1001", sansNom.libelle)
        assertNull(sansNom.toutes.single().nomProduit)
    }

    @Test
    fun `article, zeros masques et lignes sans depot ecartees`() {
        val s = succes(
            StockEnLigne.article(
                "1001", null, "",
                stock(
                    LigneStockDistante("1001", 0.0, "D1"),
                    LigneStockDistante("1001", 3.0, "D2"),
                    LigneStockDistante("1001", 3.0, null)
                ),
                emptyMap()
            )
        )
        assertEquals(1, s.lignesIgnorees)
        assertEquals(listOf("D2"), s.visibles().map { it.codeMagasin })
        assertEquals(1, s.zerosMasques())
    }

    @Test
    fun `article vide est un message distinct`() {
        assertEquals(
            ResultatStockEnLigne.Vide(ModeStockEnLigne.ARTICLE, "ZZZ", StockEnLigne.MESSAGE_VIDE_ARTICLE, null),
            StockEnLigne.article("ZZZ", null, "", stock(arreteLe = " "), emptyMap())
        )
        assertEquals("Aucun stock connu pour cet article dans Nirgescom.", StockEnLigne.MESSAGE_VIDE_ARTICLE)
    }

    // --- Divers --------------------------------------------------------------------------------

    @Test
    fun `arrete_le expose et mis en forme`() {
        val s = succes(StockEnLigne.depot("D", null, "", stock(LigneStockDistante("A", 1.0)), emptyMap()))
        assertEquals(arrete, s.arreteLe)
        assertEquals("Stock Nirgescom arrêté le 20/10 14:20", s.descriptionDate(maintenant))
        assertEquals("Date du stock inconnue", StockEnLigne.descriptionDate(null, maintenant))
    }

    @Test
    fun `code a interroger, jamais vide`() {
        assertNull(StockEnLigne.codeAInterroger(""))
        assertNull(StockEnLigne.codeAInterroger("   "))
        assertEquals("1001", StockEnLigne.codeAInterroger(" 1001 "))
    }

    @Test
    fun `messages d'echec propres a la consultation en ligne`() {
        val refuse = StockEnLigne.messageEchec(ResultatReferentiel.NonAutorise("non"))
        assertFalse(refuse.contains("dépôt"))
        assertTrue(refuse.endsWith("\n\nnon"))
        assertTrue(StockEnLigne.messageEchec(ResultatReferentiel.Injoignable("")).contains("WiFi"))
        assertEquals(
            StockNirgescom.messageEchec(ResultatReferentiel.Indisponible("x")),
            StockEnLigne.messageEchec(ResultatReferentiel.Indisponible("x"))
        )
        assertTrue(StockEnLigne.messageEchec(ResultatReferentiel.Inchange).contains("304"))
        assertEquals(
            ResultatStockEnLigne.Echec(StockEnLigne.messageEchec(ResultatReferentiel.CleRefusee("k"))),
            StockEnLigne.echec(ResultatReferentiel.CleRefusee("k"))
        )
    }

    // --- Nom d'un article hors catalogue (TASK-30) ---------------------------------------------

    @Test
    fun `nom article, lu dans la consultation de tous les depots`() {
        val r = StockEnLigne.article(
            "HORS1", null, "22020104",
            stock(
                LigneStockDistante("HORS1", 3.0, "22020104", null),
                LigneStockDistante("HORS1", 1.0, "220301A1", "BAUME KARITE")
            ),
            emptyMap()
        )
        assertEquals("BAUME KARITE", StockEnLigne.nomArticle(r))
    }

    @Test
    fun `nom article, null sans nom, en echec, vide ou en mode depot`() {
        val sansNom = StockEnLigne.article(
            "HORS1", null, "", stock(LigneStockDistante("HORS1", 3.0, "22020104", " ")), emptyMap()
        )
        assertNull(StockEnLigne.nomArticle(sansNom))
        assertNull(StockEnLigne.nomArticle(ResultatStockEnLigne.Echec("x")))
        assertNull(StockEnLigne.nomArticle(StockEnLigne.article("HORS1", null, "", stock(), emptyMap())))
        val depot = StockEnLigne.depot(
            "22020104", "DEPOT PREVA", "", stock(LigneStockDistante("A", 1.0, "22020104", "BAUME")), emptyMap()
        )
        assertNull(StockEnLigne.nomArticle(depot))
    }
}
