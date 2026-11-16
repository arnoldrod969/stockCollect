package com.jdcosmetics.stockcollect.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

/**
 * TASK-31 sur une base Room en mémoire : abandonner un brouillon le marque `ABANDONNEE` et garde
 * ses lignes ; rien d'autre n'est touché ; un abandonné ne se clôture, ne s'exporte ni ne se
 * reprend, et son numéro de pré-commande n'est jamais réattribué.
 */
@RunWith(AndroidJUnit4::class)
class AbandonBrouillonTest {

    private lateinit var db: StockCollectDatabase
    private lateinit var repository: SessionRepository

    @Before
    fun preparer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        repository = SessionRepository(db.sessionDao(), db.ligneCollecteDao(), db.articleDao(), db.articleOdooDao())
        // Les lignes référencent le catalogue (clé étrangère).
        runBlocking {
            db.articleDao().insertOrReplace(
                listOf("P1", "P2").map { ArticleEntity(codeProduit = it, nomProduit = "Article $it", dateImport = "2026-10-01T00:00:00") }
            )
        }
    }

    @After
    fun nettoyer() = db.close()

    private fun session(statut: String, type: String = TypeOperation.INVENTAIRE): Long = runBlocking {
        db.sessionDao().insert(SessionEntity(typeOperation = type, dateHeureDebut = "2026-10-21T09:00:00", statut = statut))
    }

    private fun ligne(idSession: Long, code: String) = runBlocking {
        db.ligneCollecteDao().insert(
            LigneCollecteEntity(
                idSession = idSession, codeProduit = code, nomProduitSnap = "Article $code",
                quantite = 2.0, dateSaisie = "2026-10-21T09:05:00",
            )
        )
    }

    @Test
    fun brouillon_devientAbandonne_avecSesLignes() = runBlocking {
        val id = session(StatutSession.BROUILLON)
        ligne(id, "P1")
        ligne(id, "P2")

        assertTrue(repository.abandonner(id))

        val s = db.sessionDao().getById(id)!!
        assertEquals(StatutSession.ABANDONNEE, s.statut)
        assertTrue("Date de l'abandon posée", !s.dateHeureCloture.isNullOrBlank())
        assertEquals(2, db.ligneCollecteDao().countBySession(id))
        assertNull("Plus repris comme brouillon", db.sessionDao().getLastBrouillon())
        assertNull(db.sessionDao().getLastBrouillonDuType(TypeOperation.INVENTAIRE))
    }

    @Test
    fun clotureeExporteeOuDejaAbandonnee_intouchees() = runBlocking {
        for (statut in listOf(StatutSession.CLOTUREE, StatutSession.EXPORTEE, StatutSession.ABANDONNEE)) {
            val id = session(statut)
            ligne(id, "P1")
            assertEquals(statut, 0, db.sessionDao().abandonner(id, "2026-10-21T10:00:00"))
            assertFalse(repository.abandonner(id))
            val s = db.sessionDao().getById(id)!!
            assertEquals(statut, s.statut)
            assertNull(s.dateHeureCloture)
            assertEquals(1, db.ligneCollecteDao().countBySession(id))
        }
    }

    @Test
    fun abandonne_neSeClotureNiNeSExporte() = runBlocking {
        val id = session(StatutSession.BROUILLON)
        assertTrue(repository.abandonner(id))
        assertEquals(0, db.sessionDao().cloturer(id, "2026-10-21T11:00:00"))
        assertEquals(0, db.sessionDao().marquerExportee(id))
        assertEquals(StatutSession.ABANDONNEE, db.sessionDao().getById(id)!!.statut)
    }

    @Test
    fun preCommandeAbandonnee_gardeSonNumero_jamaisReattribue() = runBlocking {
        val maintenant = LocalDateTime.of(2026, 10, 21, 9, 0)
        val premiere = repository.creerCommande(
            lieu = "DEPOT SUPER MARCHE PREVA", observations = null, nomClient = "Mme Ngo",
            codeMagasin = "22020104", identifiantTablette = "T2", maintenant = maintenant,
        )
        assertTrue(repository.abandonner(premiere))
        val seconde = repository.creerCommande(
            lieu = "DEPOT SUPER MARCHE PREVA", observations = null, nomClient = "M. Eto",
            codeMagasin = "22020104", identifiantTablette = "T2", maintenant = maintenant,
        )
        assertEquals("CMD-22020104-T2-20261021-0001", db.sessionDao().getById(premiere)!!.numDocument)
        assertEquals("CMD-22020104-T2-20261021-0002", db.sessionDao().getById(seconde)!!.numDocument)
    }
}
