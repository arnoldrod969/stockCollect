package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Décisions pures de l'écran de saisie Compose (TASK-25). */
class LogiqueSaisieTest {

    private fun ajout(quantite: Double, creee: Boolean) =
        AnnulationAjout(idLigne = 7, cle = "P1", quantiteAjoutee = quantite, ligneCreee = creee)

    // ---- decisionAnnulation ----

    @Test
    fun annuler_unPlusUnQuiACreeLaLigne_laSupprime() {
        assertEquals(DecisionAnnulation.Supprimer, decisionAnnulation(1.0, ajout(1.0, creee = true)))
    }

    @Test
    fun annuler_unPlusUnSurUneLigneExistante_retrancheSeulementCeluiLa() {
        assertEquals(DecisionAnnulation.Remplacer(4.0), decisionAnnulation(5.0, ajout(1.0, creee = false)))
    }

    @Test
    fun annuler_ligneCreeePuisRecomptee_neJettePasLeTravail() {
        // Créée par le +1, puis passée à 6 au stepper : on retranche le +1, on ne supprime pas.
        assertEquals(DecisionAnnulation.Remplacer(5.0), decisionAnnulation(6.0, ajout(1.0, creee = true)))
    }

    @Test
    fun annuler_ligneDejaSupprimee_neFaitRien() {
        assertEquals(DecisionAnnulation.Rien, decisionAnnulation(null, ajout(1.0, creee = true)))
    }

    @Test
    fun annuler_neDescendJamaisSousZero() {
        // Quantité corrigée à 0.5 après un ajout de 2 : la ligne reste, à 0.
        assertEquals(DecisionAnnulation.Remplacer(0.0), decisionAnnulation(0.5, ajout(2.0, creee = false)))
    }

    @Test
    fun annuler_calculeEnDecimal_sansDerive() {
        // 3.3 - 1.1 en Double vaut 2.1999999999999997.
        assertEquals(DecisionAnnulation.Remplacer(2.2), decisionAnnulation(3.3, ajout(1.1, creee = false)))
    }

    // ---- ordonnerLignes / toucher ----

    private fun ligne(id: Long, code: String, date: String, quantite: Double = 1.0) = LigneCollecteEntity(
        idLigne = id, idSession = 1, codeProduit = code, nomProduitSnap = "Article $code",
        quantite = quantite, dateSaisie = date,
    )

    @Test
    fun ordonner_lesDerniersTouchesEnTete_puisLesPlusRecents() {
        val a = ligne(1, "A", "2026-10-21T08:00:00")
        val b = ligne(2, "B", "2026-10-21T08:05:00")
        val c = ligne(3, "C", "2026-10-21T08:10:00")
        val ordre = ordonnerLignes(listOf(a, b, c), recents = listOf("A"))
        assertEquals(listOf("A", "C", "B"), ordre.map { it.codeProduit })
    }

    @Test
    fun ordonner_sansRecents_plusRecenteDAbord_puisIdDecroissant() {
        val a = ligne(1, "A", "2026-10-21T08:00:00")
        val b = ligne(2, "B", "2026-10-21T08:00:00")
        assertEquals(listOf("B", "A"), ordonnerLignes(listOf(a, b), emptyList()).map { it.codeProduit })
    }

    @Test
    fun toucher_metEnTeteSansDoublon_etBorneLaListe() {
        assertEquals(listOf("B", "A", "C"), toucher(listOf("A", "B", "C"), "B"))
        assertEquals(listOf("D", "A"), toucher(listOf("A", "B"), "D", max = 2))
    }

    // ---- Chiffres ----

    @Test
    fun totalUnites_sansDerive() {
        val lignes = listOf(
            ligne(1, "A", "x", quantite = 1.1),
            ligne(2, "B", "x", quantite = 2.2),
        )
        assertEquals(3.3, totalUnites(lignes), 0.0)
        assertEquals(0.0, totalUnites(emptyList()), 0.0)
    }

    @Test
    fun formatUnites_entierSansDecimale_sinonCommePartout() {
        assertEquals("312", formatUnites(312.0))
        assertEquals("0", formatUnites(0.0))
        assertEquals("1,25", formatUnites(1.25))
    }

    @Test
    fun pluriel_etUnites_accordes() {
        assertEquals("1 article", pluriel(1, "article"))
        assertEquals("0 article", pluriel(0, "article"))
        assertEquals("47 articles", pluriel(47, "article"))
        assertEquals("unité", libelleUnites(1.0))
        assertEquals("unité", libelleUnites(1.5))
        assertEquals("unités", libelleUnites(2.0))
    }

