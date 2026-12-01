package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le reste à compter d'un inventaire Odoo complet (TASK-34.5). */
class ResteACompterTest {

    private fun session(mode: String? = ModeInventaire.COMPLET, luLe: String? = "2026-12-01T10:00:00") = SessionEntity(
        idSession = 1,
        typeOperation = TypeOperation.INVENTAIRE,
        dateHeureDebut = "2026-12-01T09:00:00",
        statut = StatutSession.BROUILLON,
        lieu = "WH/MAGASIN CENTRAL PF",
        catalogue = Catalogue.ODOO,
        emplacementId = 8,
        modeInventaire = mode,
        inventaireOdooId = 4800,
        etatOdooLuLe = luLe,
    )

    private fun ligne(idProduit: Long, lot: String? = null, quantite: Double = 1.0) = LigneCollecteEntity(
        idLigne = idProduit,
        idSession = 1,
        codeProduit = "C$idProduit",
        nomProduitSnap = "ARTICLE $idProduit",
        quantite = quantite,
        dateSaisie = "2026-12-01T09:10:00",
        idProduitOdoo = idProduit,
        lot = lot,
    )

    private fun doc(
        idProduit: Long,
        lot: String = "",
        emplacement: Long = 8,
        prefill: Boolean = true,
        theorique: Double? = 5.0,
        compte: Double? = 0.0,
        tablettes: Double? = null,
    ) = LigneOdooEntity(
        idSession = 1, idProduitOdoo = idProduit, lot = lot, emplacementId = emplacement,
        produit = "[C$idProduit] PRODUIT $idProduit", theorique = theorique, compte = compte,
        compteTablettes = tablettes, prefill = prefill,
    )

    private fun article(idProduit: Long, code: String = "C$idProduit", stock: Double? = 4.0) = ArticleOdooEntity(
        idProduitOdoo = idProduit, codeProduit = code, nomProduit = "ARTICLE $idProduit",
        dateImport = "2026-12-01T08:00:00", stock = stock,
    )

    private fun connu(etat: ResteACompter.Etat) = etat as ResteACompter.Etat.Connu

    @Test
    fun concerne_inventairePartageCompletSeulement() {
        assertTrue(ResteACompter.concerne(session()))
        assertFalse(ResteACompter.concerne(session(mode = ModeInventaire.PARTIEL)))
    }

    @Test
    fun document_restantsEtProgression() {
        val etat = connu(
            ResteACompter.calculer(
                session(),
                lignes = listOf(ligne(1)),
                lignesOdoo = listOf(
                    doc(1),                                    // compté ici (pas encore envoyé)
                    doc(2, tablettes = 3.0, compte = 3.0),     // compté par une autre tablette
                    doc(3, compte = 7.0),                      // zéro changé dans Odoo web
                    doc(4),                                    // reste à compter
                    doc(5, lot = "L1"),                        // reste à compter, par lot
                    doc(6, prefill = false, compte = 2.0, theorique = 2.0), // ajoutée dans Odoo web
                    doc(7, emplacement = 99),                  // sous-emplacement : à compter aussi
                    doc(8, prefill = false, theorique = 0.0, compte = 1.0, tablettes = 1.0), // hors stock, comptée
                    doc(9, theorique = 0.0),                   // à 0 aujourd'hui (TASK-34.7) : pas attendue
                    doc(10, theorique = 3.0, compte = 3.0),    // pré-remplie à l'On Hand : pas comptée
                ),
                catalogueEnStock = listOf(article(4, code = "A4")),
                catalogueDeLEmplacement = true,
            )
        )
        assertEquals(ResteACompter.Source.DOCUMENT, etat.source)
        assertEquals(8, etat.attendus)
        assertEquals(4, etat.comptes)
        assertEquals(listOf("odoo:4", "odoo:10", "odoo:5|L1", "odoo:7@99"), etat.restants.map { it.cle })
        assertEquals(99L, etat.restants[3].emplacementId)
        assertEquals("emplacement 99", etat.restants[3].emplacement)
        val a4 = etat.restants.first()
        assertEquals("A4", a4.codeProduit)
        assertEquals("ARTICLE 4", a4.nom)
        assertTrue(a4.article != null)
        val a5 = etat.restants[2]
        assertEquals("[C5] PRODUIT 5", a5.nom)
        assertNull(a5.article)
        assertEquals("L1", a5.lot)
        assertEquals("12 sur 230 comptés", ResteACompter.progression(etat.copy(comptes = 12, attendus = 230)))
        assertEquals("Reste 4 articles à compter", ResteACompter.titre(etat))
    }

    @Test
    fun document_sousEmplacementCompteIci_parSaCle() {
        val ici = ligne(7).copy(emplacementId = 99)
        val etat = connu(
            ResteACompter.calculer(session(), listOf(ici), listOf(doc(7), doc(7, emplacement = 99)), emptyList(), false)
        )
        // Compter dans le sous-emplacement ne couvre pas la ligne de l'emplacement de la session.
        assertEquals(listOf("odoo:7"), etat.restants.map { it.cle })
    }

