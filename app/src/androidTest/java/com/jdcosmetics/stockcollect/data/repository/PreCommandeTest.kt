package com.jdcosmetics.stockcollect.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * TASK-19 sur une base Room en mémoire : numérotation quotidienne des pré-commandes et prix rayon
 * figé sur les lignes.
 */
@RunWith(AndroidJUnit4::class)
class PreCommandeTest {

    private lateinit var db: StockCollectDatabase
    private lateinit var repository: SessionRepository

    private val article = ArticleEntity(
        codeProduit = "1001010033", nomProduit = "CREME CAROLIGHT CONGO 300ML",
        prix = 2000.0, dateImport = "2026-09-01T00:00:00"
    )

    private val jour1 = LocalDateTime.of(2026, 9, 8, 11, 5, 0)
    private val jour2 = LocalDateTime.of(2026, 9, 9, 8, 0, 0)

    @Before
    fun preparer() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        repository = SessionRepository(db.sessionDao(), db.ligneCollecteDao(), db.articleDao(), db.articleOdooDao())
        db.articleDao().insertOrReplace(listOf(article))
    }

    @After
    fun nettoyer() = db.close()

    private fun commande(
        maintenant: LocalDateTime = jour1,
        tablette: String = "t2",
        client: String = "Mme Ngo Bakang"
    ): SessionEntity = runBlocking {
        val id = repository.creerCommande(
            lieu = "DEPOT SUPER MARCHE PREVA",
            observations = null,
            nomClient = client,
            codeMagasin = "22020104",
            identifiantTablette = tablette,
            maintenant = maintenant
        )
        db.sessionDao().getById(id)!!
    }

    // ---- num_document ----

    @Test
    fun premiereCommandeDuJour_numero0001_etChampsPoses() {
        val s = commande()
        assertEquals("CMD-22020104-T2-20260908-0001", s.numDocument)
        assertEquals(TypeOperation.COMMANDE, s.typeOperation)
        assertEquals("Mme Ngo Bakang", s.nomClient)
        assertEquals("DEPOT SUPER MARCHE PREVA", s.lieu)
        assertNotNull("L'UUID est posé à la création", s.uuidSession)
    }

    @Test
    fun compteurCroissantDansLaJournee_etRemisA1LeLendemain() {
        assertEquals("CMD-22020104-T2-20260908-0001", commande().numDocument)
        assertEquals("CMD-22020104-T2-20260908-0002", commande().numDocument)
        assertEquals("CMD-22020104-T2-20260908-0003", commande().numDocument)
        assertEquals("CMD-22020104-T2-20260909-0001", commande(jour2).numDocument)
        // Retour sur le premier jour (horloge corrigée) : la séquence reprend après le maximum.
        assertEquals("CMD-22020104-T2-20260908-0004", commande().numDocument)
    }

    @Test
    fun compteurParPrefixe_uneAutreTabletteRepartA1() {
        commande()
        commande()
        assertEquals("CMD-22020104-T3-20260908-0001", commande(tablette = "T3").numDocument)
    }

    @Test
    fun compteurSuitLeMaximum_pasLeNombreDeSessions() = runBlocking {
        // Un trou dans la séquence (numéro 0007 seul) : un comptage redonnerait 0002.
        db.sessionDao().insert(
            SessionEntity(
                typeOperation = TypeOperation.COMMANDE, dateHeureDebut = "2026-09-08T09:00:00",
                nomClient = "X", numDocument = "CMD-22020104-T2-20260908-0007"
            )
        )
        assertEquals("CMD-22020104-T2-20260908-0008", commande().numDocument)
    }

    @Test
    fun sequenceDuJourEpuisee_refusee() = runBlocking {
        db.sessionDao().insert(
            SessionEntity(
                typeOperation = TypeOperation.COMMANDE, dateHeureDebut = "2026-09-08T09:00:00",
                nomClient = "X", numDocument = "CMD-22020104-T2-20260908-9999"
            )
        )
        try {
            commande()
            fail("Un 10000e numéro ne tient pas sur 4 chiffres")
        } catch (e: IllegalStateException) {
            // attendu
        }
        assertEquals(1, db.sessionDao().count())
    }

    // ---- prix figé ----

    @Test
    fun prixFigeAuPremierAjout_etInchangeAuCumul() = runBlocking {
        val s = commande()
        repository.ajouterLigne(s.idSession, article, "9501101370104", 1.0)
        // Le catalogue change entre deux scans : la ligne garde le prix du premier ajout.
        val articleReprice = article.copy(prix = 2500.0)
        db.articleDao().updateArticles(listOf(articleReprice))
        repository.ajouterLigne(s.idSession, articleReprice, "9501101370104", 2.0)

        val ligne = repository.getLignesSync(s.idSession).single()
        assertEquals(3.0, ligne.quantite, 0.0)
        assertEquals(2000.0, ligne.prixVenteSnap!!, 0.0)
    }

    @Test
    fun reimportDuCatalogue_neModifiePasUneCommandeExistante() = runBlocking {
        val s = commande()
        repository.ajouterLigne(s.idSession, article, null, 2.0)
        db.articleDao().updateArticles(listOf(article.copy(prix = 9999.0)))

        assertEquals(2000.0, repository.getLignesSync(s.idSession).single().prixVenteSnap!!, 0.0)
    }

    @Test
    fun inventaire_prixResteNull() = runBlocking {
        val id = repository.creerSession(TypeOperation.INVENTAIRE, "DEPOT TEST", null)
        repository.ajouterLigne(id, article, null, 1.0)
        repository.ajouterLigne(id, article, null, 1.0)

        val ligne = repository.getLignesSync(id).single()
        assertNull(ligne.prixVenteSnap)
        assertNull(db.sessionDao().getById(id)!!.numDocument)
        assertNull(db.sessionDao().getById(id)!!.nomClient)
    }

    @Test
    fun commandeCreee_passeLaValidationDEnvoi() = runBlocking {
        val s = commande()
        repository.ajouterLigne(s.idSession, article, null, 2.0)
        val problemes = ValidationEnvoi.verifier(
            magasin = s.lieu!!,
            utilisateur = "T2",
            lignes = repository.getLignesSync(s.idSession),
            typeOperation = s.typeOperation,
            numDocument = s.numDocument,
            nomClient = s.nomClient
        )
        assertTrue(problemes.toString(), problemes.isEmpty())
    }
}
