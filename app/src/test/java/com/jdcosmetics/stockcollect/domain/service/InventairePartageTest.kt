package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.remote.ErreurComptage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Inventaire Odoo partagé côté tablette (TASK-34.2) : quelles sessions suivent ces règles, ce qui
 * reste à transmettre, ce qui ne se retire plus, et ce qu'on en dit.
 */
class InventairePartageTest {

    private fun session(
        catalogue: String = Catalogue.ODOO,
        type: String = TypeOperation.INVENTAIRE,
        statut: String = StatutSession.BROUILLON,
        emplacementId: Long? = 8,
        inventaireOdooId: Long? = null,
        etatOdoo: String? = null,
    ) = SessionEntity(
        idSession = 1,
        typeOperation = type,
        dateHeureDebut = "2026-12-01T09:00:00",
        statut = statut,
        lieu = "WH/MAGASIN CENTRAL PF",
        catalogue = catalogue,
        emplacementId = emplacementId,
        modeInventaire = ModeInventaire.PARTIEL,
        inventaireOdooId = inventaireOdooId,
        etatOdoo = etatOdoo,
    )

    private fun ligne(id: Long, quantite: Double, envoyee: Double? = null, idProduit: Long = 32139, lot: String? = null) =
        LigneCollecteEntity(
            idLigne = id,
            idSession = 1,
            codeProduit = "00104",
            nomProduitSnap = "ARTICLE",
            quantite = quantite,
            dateSaisie = "2026-12-01T09:10:00",
            idProduitOdoo = idProduit,
            lot = lot,
            quantiteEnvoyee = envoyee,
        )

    @Test
    fun concerne_brouillonOdooAvecEmplacement() {
        assertTrue(InventairePartage.concerne(session()))
    }

    @Test
    fun concerne_pasNirgescomNiPrecommandeNiSansEmplacement() {
        assertFalse(InventairePartage.concerne(session(catalogue = Catalogue.NIRGESCOM)))
        assertFalse(InventairePartage.concerne(session(type = TypeOperation.COMMANDE)))
        assertFalse(InventairePartage.concerne(session(emplacementId = null)))
    }

    @Test
    fun concerne_ancienneSessionOdooClotureeJamaisRattachee_gardeSonChemin() {
        assertFalse(InventairePartage.concerne(session(statut = StatutSession.CLOTUREE)))
        assertFalse(InventairePartage.concerne(session(statut = StatutSession.EXPORTEE)))
    }

    @Test
    fun concerne_inventaireFermeDansOdoo_resteConcerne() {
        assertTrue(
            InventairePartage.concerne(
                session(statut = StatutSession.CLOTUREE, inventaireOdooId = 4792, etatOdoo = EtatOdoo.VALIDE)
            )
        )
    }

    @Test
    fun nonTransmises_jamaisEnvoyeeOuChangeeDepuis() {
        val lignes = listOf(
            ligne(1, 5.0, envoyee = 5.0),
            ligne(2, 3.0, envoyee = null),
            ligne(3, 4.0, envoyee = 2.0),
            ligne(4, 0.0, envoyee = 0.0),
        )
        assertEquals(2, InventairePartage.nombreNonTransmises(lignes))
    }

    @Test
    fun retirable_seulementJamaisEnvoyee() {
        assertTrue(InventairePartage.retirable(ligne(1, 2.0)))
        assertFalse(InventairePartage.retirable(ligne(1, 2.0, envoyee = 2.0)))
        // Corrigée à 0 après envoi : toujours là, toujours non retirable.
        assertFalse(InventairePartage.retirable(ligne(1, 0.0, envoyee = 2.0)))
    }

    @Test
    fun abandonnable_avantToutEnvoiSeulement() {
        assertTrue(InventairePartage.abandonnable(session(), listOf(ligne(1, 2.0))))
        // Rattachée dès sa création (TASK-34.3) mais rien d'envoyé : aucune part dans le document.
        assertTrue(InventairePartage.abandonnable(session(inventaireOdooId = 4792), listOf(ligne(1, 2.0))))
        assertFalse(InventairePartage.abandonnable(session(inventaireOdooId = 4792), listOf(ligne(1, 2.0, envoyee = 2.0))))
        assertFalse(InventairePartage.abandonnable(session(), listOf(ligne(1, 2.0, envoyee = 2.0))))
        // Hors inventaire partagé, la règle d'abandon d'avant s'applique (le DAO la garde).
        assertTrue(
            InventairePartage.abandonnable(session(catalogue = Catalogue.NIRGESCOM), listOf(ligne(1, 2.0, envoyee = 2.0)))
        )
    }

