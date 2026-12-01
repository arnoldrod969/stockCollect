package com.jdcosmetics.stockcollect.ui.historique

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Filtres, puces et routes de l'écran Sessions (TASK-25). */
class PresentationSessionsTest {

    private fun session(
        id: Long,
        type: String = TypeOperation.INVENTAIRE,
        statut: String = StatutSession.CLOTUREE,
        sync: String = StatutSync.NON_SYNCHRONISEE,
        lieu: String? = "DEPOT CENTRAL",
    ) = SessionEntity(
        idSession = id, typeOperation = type, dateHeureDebut = "2026-10-20T08:00:00",
        statut = statut, statutSync = sync, lieu = lieu,
    )

    @Test
    fun `mode Odoo - la puce pre-commande n'apparait que s'il en reste une`() {
        assertEquals(
            listOf(TypeOperation.INVENTAIRE),
            PresentationSessions.typesFiltrables(listOf(session(1)), modeOdoo = true),
        )
        assertEquals(
            listOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE),
            PresentationSessions.typesFiltrables(listOf(session(1, TypeOperation.COMMANDE)), modeOdoo = true),
        )
    }

    @Test
    fun `les puces Entree et Sortie n'apparaissent que si de telles sessions existent`() {
        assertEquals(
            listOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE),
            PresentationSessions.typesFiltrables(listOf(session(1), session(2, TypeOperation.COMMANDE))),
        )
        assertEquals(
            listOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE),
            PresentationSessions.typesFiltrables(emptyList()),
        )
        assertEquals(
            listOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE, TypeOperation.SORTIE),
            PresentationSessions.typesFiltrables(listOf(session(1, TypeOperation.SORTIE))),
        )
        assertEquals(
            listOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE, TypeOperation.ENTREE, TypeOperation.SORTIE),
            PresentationSessions.typesFiltrables(
                listOf(session(1, TypeOperation.SORTIE), session(2, TypeOperation.ENTREE, StatutSession.BROUILLON)),
            ),
        )
    }

    @Test
    fun `a envoyer - cloturee ou exportee, pas encore arrivee, envoyable`() {
        assertTrue(PresentationSessions.estAEnvoyer(session(1)))
        assertTrue(PresentationSessions.estAEnvoyer(session(1, statut = StatutSession.EXPORTEE)))
        assertTrue(PresentationSessions.estAEnvoyer(session(1, sync = StatutSync.ECHEC_SYNC)))
        assertTrue(PresentationSessions.estAEnvoyer(session(1, TypeOperation.COMMANDE)))

        assertFalse("brouillon", PresentationSessions.estAEnvoyer(session(1, statut = StatutSession.BROUILLON)))
        assertFalse("déjà arrivée", PresentationSessions.estAEnvoyer(session(1, sync = StatutSync.SYNCHRONISEE)))
        assertFalse("type refusé", PresentationSessions.estAEnvoyer(session(1, TypeOperation.ENTREE)))
        assertFalse("sans dépôt", PresentationSessions.estAEnvoyer(session(1, lieu = null)))
        assertFalse("dépôt blanc", PresentationSessions.estAEnvoyer(session(1, lieu = " ")))
    }

    @Test
    fun `filtrer combine type et a envoyer en gardant l'ordre`() {
        val toutes = listOf(
            session(4, TypeOperation.COMMANDE),
            session(3, sync = StatutSync.SYNCHRONISEE),
            session(2, TypeOperation.SORTIE),
            session(1),
        )
        assertEquals(listOf(4L, 3L, 2L, 1L), PresentationSessions.filtrer(toutes, null, false).map { it.idSession })
        assertEquals(listOf(3L, 1L), PresentationSessions.filtrer(toutes, TypeOperation.INVENTAIRE, false).map { it.idSession })
        assertEquals(listOf(4L, 1L), PresentationSessions.filtrer(toutes, null, true).map { it.idSession })
        assertEquals(listOf(1L), PresentationSessions.filtrer(toutes, TypeOperation.INVENTAIRE, true).map { it.idSession })
        assertEquals(emptyList<Long>(), PresentationSessions.filtrer(toutes, TypeOperation.SORTIE, true).map { it.idSession })
    }

    @Test
    fun `un brouillon s'ouvre dans la saisie, le reste dans le detail`() {
        assertEquals("saisie/7", PresentationSessions.routeOuverture(session(7, statut = StatutSession.BROUILLON)))
        assertEquals("saisie/8", PresentationSessions.routeOuverture(session(8, TypeOperation.ENTREE, StatutSession.BROUILLON)))
        assertEquals("detail/7", PresentationSessions.routeOuverture(session(7)))
        assertEquals("detail/9", PresentationSessions.routeOuverture(session(9, statut = StatutSession.EXPORTEE)))
    }

    @Test
    fun `etat vide propre a chaque filtre`() {
        val aucune = PresentationSessions.etatVide(null, false, aucuneSession = true)
        assertEquals("Aucune session", aucune.titre)
        assertFalse(aucune.proposerTout)

        assertEquals("Aucune pré-commande", PresentationSessions.etatVide(TypeOperation.COMMANDE, false, false).titre)
        assertEquals("Aucun inventaire", PresentationSessions.etatVide(TypeOperation.INVENTAIRE, false, false).titre)
        val rien = PresentationSessions.etatVide(null, true, false)
        assertEquals("Rien à envoyer", rien.titre)
        assertTrue(rien.proposerTout)
        assertTrue(PresentationSessions.etatVide(TypeOperation.COMMANDE, true, false).message.contains("Pré-commande"))
    }

    @Test
    fun `pluriel et libelles de puce`() {
        assertEquals("1 ligne", PresentationSessions.pluriel(1, "ligne"))
        assertEquals("0 ligne", PresentationSessions.pluriel(0, "ligne"))
        assertEquals("12 lignes", PresentationSessions.pluriel(12, "ligne"))
        assertEquals("Entrée", PresentationSessions.libellePuce(TypeOperation.ENTREE))
        assertEquals("Pré-commande", PresentationSessions.libellePuce(TypeOperation.COMMANDE))
    }

    // ---- Inventaire Odoo partagé (TASK-34.2) ----

    private fun partage(id: Long, statut: String = StatutSession.BROUILLON, inventaireOdooId: Long? = null) =
        SessionEntity(
            idSession = id, typeOperation = TypeOperation.INVENTAIRE, dateHeureDebut = "2026-12-01T09:00:00",
            statut = statut, lieu = "WH/MAGASIN CENTRAL PF", catalogue = Catalogue.ODOO, emplacementId = 8,
            inventaireOdooId = inventaireOdooId,
        )

    @Test
    fun `inventaire partage - a envoyer s'il reste des comptages non transmis`() {
        assertTrue(PresentationSessions.estAEnvoyer(partage(1), partagesNonEnvoyes = setOf(1L)))
        assertFalse(PresentationSessions.estAEnvoyer(partage(1), partagesNonEnvoyes = emptySet()))
    }

    @Test
    fun `inventaire partage ferme dans Odoo - plus rien a envoyer`() {
        val ferme = partage(1, statut = StatutSession.CLOTUREE, inventaireOdooId = 4792)
        assertFalse(PresentationSessions.estAEnvoyer(ferme, partagesNonEnvoyes = setOf(1L)))
    }

    @Test
    fun `filtre a envoyer - partage ouvert avec comptages, cloturee Nirgescom`() {
        val sessions = listOf(partage(1), partage(2), session(3))
        assertEquals(
            listOf(1L, 3L),
            PresentationSessions.filtrer(sessions, null, aEnvoyerSeulement = true, partagesNonEnvoyes = setOf(1L))
                .map { it.idSession },
        )
    }
}
