package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.StockEntity
import com.jdcosmetics.stockcollect.data.remote.LigneStockDistante
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.data.remote.StockDistant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Décisions du stock Nirgescom hors ligne (TASK-20), sans réseau ni base. */
class StockNirgescomTest {

    private val maintenant = LocalDateTime.of(2026, 9, 25, 16, 0)

    private fun ok(vararg lignes: LigneStockDistante, arreteLe: String? = "2026-09-25T14:20:00", etag: String? = "\"s-1\"") =
        ResultatReferentiel.Ok(StockDistant(lignes.toList(), arreteLe), etag)

    // --- lignesStock ---------------------------------------------------------------------------

    @Test
    fun `quantites negatives et nulles gardees telles quelles`() {
        val (stock, ignorees) = StockNirgescom.lignesStock(
            listOf(LigneStockDistante("A", -3.0), LigneStockDistante("B", 0.0), LigneStockDistante("C", 12.0))
        )
        assertEquals(listOf(StockEntity("A", -3.0), StockEntity("B", 0.0), StockEntity("C", 12.0)), stock)
        assertEquals(0, ignorees)
    }

    @Test
    fun `ligne sans code ou sans quantite ignoree et comptee, jamais un zero invente`() {
        val (stock, ignorees) = StockNirgescom.lignesStock(
            listOf(
                LigneStockDistante(null, 1.0),
                LigneStockDistante("", 1.0),
                LigneStockDistante("A", null),
                LigneStockDistante("B", Double.NaN),
                LigneStockDistante("C", 5.0)
            )
        )
        assertEquals(listOf(StockEntity("C", 5.0)), stock)
        assertEquals(4, ignorees)
    }

    @Test
    fun `code produit garde tel quel, ni trim ni casse`() {
        val (stock, _) = StockNirgescom.lignesStock(listOf(LigneStockDistante(" ab1 ", 1.0)))
        assertEquals(" ab1 ", stock.single().codeProduit)
    }

    @Test
    fun `doublon de code, la derniere ligne l'emporte`() {
        val (stock, _) = StockNirgescom.lignesStock(
            listOf(LigneStockDistante("A", 1.0), LigneStockDistante("A", 2.0))
        )
        assertEquals(listOf(StockEntity("A", 2.0)), stock)
    }

    // --- suiteStock ----------------------------------------------------------------------------

    @Test
    fun `200 avec lignes remplace, etag et arrete_le transmis pour apres ecriture`() {
        val suite = StockNirgescom.suiteStock(ok(LigneStockDistante("A", 4.0), LigneStockDistante(null, 1.0)))
        assertEquals(
            SuiteStock.Remplacer(listOf(StockEntity("A", 4.0)), "2026-09-25T14:20:00", "\"s-1\"", 1),
            suite
        )
    }

    @Test
    fun `arrete_le absent ou vide devient null`() {
        val suite = StockNirgescom.suiteStock(ok(LigneStockDistante("A", 4.0), arreteLe = " "))
        assertEquals(null, (suite as SuiteStock.Remplacer).arreteLe)
    }

    @Test
    fun `200 vide ne remplace rien - depot inconnu du serveur`() {
        assertEquals(SuiteStock.Conserver(StockNirgescom.MESSAGE_VIDE), StockNirgescom.suiteStock(ok()))
    }

    @Test
    fun `200 dont aucune ligne n'est exploitable ne remplace rien`() {
        assertEquals(
            SuiteStock.Conserver(StockNirgescom.MESSAGE_ILLISIBLE),
            StockNirgescom.suiteStock(ok(LigneStockDistante("A", null)))
        )
    }

    @Test
    fun `304 est deja a jour`() {
        assertEquals(SuiteStock.DejaAJour, StockNirgescom.suiteStock(ResultatReferentiel.Inchange))
    }

    @Test
    fun `refus serveur en echec, chaque message dit qui agit`() {
        fun echec(r: ResultatReferentiel<StockDistant>) =
            (StockNirgescom.suiteStock(r) as SuiteStock.Echec).message

        assertTrue(echec(ResultatReferentiel.CleRefusee("x")).contains("Clé d'API refusée"))
        assertTrue(echec(ResultatReferentiel.ParametreRefuse("parametre inconnu")).contains("même version"))
        val m500 = echec(ResultatReferentiel.ConfigurationServeur("vue absente"))
        assertTrue(m500.contains("service informatique"))
        assertTrue(m500.contains("vue absente"))
        assertFalse(m500.contains("WiFi de l'entrepôt"))
        assertTrue(echec(ResultatReferentiel.Indisponible("")).contains("Réessayez"))
        assertTrue(echec(ResultatReferentiel.Injoignable("timeout")).contains("WiFi"))
        assertTrue(echec(ResultatReferentiel.ReponseInattendue(418, "")).contains("Code 418"))
    }

