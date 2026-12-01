package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.ui.import_catalogue.RapportImport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** TASK-33.4 : mode d'inventaire, stock ici et provenance des lots, décidés sans base ni écran. */
class ModeOdooSaisieTest {

    @Test
    fun `un inventaire Odoo a toujours un mode, partiel par defaut`() {
        assertEquals(ModeInventaire.PARTIEL, modeSession(TypeOperation.INVENTAIRE, Catalogue.ODOO, null))
        assertEquals(ModeInventaire.PARTIEL, modeSession(TypeOperation.INVENTAIRE, Catalogue.ODOO, "AUTRE"))
        assertEquals(
            ModeInventaire.COMPLET,
            modeSession(TypeOperation.INVENTAIRE, Catalogue.ODOO, ModeInventaire.COMPLET),
        )
    }

    @Test
    fun `ni Nirgescom ni une pre-commande n'ont de mode`() {
        assertNull(modeSession(TypeOperation.INVENTAIRE, Catalogue.NIRGESCOM, ModeInventaire.COMPLET))
        assertNull(modeSession(TypeOperation.COMMANDE, Catalogue.NIRGESCOM, null))
        assertNull(modeSession(TypeOperation.COMMANDE, Catalogue.ODOO, ModeInventaire.COMPLET))
    }

    @Test
    fun `le titre d'une session dit son mode`() {
        val base = SessionEntity(typeOperation = TypeOperation.INVENTAIRE, dateHeureDebut = "2026-11-30T09:00:00")
        assertEquals("Inventaire", libelleSession(base))
        assertEquals("Inventaire complet", libelleSession(base.copy(modeInventaire = ModeInventaire.COMPLET)))
        assertEquals("Inventaire partiel", libelleSession(base.copy(modeInventaire = ModeInventaire.PARTIEL)))
    }

    @Test
    fun `la cloture d'un complet rappelle que le reste passe a 0, pas celle d'un partiel`() {
        val base = SessionEntity(
            typeOperation = TypeOperation.INVENTAIRE, dateHeureDebut = "2026-11-30T09:00:00",
            lieu = "WH/MAGASIN CENTRAL PF",
        )
        assertNull(avertissementInventaireComplet(null))
        assertNull(avertissementInventaireComplet(base))
        assertNull(avertissementInventaireComplet(base.copy(modeInventaire = ModeInventaire.PARTIEL)))
        assertEquals(
            "Inventaire complet : tout article en stock dans WH/MAGASIN CENTRAL PF qui n'est pas " +
                "dans cette liste passera à 0 quand l'inventaire sera validé dans Odoo.",
            avertissementInventaireComplet(base.copy(modeInventaire = ModeInventaire.COMPLET)),
        )
    }

    @Test
    fun `stock ici d'un resultat, jamais invente`() {
        assertNull(libelleStockOdoo(null))
        assertEquals("En stock ici : 12", libelleStockOdoo(12.0))
        assertEquals("En stock ici : 1,25", libelleStockOdoo(1.25))
        assertEquals("Pas de stock ici", libelleStockOdoo(0.0))
        assertEquals("Stock ici : -3", libelleStockOdoo(-3.0))
    }

    @Test
    fun `provenance des lots et du catalogue`() {
        assertNull(provenanceLots(null, "WH/STOCK"))
        val lots = provenanceLots("2026-11-30T12:20:00", "WH/MAGASIN CENTRAL PF")!!
        assertEquals(true, lots.startsWith("Lots en stock dans WH/MAGASIN CENTRAL PF, selon Odoo, lus le "))
        assertEquals(true, lots.contains("12:20"))
        assertEquals(
            true,
            provenanceLots("2026-11-30T12:20:00", null)!!.startsWith("Lots en stock, selon Odoo, lus le "),
        )
        assertNull(RapportImport.provenanceCatalogueOdoo(null, "WH/STOCK"))
        val catalogue = RapportImport.provenanceCatalogueOdoo("2026-11-30T12:20:00", "WH/STOCK")!!
        assertEquals(true, catalogue.startsWith("Lu dans Odoo le "))
        assertEquals(true, catalogue.endsWith(" · emplacement WH/STOCK"))
    }
}
