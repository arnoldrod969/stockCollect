package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import org.junit.Assert.*
import org.junit.Test

/**
 * Contenu du corps de `POST /documents` (SPEC §4.2), avant sa transcription `org.json`.
 * TASK-19 : un inventaire part exactement comme avant ; une pré-commande porte en plus son numéro,
 * son client et le prix figé de chaque ligne.
 */
class CorpsEnvoiTest {

    private val uuid = "8f3c2a1e-4b7d-4f6a-9c2e-1d5b7a9e3f01"

    private fun session(type: String) = SessionEntity(
        idSession = 1,
        typeOperation = type,
        dateHeureDebut = "2026-09-08T10:00:00",
        dateHeureCloture = "2026-09-08T11:05:00",
        statut = StatutSession.CLOTUREE,
        lieu = "DEPOT SUPER MARCHE PREVA",
        uuidSession = uuid,
        nomClient = if (type == TypeOperation.COMMANDE) "Mme Ngo Bakang" else null,
        numDocument = if (type == TypeOperation.COMMANDE) "CMD-22020104-T2-20260908-0007" else null
    )

    private fun ligne(codeBarre: String?, prix: Double?) = LigneCollecteEntity(
        idSession = 1,
        codeProduit = "1001010033",
        codeBarreScanne = codeBarre,
        nomProduitSnap = "CREME CAROLIGHT CONGO 300ML",
        quantite = 2.0,
        dateSaisie = "2026-09-08T10:30:00",
        prixVenteSnap = prix
    )

    @Test
    fun `inventaire - memes cles et memes valeurs qu'avant TASK-19`() {
        val corps = CorpsEnvoi.construire(
            session(TypeOperation.INVENTAIRE), uuid, "support-it",
            listOf(ligne("9501101370104", null)), "2026-09-08T12:00:00"
        )
        assertEquals(
            listOf(
                "session_id", "magasin", "type_operation", "date_heure_cloture", "utilisateur",
                "num_document", "nom_client", "lignes"
            ),
            corps.keys.toList()
        )
        assertEquals(uuid, corps["session_id"])
        assertEquals("DEPOT SUPER MARCHE PREVA", corps["magasin"])
        assertEquals("INVENTAIRE", corps["type_operation"])
        assertEquals("2026-09-08T11:05:00", corps["date_heure_cloture"])
        assertEquals("support-it", corps["utilisateur"])
        assertTrue(corps.containsKey("num_document") && corps["num_document"] == null)
        assertTrue(corps.containsKey("nom_client") && corps["nom_client"] == null)
        assertEquals(
            listOf(
                mapOf(
                    "code_barre" to "9501101370104",
                    "code_produit" to "1001010033",
                    "nom_produit" to "CREME CAROLIGHT CONGO 300ML",
                    "quantite" to 2.0,
                    "prix_vente" to null
                )
            ),
            corps["lignes"]
        )
    }

    @Test
    fun `session Odoo comptee avec un compte - l'emplacement part en plus, rien d'autre ne change`() {
        val sansEmplacement = CorpsEnvoi.construire(
            session(TypeOperation.INVENTAIRE), uuid, "Awa Diallo",
            listOf(ligne("9501101370104", null)), "2026-09-08T12:00:00"
        )
        val corps = CorpsEnvoi.construire(
            session(TypeOperation.INVENTAIRE).copy(emplacementId = 8L), uuid, "Awa Diallo",
            listOf(ligne("9501101370104", null)), "2026-09-08T12:00:00"
        )
        assertFalse(sansEmplacement.containsKey("emplacement_id"))
        assertEquals(8L, corps["emplacement_id"])
        assertEquals(sansEmplacement, corps - "emplacement_id")
    }

    @Test
    fun `mode partiel ou complet envoye seulement s'il est pose`() {
        // TASK-33.4 : une session sans mode (Nirgescom, Odoo d'avant) garde son corps à l'octet.
        val sansMode = CorpsEnvoi.construire(
            session(TypeOperation.INVENTAIRE).copy(emplacementId = 8L), uuid, "Awa Diallo",
            listOf(ligne("9501101370104", null)), "2026-09-08T12:00:00"
        )
        val complet = CorpsEnvoi.construire(
            session(TypeOperation.INVENTAIRE).copy(emplacementId = 8L, modeInventaire = ModeInventaire.COMPLET),
            uuid, "Awa Diallo", listOf(ligne("9501101370104", null)), "2026-09-08T12:00:00"
        )
        assertFalse(sansMode.containsKey("mode"))
        assertEquals("COMPLET", complet["mode"])
        assertEquals(sansMode, complet - "mode")
    }

    @Test
    fun `inventaire - un prix present en base n'est jamais envoye`() {
        val corps = CorpsEnvoi.construire(
            session(TypeOperation.INVENTAIRE), uuid, "T2",
            listOf(ligne(null, 1500.0)), "2026-09-08T12:00:00"
        )
        val l = (corps["lignes"] as List<*>).single() as Map<*, *>
        assertTrue(l.containsKey("prix_vente") && l["prix_vente"] == null)
        assertTrue(l.containsKey("code_barre") && l["code_barre"] == null)
    }

    @Test
    fun `commande - numero, client et prix figes`() {
        val corps = CorpsEnvoi.construire(
            session(TypeOperation.COMMANDE), uuid, "T2",
            listOf(ligne("9501101370104", 2000.0)), "2026-09-08T12:00:00"
        )
        assertEquals("COMMANDE", corps["type_operation"])
        assertEquals("CMD-22020104-T2-20260908-0007", corps["num_document"])
        assertEquals("Mme Ngo Bakang", corps["nom_client"])
        val l = (corps["lignes"] as List<*>).single() as Map<*, *>
        assertEquals(2000.0, l["prix_vente"])
        assertFalse("hash_ligne n'est jamais envoyé", l.containsKey("hash_ligne"))
    }

    @Test
    fun `utilisateur vide envoye en null, date de repli sans cloture`() {
        val corps = CorpsEnvoi.construire(
            session(TypeOperation.INVENTAIRE).copy(dateHeureCloture = null), uuid, "  ",
            listOf(ligne(null, null)), "2026-09-08T12:00:00"
        )
        assertTrue(corps.containsKey("utilisateur") && corps["utilisateur"] == null)
        assertEquals("2026-09-08T12:00:00", corps["date_heure_cloture"])
    }
}