    @Test
    fun compteeDansOdoo_prefillAZeroOuAlOnHand() {
        assertFalse(ResteACompter.estCompteeDansOdoo(doc(1, theorique = 5.0, compte = 0.0)))
        assertFalse(ResteACompter.estCompteeDansOdoo(doc(1, theorique = 5.0, compte = 5.0)))
        assertFalse(ResteACompter.estCompteeDansOdoo(doc(1, theorique = 5.0, compte = null)))
        assertTrue(ResteACompter.estCompteeDansOdoo(doc(1, theorique = 5.0, compte = 4.0)))
        assertTrue(ResteACompter.estCompteeDansOdoo(doc(1, theorique = 5.0, compte = 5.0, tablettes = 5.0)))
        assertTrue(ResteACompter.estCompteeDansOdoo(doc(1, prefill = false, theorique = 5.0, compte = 5.0)))
    }

    @Test
    fun document_unLotCompteNeCouvrePasLAutre() {
        val etat = connu(
            ResteACompter.calculer(
                session(),
                lignes = listOf(ligne(5, lot = "L1")),
                lignesOdoo = listOf(doc(5, lot = "L1"), doc(5, lot = "L2")),
                catalogueEnStock = emptyList(),
                catalogueDeLEmplacement = false,
            )
        )
        assertEquals(listOf("odoo:5|L2"), etat.restants.map { it.cle })
    }

    @Test
    fun document_compteAZeroIciCompte() {
        val etat = connu(
            ResteACompter.calculer(session(), listOf(ligne(1, quantite = 0.0)), listOf(doc(1)), emptyList(), false)
        )
        assertTrue(etat.restants.isEmpty())
        assertEquals("Tout l'emplacement est compté", ResteACompter.titre(etat))
    }

    @Test
    fun catalogue_horsLigneAvantToutDocument() {
        val etat = connu(
            ResteACompter.calculer(
                session(),
                lignes = listOf(ligne(1, lot = "L1")),
                lignesOdoo = emptyList(),
                catalogueEnStock = listOf(article(1), article(2, code = "B2"), article(3, code = "")),
                catalogueDeLEmplacement = true,
            )
        )
        assertEquals(ResteACompter.Source.CATALOGUE, etat.source)
        assertEquals(3, etat.attendus)
        assertEquals(1, etat.comptes)
        // Sans code en dernier.
        assertEquals(listOf("odoo:2", "odoo:3"), etat.restants.map { it.cle })
        assertNull(etat.restants[1].codeProduit)
        assertEquals("Reste 2 articles à compter", ResteACompter.titre(etat))
    }

    @Test
    fun inconnu_sansDocumentNiCatalogueDeLEmplacement() {
        assertEquals(
            ResteACompter.Etat.Inconnu,
            ResteACompter.calculer(session(), emptyList(), emptyList(), listOf(article(1)), catalogueDeLEmplacement = false),
        )
        assertEquals(
            ResteACompter.Etat.Inconnu,
            ResteACompter.calculer(session(), emptyList(), emptyList(), emptyList(), catalogueDeLEmplacement = true),
        )
    }

    @Test
    fun filtrer_codeNomLot_sansAccentsNiCasse() {
        val restants = listOf(
            ResteACompter.ArticleAttendu("odoo:1", 1, "11716", "EAU DE COLOGNE ÉTÉ", null, 1.0, null),
            ResteACompter.ArticleAttendu("odoo:2|LX9", 2, "20001", "SAVON", "LX9", 1.0, null),
        )
        assertEquals(listOf("odoo:1"), ResteACompter.filtrer(restants, "ete").map { it.cle })
        assertEquals(listOf("odoo:1"), ResteACompter.filtrer(restants, " 117").map { it.cle })
        assertEquals(listOf("odoo:2|LX9"), ResteACompter.filtrer(restants, "lx9").map { it.cle })
        assertEquals(2, ResteACompter.filtrer(restants, "").size)
    }

    @Test
    fun provenanceEtDetail() {
        val doc = ResteACompter.Etat.Connu(1, 0, emptyList(), ResteACompter.Source.DOCUMENT)
        assertEquals(
            "D'après le document Odoo lu le 01/12/2026 10:00, tablettes et Odoo web compris.",
            ResteACompter.provenance(doc, session()),
        )
        val cat = doc.copy(source = ResteACompter.Source.CATALOGUE)
        assertTrue(ResteACompter.provenance(cat, session()).startsWith("D'après le catalogue téléchargé"))
        assertEquals(
            "C1 · lot L1 · stock 4,5",
            ResteACompter.detail(ResteACompter.ArticleAttendu("odoo:1|L1", 1, "C1", "A", "L1", 4.5, article(1))),
        )
        assertEquals(
            "C1 · absent du catalogue téléchargé",
            ResteACompter.detail(ResteACompter.ArticleAttendu("odoo:1", 1, "C1", "A", null, null, null)),
        )
    }
}
