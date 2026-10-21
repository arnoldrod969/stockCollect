package com.jdcosmetics.stockcollect.ui.detail

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.ui.detail.PresentationDetail.ActionEnvoi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Totaux et actions du Détail d'une session (TASK-25). */
class PresentationDetailTest {

    private fun session(
        type: String = TypeOperation.INVENTAIRE,
        statut: String = StatutSession.CLOTUREE,
        sync: String = StatutSync.NON_SYNCHRONISEE,
        lieu: String? = "DEPOT CENTRAL",
        uuid: String? = null,
        erreur: String? = null,
    ) = SessionEntity(
        typeOperation = type, dateHeureDebut = "2026-10-20T08:00:00", statut = statut, statutSync = sync,
        lieu = lieu, uuidSession = uuid, messageErreurSync = erreur,
    )

    private fun ligne(q: Double, prix: Double? = null) = LigneCollecteEntity(
        idSession = 1, codeProduit = "P", nomProduitSnap = "N", quantite = q, dateSaisie = "", prixVenteSnap = prix,
    )

    @Test
    fun `le total des unites ne derive pas`() {
        assertEquals(3.3, PresentationDetail.totalUnites(listOf(ligne(1.1), ligne(2.2))), 0.0)
        assertEquals(0.0, PresentationDetail.totalUnites(emptyList()), 0.0)
    }

    @Test
    fun `total d'une ligne de pre-commande`() {
        assertEquals(9000.0, PresentationDetail.totalLigne(ligne(2.0, 4500.0))!!, 0.0)
        assertEquals(3.69, PresentationDetail.totalLigne(ligne(1.23, 3.0))!!, 0.0)
        assertNull(PresentationDetail.totalLigne(ligne(2.0)))
    }

    @Test
    fun `action d'envoi selon type, depot et etat`() {
        assertEquals(ActionEnvoi.Envoyer, PresentationDetail.actionEnvoi(session()))
        assertEquals(ActionEnvoi.Envoyer, PresentationDetail.actionEnvoi(session(sync = StatutSync.ECHEC_SYNC)))
        assertEquals(ActionEnvoi.Renvoyer, PresentationDetail.actionEnvoi(session(TypeOperation.COMMANDE, sync = StatutSync.SYNCHRONISEE)))
        assertEquals(ActionEnvoi.TypeNonAccepte, PresentationDetail.actionEnvoi(session(TypeOperation.ENTREE)))
        assertEquals(ActionEnvoi.TypeNonAccepte, PresentationDetail.actionEnvoi(session(TypeOperation.SORTIE, lieu = null)))
        assertEquals(ActionEnvoi.SansDepot, PresentationDetail.actionEnvoi(session(lieu = null)))
    }

    @Test
    fun `etat Nirgescom seulement une fois arrivee`() {
        assertTrue(PresentationDetail.peutConsulterEtat(session(sync = StatutSync.SYNCHRONISEE, uuid = "u")))
        assertFalse(PresentationDetail.peutConsulterEtat(session(sync = StatutSync.SYNCHRONISEE)))
        assertFalse(PresentationDetail.peutConsulterEtat(session(sync = StatutSync.ECHEC_SYNC, uuid = "u")))
    }

    @Test
    fun `export pour cloturee et exportee, anciens types compris`() {
        assertTrue(PresentationDetail.peutExporter(session()))
        assertTrue(PresentationDetail.peutExporter(session(TypeOperation.SORTIE, StatutSession.EXPORTEE)))
        assertFalse(PresentationDetail.peutExporter(session(statut = StatutSession.BROUILLON)))
    }

    @Test
    fun `erreur stockee reaffichee seulement en echec`() {
        assertEquals("WiFi", PresentationDetail.erreurStockee(session(sync = StatutSync.ECHEC_SYNC, erreur = "WiFi")))
        assertNull(PresentationDetail.erreurStockee(session(sync = StatutSync.ECHEC_SYNC, erreur = " ")))
        assertNull(PresentationDetail.erreurStockee(session(sync = StatutSync.SYNCHRONISEE, erreur = "ancienne")))
    }
}