    @Test
    fun corps_toutesLesLignesAuFormatDePostDocuments() {
        val corps = InventairePartage.corps(listOf(ligne(1, 5.0, lot = "001")), "Awa Diallo")
        assertEquals("Awa Diallo", corps["utilisateur"])
        @Suppress("UNCHECKED_CAST")
        val lignes = corps["lignes"] as List<Map<String, Any?>>
        assertEquals(1, lignes.size)
        assertEquals(32139L, lignes[0]["id_produit_odoo"])
        assertEquals("001", lignes[0]["lot"])
        assertEquals(5.0, lignes[0]["quantite"])
        assertNull(lignes[0]["prix_vente"])
        assertEquals(setOf("lignes", "utilisateur"), corps.keys)
    }

    @Test
    fun corps_utilisateurVideDevientNull() {
        assertNull(InventairePartage.corps(emptyList(), " ")["utilisateur"])
    }

    @Test
    fun lignesRecues_sansLesArticlesRefusesParOdoo() {
        val a = ligne(1, 5.0, idProduit = 1)
        val b = ligne(2, 3.0, idProduit = 2, lot = "L1")
        val c = ligne(3, 3.0, idProduit = 2, lot = "L2")
        val erreurs = listOf(ErreurComptage(2, "00002", "L1", "lot inconnu"))
        assertEquals(listOf(a, c), InventairePartage.lignesRecues(listOf(a, b, c), erreurs))
        assertEquals(listOf(a, b, c), InventairePartage.lignesRecues(listOf(a, b, c), emptyList()))
    }

    @Test
    fun messageEnvoi_resteEnCoursEtNommeLesRefus() {
        val simple = InventairePartage.messageEnvoi(3, emptyList(), EtatOdoo.EN_COURS)
        assertTrue(simple, simple.startsWith("Comptages envoyés à Odoo : 3 articles."))
        assertTrue(simple.contains("continuer à compter"))
        assertFalse(simple.contains("\n\n"))

        val avecRefus = InventairePartage.messageEnvoi(
            1, listOf(ErreurComptage(2, "00002", "L1", "lot inconnu")), EtatOdoo.EN_COURS,
        )
        assertTrue(avecRefus.contains("1 article n'a pas été reconnu"))
        assertTrue(avecRefus.contains("• 00002 lot L1 : lot inconnu"))
    }

    @Test
    fun messageClos_signaleLesComptagesNonTransmis() {
        val sans = InventairePartage.messageClos(EtatOdoo.VALIDE, 0)
        assertTrue(sans.startsWith("L'inventaire a été validé dans Odoo"))
        assertFalse(sans.contains("pas été transmis"))

        val avec = InventairePartage.messageClos(EtatOdoo.ANNULE, 2)
        assertTrue(avec.startsWith("L'inventaire a été annulé"))
        assertTrue(avec.contains("2 comptages faits après le dernier envoi n'ont pas été transmis"))
        assertTrue(InventairePartage.messageClos(EtatOdoo.VALIDE, 1).contains("1 comptage fait après le dernier envoi n'a pas"))
    }

    @Test
    fun libelleEtat_documentOuPasEncoreEnvoye() {
        assertEquals("Pas encore envoyé", InventairePartage.libelleEtat(session()))
        assertEquals("En cours dans Odoo", InventairePartage.libelleEtat(session(inventaireOdooId = 1)))
        assertEquals(
            "Validé dans Odoo",
            InventairePartage.libelleEtat(session(inventaireOdooId = 1, etatOdoo = EtatOdoo.VALIDE)),
        )
        assertEquals(
            "Annulé dans Odoo",
            InventairePartage.libelleEtat(session(inventaireOdooId = 1, etatOdoo = EtatOdoo.ANNULE)),
        )
    }
}
