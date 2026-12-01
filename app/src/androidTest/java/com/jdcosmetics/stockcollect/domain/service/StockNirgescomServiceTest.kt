package com.jdcosmetics.stockcollect.domain.service

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.StockEntity
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.remote.LigneStockDistante
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.data.remote.StockDistant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Stock Nirgescom (TASK-20) sur une base Room en mémoire, **sans réseau** : les réponses sont
 * fabriquées déjà décodées et passées à [StockNirgescomService.appliquerReponse]. Le client est
 * construit mais jamais appelé.
 *
 * Couvre : remplacement en bloc, `ETag` et `arrete_le` retenus seulement après écriture, `304`
 * sans réécriture, réponse vide qui n'efface rien, copie d'un autre dépôt masquée, jointure de
 * l'écran Stock.
 *
 * Les réglages vivent dans les préférences de l'app sous test : sauvés avant chaque test, remis
 * après.
 */
@RunWith(AndroidJUnit4::class)
class StockNirgescomServiceTest {

    private lateinit var context: Context
    private lateinit var db: StockCollectDatabase
    private lateinit var parametres: ParametresSync
    private lateinit var service: StockNirgescomService
    private lateinit var sauvegarde: List<String>

    private val depot = "22020104"
    private val maintenant = "2026-09-25T16:00:00"

    @Before
    fun preparer() = runBlocking {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        parametres = ParametresSync(context)
        sauvegarde = with(parametres) {
            listOf(magasinCode, etagStock, stockArreteLe, stockVerifieLe, stockMagasinCode)
        }
        parametres.magasinCode = depot
        parametres.etagStock = ""
        parametres.stockArreteLe = ""
        parametres.stockVerifieLe = ""
        parametres.stockMagasinCode = ""
        service = StockNirgescomService(NirgescomClient(parametres), parametres, db.stockDao())
    }

    @After
    fun nettoyer() {
        with(parametres) {
            magasinCode = sauvegarde[0]
            etagStock = sauvegarde[1]
            stockArreteLe = sauvegarde[2]
            stockVerifieLe = sauvegarde[3]
            stockMagasinCode = sauvegarde[4]
        }
        db.close()
    }

    private fun ok(vararg lignes: Pair<String?, Double?>, arreteLe: String? = "2026-09-25T14:20:00", etag: String? = "\"s-1\"") =
        ResultatReferentiel.Ok(
            StockDistant(lignes.map { LigneStockDistante(it.first, it.second) }, arreteLe), etag
        )

    private suspend fun stockEnBase(): Map<String, Double> =
        db.stockDao().observerTout().first().associate { it.codeProduit to it.quantite }

    @Test
    fun remplacementEnBloc_etagEtDateRetenusApresEcriture() = runBlocking {
        db.stockDao().insertOrReplace(listOf(StockEntity("ANCIEN", 9.0), StockEntity("A", 1.0)))
        parametres.stockMagasinCode = depot

        val r = service.appliquerReponse(
            ok("A" to 5.0, "B" to -2.0, "C" to 0.0, null to 1.0, "D" to null), depot, maintenant
        )

        assertEquals(MiseAJourStock.Remplace(3, 2, "2026-09-25T14:20:00"), r)
        // L'article sorti du stock disparaît, le négatif et le zéro restent.
        assertEquals(mapOf("A" to 5.0, "B" to -2.0, "C" to 0.0), stockEnBase())
        assertEquals("\"s-1\"", parametres.etagStock)
        assertEquals("2026-09-25T14:20:00", parametres.stockArreteLe)
        assertEquals(depot, parametres.stockMagasinCode)
        assertEquals("", parametres.stockVerifieLe)
    }

    @Test
    fun arreteLeAbsent_repliSurLHeureDeLaTablette() = runBlocking {
        val r = service.appliquerReponse(ok("A" to 1.0, arreteLe = null), depot, maintenant)
        assertEquals(MiseAJourStock.Remplace(1, 0, maintenant), r)
        assertEquals(maintenant, parametres.stockArreteLe)
    }

    @Test
    fun reponse304_rienNEstReecrit_verifieLeRetenu() = runBlocking {
        service.appliquerReponse(ok("A" to 5.0), depot, "2026-09-25T10:00:00")

        val r = service.appliquerReponse(ResultatReferentiel.Inchange, depot, maintenant)

        assertEquals(MiseAJourStock.DejaAJour, r)
        assertEquals(mapOf("A" to 5.0), stockEnBase())
        assertEquals("\"s-1\"", parametres.etagStock)
        assertEquals("2026-09-25T14:20:00", parametres.stockArreteLe)
        assertEquals(maintenant, parametres.stockVerifieLe)
        assertEquals(maintenant, service.etat().dateReference)
        assertEquals(InfoStock.Connu(5.0, maintenant), service.info("A"))
    }

