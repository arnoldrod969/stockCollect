package com.jdcosmetics.stockcollect.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.versSaisie
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TASK-34.2 : une ligne envoyée à l'inventaire partagé ne se retire plus, et aucune écriture de
 * quantité ne lui fait perdre sa marque d'envoi ; la session suit la fermeture du document Odoo.
 */
@RunWith(AndroidJUnit4::class)
class InventairePartageLignesTest {

    private lateinit var db: StockCollectDatabase
    private lateinit var repository: SessionRepository
    private var idSession = 0L

    @Before
    fun preparer() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        repository = SessionRepository(db.sessionDao(), db.ligneCollecteDao(), db.articleDao(), db.articleOdooDao())
        db.articleOdooDao().remplacerTout(
            listOf(
                ArticleOdooEntity(32139, "00104", null, "ARTICLE A", "Pièce(s)", false, 1000.0, "2026-12-01T08:00:00"),
                ArticleOdooEntity(32140, "00105", null, "ARTICLE B", "Pièce(s)", false, 1000.0, "2026-12-01T08:00:00"),
            ),
            emptyList(),
        )
        idSession = repository.creerSession(
            TypeOperation.INVENTAIRE, "WH/MAGASIN CENTRAL PF", null, Catalogue.ODOO,
        )
        val session = db.sessionDao().getById(idSession)!!
        db.sessionDao().update(session.copy(emplacementId = 8, modeInventaire = ModeInventaire.PARTIEL))
    }

    @After
    fun nettoyer() = db.close()

    private suspend fun ajouter(id: Long, quantite: Double) =
        repository.ajouterLigne(idSession, db.articleOdooDao().parId(id)!!.versSaisie(), null, quantite, null)

    @Test
    fun ligneEnvoyee_neSeRetirePlus_maisSeCorrigeJusquaZero() = runBlocking {
        val envoyee = ajouter(32139, 3.0)
        val jamais = ajouter(32140, 1.0)
        db.ligneCollecteDao().marquerEnvoyee(envoyee, 3.0)
        val lignes = repository.getLignesSync(idSession)

        assertFalse(repository.supprimerLigne(lignes.first { it.idLigne == envoyee }))
        assertTrue(repository.supprimerLigne(lignes.first { it.idLigne == jamais }))

        repository.mettreAJourQuantite(lignes.first { it.idLigne == envoyee }, 0.0)
        val restante = repository.getLignesSync(idSession).single()
        assertEquals(0.0, restante.quantite, 0.0)
        assertEquals(3.0, restante.quantiteEnvoyee!!, 0.0)
        assertEquals(1, db.sessionDao().getById(idSession)!!.nbLignes)
    }

    @Test
    fun ecritureDeQuantiteDepuisUneCopiePerimee_garderLaMarqueDEnvoi() = runBlocking {
        val id = ajouter(32139, 2.0)
        val copieAvantEnvoi = repository.getLignesSync(idSession).single()
        db.ligneCollecteDao().marquerEnvoyee(id, 2.0)

        // Le stepper tenait la ligne d'avant l'envoi : la quantité change, pas la marque.
        repository.mettreAJourQuantite(copieAvantEnvoi, 5.0)
        // Un rescan cumule sur la ligne existante, même règle.
        ajouter(32139, 1.0)

        val ligne = repository.getLignesSync(idSession).single()
        assertEquals(6.0, ligne.quantite, 0.0)
        assertEquals(2.0, ligne.quantiteEnvoyee!!, 0.0)
    }

    @Test
    fun comptagesNonEnvoyes_suiventLesLignes() = runBlocking {
        val dao = db.ligneCollecteDao()
        val id = ajouter(32139, 2.0)
        assertEquals(listOf(idSession), dao.observerSessionsAvecComptagesNonEnvoyes().first())
        dao.marquerEnvoyee(id, 2.0)
        assertEquals(emptyList<Long>(), dao.observerSessionsAvecComptagesNonEnvoyes().first())
        dao.changerQuantite(id, 4.0)
        assertEquals(listOf(idSession), dao.observerSessionsAvecComptagesNonEnvoyes().first())
    }

    @Test
    fun rattachement_fige_etFermetureDepuisOdoo_gardeeSurBrouillon() = runBlocking {
        val dao = db.sessionDao()
        assertEquals(1, dao.rattacherInventaireOdoo(idSession, 4792, ModeInventaire.COMPLET))
        assertEquals(0, dao.rattacherInventaireOdoo(idSession, 9999, ModeInventaire.PARTIEL))
        var session = dao.getById(idSession)!!
        assertEquals(4792L, session.inventaireOdooId)
        // Le mode devient celui du document rejoint.
        assertEquals(ModeInventaire.COMPLET, session.modeInventaire)

        assertEquals(1, dao.fermerDepuisOdoo(idSession, EtatOdoo.VALIDE, "2026-12-01T18:00:00"))
        assertEquals(0, dao.fermerDepuisOdoo(idSession, EtatOdoo.ANNULE, "2026-12-01T19:00:00"))
        session = dao.getById(idSession)!!
        assertEquals(StatutSession.CLOTUREE, session.statut)
        assertEquals(EtatOdoo.VALIDE, session.etatOdoo)
        assertEquals("2026-12-01T18:00:00", session.dateHeureCloture)
    }
}
