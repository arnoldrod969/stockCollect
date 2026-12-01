package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.PreremplissageOdoo
import com.jdcosmetics.stockcollect.data.remote.DocumentOdooOuvert
import com.jdcosmetics.stockcollect.data.remote.InventaireDistant
import com.jdcosmetics.stockcollect.data.remote.ResultatInventaire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Démarrage d'un inventaire Odoo rattaché au document de l'emplacement (TASK-34.3). */
class OuvertureInventaireTest {

    private fun inventaire(id: Long = 4792, mode: String? = ModeInventaire.PARTIEL, participants: List<String> = emptyList()) =
        InventaireDistant(
            id = id, nom = "StockCollect", mode = mode, etat = EtatOdoo.EN_COURS, emplacementId = 8,
            emplacement = "WH/MAGASIN CENTRAL PF", ouvertPar = "Awa Diallo", ouvertLe = "2026-12-01T09:00:00+01:00",
            participants = participants,
        )

    @Test
    fun creation_sansInventaireEnCours_rattache() {
        val d = OuvertureInventaire.decision(ResultatInventaire.Ok(inventaire()), attendu = null)
        assertEquals(OuvertureInventaire.Decision.Rattacher(inventaire()), d)
    }

    @Test
    fun rejoindre_celuiAccepte_rattache() {
        val d = OuvertureInventaire.decision(ResultatInventaire.Ok(inventaire(), rejoint = true), attendu = 4792)
        assertTrue(d is OuvertureInventaire.Decision.Rattacher)
    }

    @Test
    fun rejointAlorsQueLUtilisateurCreait_neCreeRien() {
        // Quelqu'un a ouvert un inventaire complet entre la consultation et « Commencer ».
        val ouvertEntreTemps = inventaire(id = 4800, mode = ModeInventaire.COMPLET)
        val d = OuvertureInventaire.decision(ResultatInventaire.Ok(ouvertEntreTemps, rejoint = true), attendu = null)
        assertTrue(d is OuvertureInventaire.Decision.Changement)
        d as OuvertureInventaire.Decision.Changement
        assertEquals(4800L, d.inventaire.id)
        assertTrue(d.message, d.message.contains("par Awa Diallo : inventaire complet"))
        assertTrue(d.message.contains("n'a pas été créée"))
    }

    @Test
    fun rejointUnAutreQueCeluiAccepte_neCreeRien() {
        val d = OuvertureInventaire.decision(ResultatInventaire.Ok(inventaire(id = 4801), rejoint = true), attendu = 4792)
        assertTrue(d is OuvertureInventaire.Decision.Changement)
    }

    @Test
    fun voulaitRejoindre_maisFermeEntreTemps_leNouveauEstRattache() {
        // 201 : celui visé a été fermé ; le nouveau est créé dans le mode que l'utilisateur a accepté.
        val d = OuvertureInventaire.decision(ResultatInventaire.Ok(inventaire(id = 4802)), attendu = 4792)
        assertTrue(d is OuvertureInventaire.Decision.Rattacher)
    }

    @Test
    fun sansReseau_refusExplique() {
        val d = OuvertureInventaire.decision(ResultatInventaire.Injoignable("timeout"), attendu = null)
        assertTrue(d is OuvertureInventaire.Decision.Refus)
        val message = (d as OuvertureInventaire.Decision.Refus).message
        assertTrue(message, message.startsWith("Pas de connexion au serveur. Un inventaire Odoo se démarre en ligne"))
        assertTrue(message.endsWith("\n\ntimeout"))
    }

    @Test
    fun autresRefus() {
        assertTrue(OuvertureInventaire.messageRefus(ResultatInventaire.NonAutorise("")).contains("n'a pas accès"))
        assertTrue(OuvertureInventaire.messageRefus(ResultatInventaire.CleRefusee("")).contains("a expiré"))
        assertTrue(OuvertureInventaire.messageRefus(ResultatInventaire.Indisponible("")).startsWith("Odoo ne répond pas"))
        assertTrue(OuvertureInventaire.messageRefus(ResultatInventaire.ConfigurationServeur("")).contains("informatique"))
        assertTrue(OuvertureInventaire.messageRefus(ResultatInventaire.ReponseInattendue(418, "")).startsWith("Le serveur a refusé"))
    }

    @Test
    fun mode_celuiDuDocument_partielParDefaut() {
        assertEquals(ModeInventaire.COMPLET, OuvertureInventaire.modeDe(inventaire(mode = ModeInventaire.COMPLET)))
        assertEquals(ModeInventaire.PARTIEL, OuvertureInventaire.modeDe(inventaire(mode = null)))
        assertEquals("Inventaire complet", OuvertureInventaire.libelleMode(inventaire(mode = ModeInventaire.COMPLET)))
        assertEquals("Inventaire partiel", OuvertureInventaire.libelleMode(inventaire(mode = "?")))
    }

    @Test
    fun description_quiQuandEtQuiYCompte() {
        assertEquals(
            "Ouvert par Awa Diallo le 01/12/2026 09:00. Vos comptages s'ajoutent aux leurs dans le même document Odoo.",
            OuvertureInventaire.description(inventaire()),
        )
        assertTrue(
            OuvertureInventaire.description(inventaire(participants = listOf("Awa Diallo", "Paul")))
                .contains("Y comptent déjà : Awa Diallo, Paul.")
        )
    }

