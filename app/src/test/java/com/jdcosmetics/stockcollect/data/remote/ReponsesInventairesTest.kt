package com.jdcosmetics.stockcollect.data.remote

import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ce que veut dire chaque réponse des routes d'inventaire partagé d'odoo-api (TASK-34.1 / 34.2). */
class ReponsesInventairesTest {

    private fun inventaire(etat: String = EtatOdoo.EN_COURS) = InventaireDistant(
        id = 4792, nom = "StockCollect 01/12", mode = "PARTIEL", etat = etat,
        emplacementId = 8, emplacement = "WH/MAGASIN CENTRAL PF", ouvertPar = "Awa", ouvertLe = "2026-12-01T09:00:00",
    )

    private fun texte(t: String) = DetailApi.Texte(t)

    @Test
    fun chemins() {
        assertEquals("/api/inventaires/4792", ReponsesInventaires.cheminInventaire(4792))
        assertEquals("/api/inventaires/4792?session_id=abc", ReponsesInventaires.cheminInventaire(4792, "abc"))
        assertEquals("/api/inventaires/4792/sessions/abc", ReponsesInventaires.cheminSession(4792, "abc"))
    }

    @Test
    fun ok_200Et201_avecErreursDeResolution() {
        val erreurs = listOf(ErreurComptage(2, "00002", null, "inconnu"))
        val r = ReponsesInventaires.resultat(200, null, inventaire(), null, erreurs)
        assertEquals(ResultatInventaire.Ok(inventaire(), erreurs), r)
        val creation = ReponsesInventaires.resultat(201, null, inventaire(), null)
        assertTrue(creation is ResultatInventaire.Ok && !creation.rejoint)
    }

    @Test
    fun ok_sansInventaireLisible_estInattendu() {
        assertTrue(ReponsesInventaires.resultat(200, null, null, null) is ResultatInventaire.ReponseInattendue)
    }

    @Test
    fun conflit409_avecInventaireEnCours_estRejoint() {
        val r = ReponsesInventaires.resultat(409, texte("Un inventaire est deja en cours"), inventaire(), null)
        assertTrue(r is ResultatInventaire.Ok && r.rejoint)
    }

    @Test
    fun conflit409_documentClos_estClos() {
        val parEtat = ReponsesInventaires.resultat(409, texte("valide"), inventaire(EtatOdoo.VALIDE), EtatOdoo.VALIDE)
        assertEquals(ResultatInventaire.Clos(EtatOdoo.VALIDE, "valide"), parEtat)
        // Création sur un emplacement dont l'inventaire en cours vient d'être annulé.
        val parInventaire = ReponsesInventaires.resultat(409, null, inventaire(EtatOdoo.ANNULE), null)
        assertTrue(parInventaire is ResultatInventaire.Clos && parInventaire.etat == EtatOdoo.ANNULE)
    }

    @Test
    fun conflit409_sansInventaire_estUnConflit() {
        val r = ReponsesInventaires.resultat(409, texte("session_id 'x' appartient a un autre inventaire"), null, null)
        assertEquals(ResultatInventaire.Conflit("session_id 'x' appartient a un autre inventaire"), r)
    }

    @Test
    fun autresCodes() {
        assertTrue(ReponsesInventaires.resultat(401, null, null, null) is ResultatInventaire.CleRefusee)
        assertTrue(ReponsesInventaires.resultat(403, null, null, null) is ResultatInventaire.NonAutorise)
        assertTrue(ReponsesInventaires.resultat(404, null, null, null) is ResultatInventaire.Inconnu)
        assertTrue(ReponsesInventaires.resultat(500, null, null, null) is ResultatInventaire.ConfigurationServeur)
        assertTrue(ReponsesInventaires.resultat(503, null, null, null) is ResultatInventaire.Indisponible)
        assertTrue(ReponsesInventaires.resultat(418, null, null, null) is ResultatInventaire.ReponseInattendue)
    }

    @Test
    fun invalide422_garderLeMessageDeChaqueChamp() {
        val detail = DetailApi.Champs(
            listOf(ErreurChamp("lignes", "00036 lot 001 deja envoye : il ne peut plus etre retire"))
        )
        val r = ReponsesInventaires.resultat(422, detail, null, null)
        assertTrue(r is ResultatInventaire.Invalide && r.detail.contains("ne peut plus etre retire"))
    }

    @Test
    fun etatOdoo_closOuPas() {
        assertTrue(EtatOdoo.estClos(EtatOdoo.VALIDE))
        assertTrue(EtatOdoo.estClos(EtatOdoo.ANNULE))
        assertFalse(EtatOdoo.estClos(EtatOdoo.EN_COURS))
        assertFalse(EtatOdoo.estClos(null))
    }

    @Test
    fun emplacement_cheminEtLecture() {
        assertEquals("/api/inventaires?emplacement=8", ReponsesInventaires.cheminEmplacement(8))
        val it = DocumentOdooOuvert(77, "INVENTAIRE MAGASIN CENTRAL")
        assertEquals(
            ConsultationEmplacement.Libre(listOf(it)),
            ReponsesInventaires.emplacement(200, null, null, listOf(it)),
        )
        assertEquals(
            ConsultationEmplacement.EnCours(inventaire(), emptyList()),
            ReponsesInventaires.emplacement(200, null, inventaire(), emptyList()),
        )
        // Clos dans Odoo entre-temps : la place est libre.
        assertTrue(ReponsesInventaires.emplacement(200, null, inventaire(EtatOdoo.VALIDE), emptyList()) is ConsultationEmplacement.Libre)
        val refus = ReponsesInventaires.emplacement(403, texte("non autorise"), null, emptyList())
        assertEquals(ConsultationEmplacement.Echec(ResultatInventaire.NonAutorise("non autorise")), refus)
    }

    @Test
    fun creation_409_documentOuvertDansOdoo_sansInventaire() {
        val doc = DocumentOdooOuvert(77, "Inventaire IT", rejoignable = true, connu = true)
        val r = ReponsesInventaires.resultat(409, texte("deja ouvert"), null, null, documents = listOf(doc))
        assertEquals(ResultatInventaire.DocumentsOuverts("deja ouvert", listOf(doc)), r)
        // Un 409 avec l'inventaire en cours reste « rejoint », documents ou non.
        val rejoint = ReponsesInventaires.resultat(409, null, inventaire(), null, documents = listOf(doc))
        assertTrue(rejoint is ResultatInventaire.Ok && rejoint.rejoint)
        // Sans rien : le conflit d'avant.
        assertTrue(ReponsesInventaires.resultat(409, texte("x"), null, null) is ResultatInventaire.Conflit)
    }
}
