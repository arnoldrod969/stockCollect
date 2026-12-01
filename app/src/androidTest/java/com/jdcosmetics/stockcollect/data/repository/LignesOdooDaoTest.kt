package com.jdcosmetics.stockcollect.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * La copie des lignes du document Odoo (`lignes_odoo`, TASK-34.4) : remplacée en bloc par session,
 * sans toucher aux autres sessions, une ligne retirée dans Odoo disparaissant aussi de la copie.
 */
@RunWith(AndroidJUnit4::class)
class LignesOdooDaoTest {

    private lateinit var db: StockCollectDatabase

    @Before
    fun preparer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
    }

    @After
    fun nettoyer() = db.close()

    private fun ligne(session: Long, produit: Long, lot: String = "", compte: Double? = 1.0, conflit: String? = null) =
        LigneOdooEntity(
            idSession = session, idProduitOdoo = produit, lot = lot, emplacementId = 8,
            theorique = 2.0, compte = compte, ecart = compte?.minus(2.0), part = compte, conflitNature = conflit,
        )

    @Test
    fun remplacer_parSession_enBloc() = runBlocking {
        val dao = db.ligneOdooDao()
        dao.remplacer(1, listOf(ligne(1, 10), ligne(1, 11, lot = "L1"), ligne(1, 11, lot = "L2")))
        dao.remplacer(2, listOf(ligne(2, 10)))

        // Nouvelle lecture du document de la session 1 : la ligne 11/L2 a été retirée dans Odoo.
        dao.remplacer(1, listOf(ligne(1, 10, compte = 5.0, conflit = "modifiee_dans_odoo"), ligne(1, 11, lot = "L1")))

        val s1 = dao.getPourSession(1).associateBy { it.idProduitOdoo to it.lot }
        assertEquals(setOf(10L to "", 11L to "L1"), s1.keys)
        assertEquals(5.0, s1.getValue(10L to "").compte!!, 0.0)
        assertTrue(s1.getValue(10L to "").enConflit)
        assertEquals(1, dao.getPourSession(2).size)
    }

    @Test
    fun remplacer_doublonsDeCle_gardeLeDernier() = runBlocking {
        val dao = db.ligneOdooDao()
        dao.remplacer(1, listOf(ligne(1, 10, compte = 1.0), ligne(1, 10, compte = 3.0)))
        val lignes = dao.getPourSession(1)
        assertEquals(1, lignes.size)
        assertEquals(3.0, lignes.single().compte!!, 0.0)
    }
}