    @Test
    fun autresDocuments_signalesSansBloquer() {
        assertNull(OuvertureInventaire.messageAutresDocuments(emptyList()))
        assertTrue(OuvertureInventaire.messageAutresDocuments(listOf(DocumentOdooOuvert(1, "INVENTAIRE MAGASIN CENTRAL")))!!
            .contains("(« INVENTAIRE MAGASIN CENTRAL »)"))
        assertTrue(
            OuvertureInventaire.messageAutresDocuments(listOf(DocumentOdooOuvert(1, "A"), DocumentOdooOuvert(2, "B")))!!
                .startsWith("2 autres documents")
        )
    }

    private fun document(
        id: Long = 77,
        mode: String = ModeInventaire.COMPLET,
        preremplissage: String? = PreremplissageOdoo.STOCK,
        rejoignable: Boolean = true,
        raison: String? = null,
    ) = DocumentOdooOuvert(
        id = id, nom = "Inventaire décembre", etat = "EN_COURS", creePar = "Awa",
        creeLe = "2026-12-01T07:00:00", mode = mode, preremplissage = preremplissage,
        rejoignable = rejoignable, raison = raison, connu = true,
    )

    @Test
    fun documentOdooWeb_aRejoindre_seulementSiLeServeurLeSait() {
        assertTrue(OuvertureInventaire.doitRejoindre(listOf(document())))
        // Serveur d'avant TASK-35 : signalé, jamais bloquant.
        assertFalse(OuvertureInventaire.doitRejoindre(listOf(DocumentOdooOuvert(77, "Inventaire IT"))))
        assertFalse(OuvertureInventaire.doitRejoindre(emptyList()))
    }

    @Test
    fun documentOdooWeb_carte() {
        val d = document()
        assertEquals("Rejoindre « Inventaire décembre »", OuvertureInventaire.titreDocument(d))
        assertEquals(ModeInventaire.COMPLET, OuvertureInventaire.modeDocument(d))
        assertTrue(OuvertureInventaire.descriptionDocument(d).startsWith("Ouvert dans Odoo par Awa le 01/12/2026 07:00."))
        assertTrue(OuvertureInventaire.descriptionDocument(d).contains("pré-rempli avec le stock"))
        assertEquals("Un article non compté garde son stock à la validation.", OuvertureInventaire.avertissementDocument(d))

        val zero = document(preremplissage = PreremplissageOdoo.ZERO)
        assertTrue(OuvertureInventaire.descriptionDocument(zero).contains("pré-rempli à 0"))
        assertEquals("Un article non compté passe à 0 à la validation.", OuvertureInventaire.avertissementDocument(zero))

        val partiel = document(mode = ModeInventaire.PARTIEL, preremplissage = null)
        assertEquals(ModeInventaire.PARTIEL, OuvertureInventaire.modeDocument(partiel))
        assertNull(OuvertureInventaire.avertissementDocument(partiel))

        val brouillon = document(rejoignable = false, raison = "Pas encore demarre dans Odoo")
        assertEquals("Pas encore demarre dans Odoo", OuvertureInventaire.avertissementDocument(brouillon))
    }

    @Test
    fun creationRefusee_documentOuvert_decisionDeRejoindre() {
        val d = document()
        val decision = OuvertureInventaire.decision(ResultatInventaire.DocumentsOuverts("deja ouvert", listOf(d)), null)
        assertTrue(decision is OuvertureInventaire.Decision.DocumentsOuverts)
        decision as OuvertureInventaire.Decision.DocumentsOuverts
        assertEquals(listOf(d), decision.documents)
        assertTrue(decision.message.contains("on ne peut que le rejoindre"))
        val bloque = OuvertureInventaire.decision(
            ResultatInventaire.DocumentsOuverts("x", listOf(document(rejoignable = false, raison = "Pas encore demarre."))), 77,
        ) as OuvertureInventaire.Decision.DocumentsOuverts
        assertTrue(bloque.message.contains("ne peut pas être rejoint depuis la tablette : Pas encore demarre."))
    }

    @Test
    fun rejoindreUnDocumentOdooWeb_attenduEstLeDocument() {
        // 201 : le document est adopté ; 409 avec ce même document : une autre tablette l'a déjà rejoint.
        val inv = inventaire(id = 77, mode = ModeInventaire.COMPLET).copy(rejoint = true, preremplissage = PreremplissageOdoo.ZERO)
        assertEquals(OuvertureInventaire.Decision.Rattacher(inv), OuvertureInventaire.decision(ResultatInventaire.Ok(inv), 77))
        assertEquals(
            OuvertureInventaire.Decision.Rattacher(inv),
            OuvertureInventaire.decision(ResultatInventaire.Ok(inv, rejoint = true), 77),
        )
        assertTrue(OuvertureInventaire.description(inv).startsWith("Ouvert dans Odoo"))
        assertTrue(OuvertureInventaire.avertissementInventaire(inv).endsWith("passe à 0 à la validation."))
    }
}
