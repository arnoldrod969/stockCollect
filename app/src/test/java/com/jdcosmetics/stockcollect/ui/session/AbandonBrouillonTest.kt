package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.estExportable
import com.jdcosmetics.stockcollect.ui.accueil.ResumeAccueil
import com.jdcosmetics.stockcollect.ui.detail.PresentationDetail
import com.jdcosmetics.stockcollect.ui.historique.PresentationSessions
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TASK-31 : un brouillon abandonné (`ABANDONNEE`) est gardé pour trace, en lecture seule — jamais
 * à envoyer, jamais exportable, jamais repris — et le dialogue d'abandon dit ce qui sera perdu.
 */
class AbandonBrouillonTest {

    private fun session(
        id: Long = 1,
        type: String = TypeOperation.INVENTAIRE,
        statut: String = StatutSession.ABANDONNEE,
        client: String? = null,
        numero: String? = null,
    ) = SessionEntity(
        idSession = id, typeOperation = type, dateHeureDebut = "2026-10-21T09:00:00", statut = statut,
        statutSync = StatutSync.NON_SYNCHRONISEE, lieu = "DEPOT CENTRAL", nomClient = client, numDocument = numero,
    )

    @Test
    fun `valeur persistee et libelle`() {
        assertEquals("ABANDONNEE", StatutSession.ABANDONNEE)
        assertEquals("Abandonnée", StatutSession.label(StatutSession.ABANDONNEE))
        assertEquals("Brouillon", StatutSession.label(StatutSession.BROUILLON))
        assertEquals("INCONNU", StatutSession.label("INCONNU"))
    }

    @Test
    fun `jamais a envoyer, jamais exportable`() {
        val abandonnee = session()
        assertFalse(PresentationSessions.estAEnvoyer(abandonnee))
        assertFalse(ResumeAccueil.estAEnvoyer(abandonnee))
        assertFalse(estExportable(StatutSession.ABANDONNEE))
        assertFalse(PresentationDetail.peutExporter(abandonnee))
    }

    @Test
    fun `se consulte au Detail, ne se reprend pas`() {
        val abandonnee = session(id = 7)
        assertEquals(Routes.detail(7), PresentationSessions.routeOuverture(abandonnee))
        assertTrue(PresentationDetail.estAbandonnee(abandonnee))
        assertEquals("Abandonnée le", PresentationDetail.libelleDateFin(abandonnee))
        assertEquals("Clôturée le", PresentationDetail.libelleDateFin(session(statut = StatutSession.CLOTUREE)))
    }

    @Test
    fun `puce Abandonnees seulement s'il y en a, et son filtre`() {
        val brouillon = session(1, statut = StatutSession.BROUILLON)
        val cloturee = session(2, statut = StatutSession.CLOTUREE)
        val abandonnee = session(3)
        assertFalse(PresentationSessions.proposerAbandonnees(listOf(brouillon, cloturee)))
        assertTrue(PresentationSessions.proposerAbandonnees(listOf(brouillon, abandonnee)))

        val toutes = listOf(brouillon, cloturee, abandonnee)
        assertEquals(toutes, PresentationSessions.filtrer(toutes, null, aEnvoyerSeulement = false))
        assertEquals(
            listOf(abandonnee),
            PresentationSessions.filtrer(toutes, null, aEnvoyerSeulement = false, abandonneesSeulement = true),
        )
        assertEquals(
            emptyList<SessionEntity>(),
            PresentationSessions.filtrer(toutes, TypeOperation.COMMANDE, aEnvoyerSeulement = false, abandonneesSeulement = true),
        )
        val vide = PresentationSessions.etatVide(null, aEnvoyerSeulement = false, aucuneSession = false, abandonneesSeulement = true)
        assertEquals("Aucun brouillon abandonné", vide.titre)
        assertTrue(vide.proposerTout)
    }

    @Test
    fun `texte du dialogue - inventaire`() {
        val texte = texteAbandon(session(statut = StatutSession.BROUILLON), nbArticles = 3)
        assertTrue(texte, texte.startsWith("Inventaire · 3 articles."))
        assertTrue(texte.contains("marqué abandonné et gardé dans l'historique"))
        assertTrue(texte.contains("ne pourra plus être modifié ni envoyé"))
        assertTrue(texteAbandon(session(statut = StatutSession.BROUILLON), 1).startsWith("Inventaire · 1 article."))
        assertTrue(texteAbandon(session(statut = StatutSession.BROUILLON), 0).startsWith("Inventaire · 0 article."))
    }

    @Test
    fun `texte du dialogue - pre-commande nomme le client et le numero`() {
        val texte = texteAbandon(
            session(
                type = TypeOperation.COMMANDE, statut = StatutSession.BROUILLON,
                client = "Mme Ngo", numero = "CMD-22020104-T2-20261021-0001",
            ),
            nbArticles = 2,
        )
        assertTrue(texte, texte.startsWith("Pré-commande de Mme Ngo (CMD-22020104-T2-20261021-0001) · 2 articles."))
    }
}
