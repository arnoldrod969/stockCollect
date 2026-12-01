package com.jdcosmetics.stockcollect.ui.accueil

import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeAccueilTest {

    private fun session(
        id: Long = 1,
        type: String = TypeOperation.INVENTAIRE,
        statut: String = StatutSession.CLOTUREE,
        sync: String = StatutSync.NON_SYNCHRONISEE,
        lieu: String? = "DEPOT CENTRAL",
        client: String? = null,
        numero: String? = null,
        nbLignes: Int = 3,
    ) = SessionEntity(
        idSession = id, typeOperation = type, dateHeureDebut = "2026-10-18T09:12:00", statut = statut,
        lieu = lieu, statutSync = sync, nomClient = client, numDocument = numero, nbLignes = nbLignes,
    )

    // ---- Ce qui compte comme « à envoyer » ----

    @Test
    fun cloturee_ou_exportee_non_envoyee_est_a_envoyer() {
        assertTrue(ResumeAccueil.estAEnvoyer(session()))
        assertTrue(ResumeAccueil.estAEnvoyer(session(statut = StatutSession.EXPORTEE)))
        assertTrue(ResumeAccueil.estAEnvoyer(session(sync = StatutSync.ECHEC_SYNC)))
        assertTrue(ResumeAccueil.estAEnvoyer(session(type = TypeOperation.COMMANDE)))
    }

    @Test
    fun brouillon_ou_deja_envoyee_n_est_pas_a_envoyer() {
        assertFalse(ResumeAccueil.estAEnvoyer(session(statut = StatutSession.BROUILLON)))
        assertFalse(ResumeAccueil.estAEnvoyer(session(sync = StatutSync.SYNCHRONISEE)))
        assertFalse(ResumeAccueil.estAEnvoyer(session(statut = StatutSession.EXPORTEE, sync = StatutSync.SYNCHRONISEE)))
    }

    @Test
    fun une_session_que_rien_ne_peut_envoyer_n_est_pas_comptee() {
        // Anciens types : le contrat ne les accepte pas, SyncService les refuse sans rien tenter.
        assertFalse(ResumeAccueil.estAEnvoyer(session(type = TypeOperation.ENTREE)))
        assertFalse(ResumeAccueil.estAEnvoyer(session(type = TypeOperation.SORTIE)))
        // Collectée avant le réglage d'un dépôt.
        assertFalse(ResumeAccueil.estAEnvoyer(session(lieu = null)))
        assertFalse(ResumeAccueil.estAEnvoyer(session(lieu = "  ")))
    }

    @Test
    fun le_filtre_garde_l_ordre() {
        val liste = listOf(session(1), session(2, type = TypeOperation.SORTIE), session(3))
        assertEquals(listOf(1L, 3L), ResumeAccueil.sessionsAEnvoyer(liste).map { it.idSession })
    }

    // ---- Textes ----

    @Test
    fun libelle_du_chiffre_cle_accorde() {
        assertEquals("session à envoyer", ResumeAccueil.libelleChiffreCle(0))
        assertEquals("session à envoyer", ResumeAccueil.libelleChiffreCle(1))
        assertEquals("sessions à envoyer", ResumeAccueil.libelleChiffreCle(2))
    }

    @Test
    fun titre_et_detail_d_une_session() {
        assertEquals("Inventaire · 18/10/2026", ResumeAccueil.titreSession(session()))
        assertEquals("Clôturée · 3 lignes", ResumeAccueil.detailSession(session()))
        assertEquals("Exportée · 1 ligne", ResumeAccueil.detailSession(session(statut = StatutSession.EXPORTEE, nbLignes = 1)))

        val commande = session(type = TypeOperation.COMMANDE, client = "Mme A. Diallo", numero = "CMD-D1-T1-20261018-0003")
        assertEquals("Pré-commande · Mme A. Diallo", ResumeAccueil.titreSession(commande))
        assertEquals("CMD-D1-T1-20261018-0003", ResumeAccueil.detailSession(commande))
    }

    @Test
    fun resume_du_comptage_et_du_catalogue() {
        assertEquals("47 articles · 312 unités", ResumeAccueil.resumeComptage(47, 312.0))
        assertEquals("1 article · 1,5 unité", ResumeAccueil.resumeComptage(1, 1.5))
        assertEquals("0 article · 0 unité", ResumeAccueil.resumeComptage(0, 0.0))
        assertEquals("1 article au catalogue", ResumeAccueil.resumeCatalogue(1, null))
        assertEquals(
            "12 345 articles au catalogue · importé le 17/02/2026",
            ResumeAccueil.resumeCatalogue(12345, "2026-02-17T08:00:00").replace(' ', ' '),
        )
    }

    // ---- Tout envoyer ----

    @Test
    fun seul_un_injoignable_interrompt_l_envoi() {
        assertTrue(ResumeAccueil.continuerApres(ResultatSync.Ok(3, 0)))
        assertTrue(ResumeAccueil.continuerApres(ResultatSync.Refuse("500")))
        assertTrue(ResumeAccueil.continuerApres(ResultatSync.Impossible("vide")))
        assertFalse(ResumeAccueil.continuerApres(ResultatSync.Reessayable("503")))
    }

    @Test
    fun bilan_tout_envoye() {
        assertEquals("2 sessions envoyées.", ResumeAccueil.bilanEnvoi(listOf(ResultatSync.Ok(3, 0), ResultatSync.Ok(1, 0)), 0))
    }

    @Test
    fun un_201_tout_ignore_est_un_succes_deja_recu() {
        val bilan = ResumeAccueil.bilanEnvoi(listOf(ResultatSync.Ok(0, 5)), 0)
        assertEquals("1 session envoyée (dont 1 déjà reçue).", bilan)
    }

    @Test
    fun un_seul_echec_donne_son_motif() {
        val bilan = ResumeAccueil.bilanEnvoi(listOf(ResultatSync.Refuse("Clé d'API refusée.")), 0)
        assertEquals("Clé d'API refusée.", bilan)
    }

    @Test
    fun succes_et_echecs_melanges() {
        val bilan = ResumeAccueil.bilanEnvoi(listOf(ResultatSync.Ok(1, 0), ResultatSync.Refuse("x"), ResultatSync.Impossible("y")), 0)
        assertEquals("1 session envoyée, 2 en échec. Le motif est indiqué sous chaque session.", bilan)
    }

    @Test
    fun interruption_annonce_les_sessions_non_tentees() {
        val bilan = ResumeAccueil.bilanEnvoi(listOf(ResultatSync.Ok(1, 0), ResultatSync.Reessayable("WiFi")), 2)
        assertEquals(
            "1 session envoyée, 1 en échec. Envoi interrompu : Nirgescom est injoignable, " +
                "2 sessions n'ont pas été tentées. Réessayez une fois le WiFi revenu.",
            bilan,
        )
    }

    // ---- Mode Odoo (TASK-33.3) : le serveur nommé, jamais Nirgescom ----

    @Test
    fun mode_odoo_nomme_odoo_dans_le_bilan_et_les_messages() {
        val bilan = ResumeAccueil.bilanEnvoi(
            listOf(ResultatSync.Ok(3, 0), ResultatSync.Reessayable("Serveur injoignable.")),
            nonTentees = 1,
            systeme = "Odoo",
        )
        assertTrue(bilan, bilan.contains("Odoo est injoignable"))
        assertFalse(bilan, bilan.contains("Nirgescom"))
        assertEquals("Envoyée à Odoo.", ResumeAccueil.messageDe(ResultatSync.Ok(1, 0), "Odoo"))
        assertEquals("À envoyer à Odoo", ResumeAccueil.titreAEnvoyer("Odoo"))
    }

    @Test
    fun resume_catalogue_odoo_dit_lu_le() {
        assertEquals(
            "6 325 articles au catalogue Odoo · lu le 16/11/2026",
            ResumeAccueil.resumeCatalogue(6325, "2026-11-16T09:00:00", modeOdoo = true)
                .replace(' ', ' ').replace(' ', ' '),
        )
    }
}