    @Test
    fun montant_enDecimal() {
        assertEquals(0.3, montant(3.0, 0.1), 0.0)
        assertEquals(37500.0, montant(3.0, 12500.0), 0.0)
    }

    // ---- Envoi ----

    @Test
    fun envoi_renvoiApresCoupure_estPresenteCommeUnSucces() {
        val message = messageEnvoiReussi(ResultatSync.Ok(inserees = 0, ignorees = 12))
        assertTrue(message, message.startsWith("Nirgescom avait déjà reçu cette session"))
        assertTrue(message, "12 lignes" in message)
    }

    @Test
    fun envoi_premierEnvoi_etEnvoiPartiel() {
        assertEquals(
            "Session envoyée à Nirgescom : 1 ligne en tout.",
            messageEnvoiReussi(ResultatSync.Ok(inserees = 1, ignorees = 0)),
        )
        val partiel = messageEnvoiReussi(ResultatSync.Ok(inserees = 3, ignorees = 2))
        assertTrue(partiel, "3 lignes de plus" in partiel && "2 y étaient déjà" in partiel)
    }

    @Test
    fun `numero de pre-commande raccourci a son compteur`() {
        assertEquals("CMD-…-0001", numDocumentCourt("CMD-22020104-TAB01-20261021-0001"))
        assertEquals("CMD-…-0042", numDocumentCourt("CMD-220301A1-T2-20261021-0042"))
        assertEquals("SANSTIRET", numDocumentCourt("SANSTIRET"))
        assertEquals("A-B", numDocumentCourt("A-B"))
    }

    @Test
    fun `texte long coupe avec points de suspension`() {
        assertEquals("Pharmacie du Marché", couperTexte("Pharmacie du Marché", 24))
        assertEquals("Pharmacie du Grand Marc…", couperTexte("Pharmacie du Grand Marché Central", 24))
        assertEquals(24, couperTexte("Pharmacie du Grand Marché Central", 24).length)
    }

    // ---- Inventaire Odoo partagé (TASK-34.2) ----

    private fun ligneEnvoi(quantite: Double, envoyee: Double?) = LigneCollecteEntity(
        idSession = 1, codeProduit = "00104", nomProduitSnap = "ARTICLE", quantite = quantite,
        dateSaisie = "2026-12-01T09:00:00", idProduitOdoo = 32139, quantiteEnvoyee = envoyee,
    )

    @Test
    fun mentionEnvoi_ditCeQueOdooARecu() {
        assertEquals("Pas encore envoyé", mentionEnvoi(ligneEnvoi(3.0, null), partage = true))
        assertEquals("Envoyé", mentionEnvoi(ligneEnvoi(3.0, 3.0), partage = true))
        assertEquals("Envoyé : 2", mentionEnvoi(ligneEnvoi(3.0, 2.0), partage = true))
        assertEquals("Envoyé : 1,5", mentionEnvoi(ligneEnvoi(3.0, 1.5), partage = true))
        assertEquals(null, mentionEnvoi(ligneEnvoi(3.0, null), partage = false))
    }

    @Test
    fun contextePartage_emplacementEtatEtResteAEnvoyer() {
        val s = com.jdcosmetics.stockcollect.data.db.entity.SessionEntity(
            idSession = 1, typeOperation = "INVENTAIRE", dateHeureDebut = "2026-12-01T09:00:00",
            lieu = "WH/MAGASIN CENTRAL PF", catalogue = "ODOO", emplacementId = 8,
        )
        assertEquals("Pas encore envoyé · 2 à envoyer · WH/MAGASIN CENTRAL PF", contextePartage(s, 2))
        // Rattachée à la création, encore vide : rien n'a été envoyé.
        assertEquals(
            "En cours dans Odoo · aucun comptage · WH/MAGASIN CENTRAL PF",
            contextePartage(s.copy(inventaireOdooId = 4792, etatOdoo = "EN_COURS"), 0),
        )
        val envoyee = s.copy(inventaireOdooId = 4792, etatOdoo = "EN_COURS", nbLignes = 1)
        assertEquals("En cours dans Odoo · tout est envoyé · WH/MAGASIN CENTRAL PF", contextePartage(envoyee, 0))
        // Fermé dans Odoo : ce qui reste n'est plus « à envoyer », il n'a pas été transmis.
        val annulee = envoyee.copy(etatOdoo = "ANNULE", statut = "CLOTUREE")
        assertEquals("Annulé dans Odoo · 1 non transmis · WH/MAGASIN CENTRAL PF", contextePartage(annulee, 1))
        assertEquals("Annulé dans Odoo · WH/MAGASIN CENTRAL PF", contextePartage(annulee, 0))
    }
}
