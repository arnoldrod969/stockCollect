package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.remote.InventaireDistant
import com.jdcosmetics.stockcollect.data.remote.ResultatInventaire
import org.junit.Assert.assertEquals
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
        assertTrue(OuvertureInventaire.messageAutresDocuments(listOf("INVENTAIRE MAGASIN CENTRAL"))!!
            .contains("(« INVENTAIRE MAGASIN CENTRAL »)"))
        assertTrue(OuvertureInventaire.messageAutresDocuments(listOf("A", "B"))!!.startsWith("2 autres documents"))
    }
}
