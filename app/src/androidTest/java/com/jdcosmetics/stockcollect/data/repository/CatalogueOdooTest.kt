package com.jdcosmetics.stockcollect.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.LotOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.versSaisie
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TASK-32 : le catalogue Odoo vit à part de celui de Nirgescom ; un code en double dans Odoo donne
 * deux articles distincts, une ligne par article et par lot.
 */
@RunWith(AndroidJUnit4::class)
class CatalogueOdooTest {

    private lateinit var db: StockCollectDatabase
    private lateinit var repository: SessionRepository
    private var idSession = 0L

    private fun odoo(id: Long, code: String, nom: String, codeBarre: String? = null, lot: Boolean = false) =
        ArticleOdooEntity(id, code, codeBarre, nom, "Pièce(s)", lot, 1000.0, "2026-11-16T10:00:00")

    @Before
    fun preparer() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        repository = SessionRepository(db.sessionDao(), db.ligneCollecteDao(), db.articleDao(), db.articleOdooDao())
        db.articleDao().insertOrReplace(
            listOf(ArticleEntity(codeProduit = "00005", nomProduit = "ARTICLE NIRGESCOM", dateImport = "2026-11-01T00:00:00"))
        )
        db.articleOdooDao().remplacerTout(
            listOf(
                odoo(10, "000050", "CREME AVANT"),
                odoo(11, "00005", "CREME B", codeBarre = "6001"),
                odoo(12, "00005", "CREME A"),
                odoo(13, "100005", "CREME APRES"),
                odoo(20, "LOT1", "SERUM LOT", lot = true),
            ),
            listOf(LotOdooEntity(20, "L-B"), LotOdooEntity(20, "L-A"))
        )
        idSession = repository.creerSession(TypeOperation.INVENTAIRE, "BB SARL", null, Catalogue.ODOO)
    }

    @After
    fun nettoyer() = db.close()

    @Test
    fun recherche_codesExactsDevant_puisPrefixe_puisLeReste() = runBlocking {
        val ids = repository.rechercherArticles("00005", Catalogue.ODOO).map { it.idProduitOdoo }
        // Codes exacts (00005) d'abord, départagés par le nom : CREME A puis CREME B.
        assertEquals(listOf(12L, 11L, 10L, 13L), ids)
    }

    @Test
    fun recherche_nirgescom_resteSurSonCatalogue() = runBlocking {
        val articles = repository.rechercherArticles("00005", Catalogue.NIRGESCOM)
        assertEquals(listOf("ARTICLE NIRGESCOM"), articles.map { it.nomProduit })
        assertNull(articles.single().idProduitOdoo)
    }

    @Test
    fun codeEnDouble_deuxLignesDistinctes() = runBlocking {
        val b = db.articleOdooDao().parId(11)!!.versSaisie()
        val a = db.articleOdooDao().parId(12)!!.versSaisie()
        repository.ajouterLigne(idSession, b, null, 1.0, null)
        repository.ajouterLigne(idSession, a, null, 2.0, null)
        repository.ajouterLigne(idSession, b, null, 1.0, null)
        val lignes = repository.getLignesSync(idSession).associateBy { it.idProduitOdoo }
        assertEquals(2, lignes.size)
        assertEquals(2.0, lignes[11L]!!.quantite, 0.0)
        assertEquals(2.0, lignes[12L]!!.quantite, 0.0)
        assertEquals("00005", lignes[12L]!!.codeProduit)
        assertEquals(2, db.sessionDao().getById(idSession)!!.nbLignes)
    }

    @Test
    fun unLigneParLot_etRestaurationDansSonLot() = runBlocking {
        val serum = db.articleOdooDao().parId(20)!!.versSaisie()
        repository.ajouterLigne(idSession, serum, null, 3.0, "L-A")
        repository.ajouterLigne(idSession, serum, null, 1.0, "L-B")
        repository.ajouterLigne(idSession, serum, null, 2.0, "L-A")
        val parLot = repository.getLignesSync(idSession).associateBy { it.lot }
        assertEquals(5.0, parLot["L-A"]!!.quantite, 0.0)
        assertEquals(1.0, parLot["L-B"]!!.quantite, 0.0)

        val b = parLot["L-B"]!!
        repository.supprimerLigne(b)
        repository.restaurerLigne(b)
        assertEquals(1.0, repository.getLignesSync(idSession).single { it.lot == "L-B" }.quantite, 0.0)
        assertEquals(listOf("L-A", "L-B"), repository.lotsOdoo(20))
    }

    @Test
    fun scan_codeBarre_puisCodeUnique_jamaisUnCodeEnDouble() = runBlocking {
        assertEquals(11L, repository.resoudreCodeOdoo("6001")?.idProduitOdoo)
        assertEquals(13L, repository.resoudreCodeOdoo("100005")?.idProduitOdoo)
        assertNull(repository.resoudreCodeOdoo("00005"))
        assertNull(repository.resoudreCodeOdoo("inconnu"))
    }
}