    @Test
    fun reponseVide_nEffaceRien_etLeDit() = runBlocking {
        service.appliquerReponse(ok("A" to 5.0), depot, maintenant)

        val r = service.appliquerReponse(ok(etag = "\"vide\""), depot, maintenant)

        assertTrue(r is MiseAJourStock.Conserve)
        val message = (r as MiseAJourStock.Conserve).message
        assertTrue(message, message.contains(StockNirgescom.MESSAGE_VIDE))
        assertTrue(message, message.contains("est conservé"))
        assertEquals(mapOf("A" to 5.0), stockEnBase())
        // L'ETag de la réponse vide n'est pas retenu : il ne décrit pas la table.
        assertEquals("\"s-1\"", parametres.etagStock)
    }

    @Test
    fun reponseVide_sansCopie_leDitAussi() = runBlocking {
        val r = service.appliquerReponse(ok(), depot, maintenant) as MiseAJourStock.Conserve
        assertTrue(r.message, r.message.contains("Aucun stock n'est enregistré"))
        assertEquals("", parametres.etagStock)
        assertEquals(0, db.stockDao().count())
    }

    @Test
    fun echec_rienNEstEcritNiRetenu() = runBlocking {
        service.appliquerReponse(ok("A" to 5.0), depot, maintenant)

        val r = service.appliquerReponse(ResultatReferentiel.Indisponible("base"), depot, maintenant)

        assertTrue(r is MiseAJourStock.Echec)
        assertEquals(mapOf("A" to 5.0), stockEnBase())
        assertEquals("\"s-1\"", parametres.etagStock)
    }

    @Test
    fun depotChange_copieMasquee_etagNonRejoue_puisRemplacee() = runBlocking {
        service.appliquerReponse(ok("A" to 5.0), depot, maintenant)
        assertTrue(service.etat().valide)

        parametres.magasinCode = "220301A1"

        val etat = service.etat()
        assertFalse(etat.valide)
        assertEquals(depot, etat.magasinCopie)
        assertEquals(InfoStock.Inconnu, service.info("A"))
        assertTrue(service.infos(listOf("A")).isEmpty())
        assertEquals(
            "",
            StockNirgescom.etagARejouer(
                db.stockDao().count(), parametres.magasinCode, parametres.stockMagasinCode, parametres.etagStock
            )
        )

        // Le téléchargement suivant, pour le nouveau dépôt, remplace la copie.
        service.appliquerReponse(ok("B" to 7.0, etag = "\"s-2\""), "220301A1", maintenant)
        assertTrue(service.etat().valide)
        assertEquals(mapOf("B" to 7.0), stockEnBase())
        assertEquals(InfoStock.Connu(7.0, "2026-09-25T14:20:00"), service.info("B"))
    }

    @Test
    fun sansStockTelecharge_toutEstInconnu() = runBlocking {
        val etat = service.etat()
        assertFalse(etat.valide)
        assertEquals(InfoStock.Inconnu, service.info("A"))
        assertEquals("Stock jamais téléchargé", StockNirgescom.descriptionCopie(etat))
    }

    @Test
    fun ecranStock_jointureArticlesStock_inconnuPasZero_filtre() = runBlocking {
        db.articleDao().insertOrReplace(
            listOf(
                ArticleEntity("P1", "CB1", "CREME MAINS", dateImport = maintenant),
                ArticleEntity("P2", "CB2", "SAVON NOIR", dateImport = maintenant),
                ArticleEntity("P3", null, "PARFUM", dateImport = maintenant)
            )
        )
        service.appliquerReponse(ok("P1" to 0.0, "P2" to -4.0, "HORS" to 3.0), depot, maintenant)

        val tout = db.stockDao().observerArticlesAvecStock("").first().associate { it.codeProduit to it.quantite }
        assertEquals(mapOf("P1" to 0.0, "P2" to -4.0, "P3" to null), tout)

        val parNom = db.stockDao().observerArticlesAvecStock("savon").first()
        assertEquals(listOf("P2"), parNom.map { it.codeProduit })
        val parCode = db.stockDao().observerArticlesAvecStock("P3").first()
        assertEquals(listOf("P3"), parCode.map { it.codeProduit })
        assertNull(parCode.single().quantite)
    }
}