    // --- copie, ETag, dates --------------------------------------------------------------------

    @Test
    fun `copie valable seulement pour le depot dont elle vient`() {
        assertTrue(StockNirgescom.copieValide("22020104", "22020104"))
        assertFalse(StockNirgescom.copieValide("22020104", "220301A1"))
        assertFalse(StockNirgescom.copieValide("", ""))
    }

    @Test
    fun `etag rejoue seulement si table non vide et du depot regle`() {
        assertEquals("\"e\"", StockNirgescom.etagARejouer(10, "D1", "D1", "\"e\""))
        assertEquals("", StockNirgescom.etagARejouer(0, "D1", "D1", "\"e\""))
        assertEquals("", StockNirgescom.etagARejouer(10, "D2", "D1", "\"e\""))
    }

    @Test
    fun `date de reference, la plus recente entre arrete_le et le dernier 304`() {
        assertEquals("2026-09-25T14:20:00", StockNirgescom.dateReference("2026-09-25T14:20:00", ""))
        assertEquals(
            "2026-09-25T16:00:00",
            StockNirgescom.dateReference("2026-09-25T14:20:00", "2026-09-25T16:00:00")
        )
    }

    @Test
    fun `date courte dans l'annee, longue sinon, brute si illisible`() {
        assertEquals("25/09 14:20", StockNirgescom.formatDate("2026-09-25T14:20:00", maintenant))
        assertEquals("30/12/2025 08:05", StockNirgescom.formatDate("2025-12-30T08:05:00", maintenant))
        assertEquals("hier", StockNirgescom.formatDate("hier", maintenant))
    }

    @Test
    fun `quantite de stock entiere sans decimale, sinon comme ailleurs`() {
        assertEquals("12", StockNirgescom.formatQuantite(12.0))
        assertEquals("-3", StockNirgescom.formatQuantite(-3.0))
        assertEquals("0", StockNirgescom.formatQuantite(0.0))
        assertEquals("1.25", StockNirgescom.formatQuantite(1.25))
    }

    @Test
    fun `libelle connu avec son age, ou inconnu`() {
        assertEquals(
            "Stock Nirgescom : 12 (au 25/09 14:20)",
            StockNirgescom.libelle(InfoStock.Connu(12.0, "2026-09-25T14:20:00"), maintenant)
        )
        assertEquals("Stock Nirgescom : -2", StockNirgescom.libelle(InfoStock.Connu(-2.0, ""), maintenant))
        assertEquals("Stock inconnu", StockNirgescom.libelle(InfoStock.Inconnu, maintenant))
    }

    @Test
    fun `description de la copie`() {
        fun etat(nb: Int, arrete: String, verifie: String, valide: Boolean) =
            EtatStock(nb, arrete, verifie, "D1", valide)

        assertEquals(
            "Stock jamais téléchargé",
            StockNirgescom.descriptionCopie(etat(0, "", "", false), maintenant)
        )
        assertEquals(
            "Arrêté le 25/09 14:20",
            StockNirgescom.descriptionCopie(etat(3, "2026-09-25T14:20:00", "", true), maintenant)
        )
        assertEquals(
            "Arrêté le 25/09 14:20 · vérifié à jour le 25/09 16:00",
            StockNirgescom.descriptionCopie(
                etat(3, "2026-09-25T14:20:00", "2026-09-25T16:00:00", true), maintenant
            )
        )
        assertTrue(
            StockNirgescom.descriptionCopie(etat(3, "2026-09-25T14:20:00", "", false), maintenant)
                .contains("autre dépôt (code D1)")
        )
    }

    @Test
    fun `message d'une reponse vide dit ce que garde la tablette`() {
        val avecCopie = StockNirgescom.messageConserve("Vide.", "2026-09-25T14:20:00", maintenant)
        assertTrue(avecCopie.startsWith("Vide."))
        assertTrue(avecCopie.contains("(au 25/09 14:20) est conservé"))
        assertTrue(
            StockNirgescom.messageConserve("Vide.", null, maintenant).contains("Aucun stock n'est enregistré")
        )
    }
}
