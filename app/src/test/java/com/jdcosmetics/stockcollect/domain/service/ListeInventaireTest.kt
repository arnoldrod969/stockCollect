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

/** La liste complète d'un inventaire Odoo complet, comme Odoo (TASK-34.8). */
class ListeInventaireTest {

    private val session = SessionEntity(
        idSession = 1,
        typeOperation = TypeOperation.INVENTAIRE,
        dateHeureDebut = "2026-12-01T09:00:00",
        statut = StatutSession.BROUILLON,
        lieu = "WH/MAGASIN CENTRAL PF",
        catalogue = Catalogue.ODOO,
        emplacementId = 8,
        modeInventaire = ModeInventaire.COMPLET,
        inventaireOdooId = 4800,
    )

    private fun ligne(idProduit: Long, quantite: Double, lot: String? = null, emplacement: Long? = null) =
        LigneCollecteEntity(
            idLigne = idProduit,
            idSession = 1,
            codeProduit = "C$idProduit",
            nomProduitSnap = "ARTICLE $idProduit",
            quantite = quantite,
            dateSaisie = "2026-12-01T09:10:00",
            idProduitOdoo = idProduit,
            lot = lot,
            emplacementId = emplacement,
        )

    private fun doc(
        idProduit: Long,
        theorique: Double,
        lot: String = "",
        emplacement: Long = 8,
        nomEmplacement: String? = null,
        compte: Double? = theorique,
        ecart: Double? = 0.0,
        tablettes: Double? = null,
        part: Double? = null,
        prefill: Boolean = true,
    ) = LigneOdooEntity(
        idSession = 1, idProduitOdoo = idProduit, lot = lot, emplacementId = emplacement,
        produit = "[C$idProduit] PRODUIT $idProduit", codeProduit = "C$idProduit", theorique = theorique,
        compte = compte, ecart = ecart, compteTablettes = tablettes, part = part, prefill = prefill,
        emplacement = nomEmplacement,
    )

    private fun article(idProduit: Long, stock: Double? = 4.0, nom: String = "ARTICLE $idProduit", suiviLot: Boolean = false) =
        ArticleOdooEntity(
            idProduitOdoo = idProduit, codeProduit = "C$idProduit", nomProduit = nom,
            dateImport = "2026-12-01T08:00:00", stock = stock, suiviLot = suiviLot,
        )

    private fun construire(
        lignes: List<LigneCollecteEntity> = emptyList(),
        document: List<LigneOdooEntity> = emptyList(),
        catalogue: List<ArticleOdooEntity> = emptyList(),
        deLEmplacement: Boolean = true,
    ) = ListeInventaire.construire(
        session, lignes, document, catalogue.associateBy { it.idProduitOdoo },
        catalogue.filter { (it.stock ?: 0.0) > 0.0 }, deLEmplacement,
    )

    @Test
    fun document_toutesLesLignes_commeOdoo() {
        val liste = construire(
            lignes = listOf(ligne(2, 40.0), ligne(5, 1.0, lot = "L1", emplacement = 99), ligne(6, 2.0)),
            document = listOf(
                doc(1, 45.0),                                              // en stock, pas comptée
                doc(2, 45.0, tablettes = 42.0, part = 40.0, compte = 42.0), // comptée ici et par une autre
                doc(3, 0.0),                                               // à 0 aujourd'hui
                doc(4, 3.0, compte = 2.0, prefill = false, ecart = -1.0),   // saisie dans Odoo web
                doc(5, 5.0, lot = "L1", emplacement = 99, nomEmplacement = "MAGASIN CENTRAL PF/Retours"),
            ),
            catalogue = listOf(article(1, nom = "EAU DE TOILETTE ÉTÉ")),
        )
        assertEquals(ListeInventaire.Source.DOCUMENT, liste.source)
        // Une ligne par (article, lot, emplacement), plus le comptage local absent du document.
        assertEquals(listOf("odoo:1", "odoo:2", "odoo:3", "odoo:4", "odoo:5|L1@99", "odoo:6"), liste.elements.map { it.cle })
        val parCle = liste.elements.associateBy { it.cle }

        val e1 = parCle.getValue("odoo:1")
        assertEquals("EAU DE TOILETTE ÉTÉ", e1.nom)
        assertFalse(e1.comptee)
        assertEquals("En stock 45 · Pas encore compté", ListeInventaire.valeurs(e1, liste.source))

        val e2 = parCle.getValue("odoo:2")
        assertTrue(e2.comptee)
        assertEquals(
            "En stock 45 · Total 42 : vous 40, autres tablettes 2 · Écart −3",
            ListeInventaire.valeurs(e2, liste.source),
        )

        assertEquals("En stock 3 · Compté 2 · Écart −1", ListeInventaire.valeurs(parCle.getValue("odoo:4"), liste.source))

        val e5 = parCle.getValue("odoo:5|L1@99")
        assertEquals(99L, e5.emplacementId)
        assertEquals("C5 · lot L1 · Retours", ListeInventaire.detail(e5))
        assertTrue(e5.comptee)

        // Comptée ici, absente du document lu : son stock y vaut 0.
        assertEquals("En stock 0 · Écart +2", ListeInventaire.valeurs(parCle.getValue("odoo:6"), liste.source))
    }

    @Test
    fun filtrer_enStockParDefaut_retrouveLes220() {
        val liste = construire(
            lignes = listOf(ligne(3, 1.0)),
            document = listOf(doc(1, 45.0), doc(2, 0.0), doc(3, 0.0), doc(4, 2.0, compte = 1.0, prefill = false)),
        )
        val parDefaut = ListeInventaire.filtrer(liste.elements, ListeInventaire.Filtre())
        // En stock, ou compté sur cette tablette (un article à 0 compté reste visible).
        assertEquals(listOf("odoo:1", "odoo:3", "odoo:4"), parDefaut.visibles.map { it.cle })
        assertEquals(1, parDefaut.masquees)
        assertEquals("1 ligne masquée par les filtres", ListeInventaire.avisMasquees(parDefaut))

        val aCompter = ListeInventaire.filtrer(liste.elements, ListeInventaire.Filtre(aCompterSeulement = true))
        assertEquals(listOf("odoo:1"), aCompter.visibles.map { it.cle })

        val tout = ListeInventaire.filtrer(liste.elements, ListeInventaire.Filtre(enStockSeulement = false))
        assertEquals(4, tout.visibles.size)
        assertNull(ListeInventaire.avisMasquees(tout))
    }

    @Test
    fun filtrer_texte_codeNomLotEmplacement_sansAccentsNiCasse() {
        val liste = construire(
            document = listOf(
                doc(1, 1.0),
                doc(2, 1.0, lot = "LX9"),
                doc(3, 1.0, emplacement = 99, nomEmplacement = "Retours Marché"),
            ),
            catalogue = listOf(article(1, nom = "EAU ÉTÉ")),
        )
        fun cherche(t: String) = ListeInventaire.filtrer(liste.elements, ListeInventaire.Filtre(texte = t)).visibles.map { it.cle }
        assertEquals(listOf("odoo:1"), cherche("ete"))
        assertEquals(listOf("odoo:2|LX9"), cherche("lx9"))
        assertEquals(listOf("odoo:3@99"), cherche("marche"))
        assertEquals(listOf("odoo:2|LX9"), cherche(" c2 "))
        // Le texte d'abord : les puces ne comptent que ce qui y répond.
        val vue = ListeInventaire.filtrer(liste.elements, ListeInventaire.Filtre(texte = "zzz"))
        assertEquals(0, vue.masquees)
    }

    @Test
    fun catalogue_sansDocument_articlesEnStockParProduit() {
        val liste = construire(
            lignes = listOf(ligne(2, 3.0, lot = "L1")),
            catalogue = listOf(article(1), article(2), article(3, suiviLot = true), article(4, stock = 0.0)),
        )
        assertEquals(ListeInventaire.Source.CATALOGUE, liste.source)
        assertEquals(listOf("odoo:1", "odoo:2", "odoo:3"), liste.elements.map { it.cle })
        // Un lot compté couvre le produit (le catalogue est par produit), sans ligne en double.
        assertTrue(liste.elements[1].comptee)
        assertTrue(liste.elements[2].lotAChoisir)
        assertEquals("En stock 4 · Compté", ListeInventaire.valeurs(liste.elements[1], liste.source))
    }

    @Test
    fun aucune_source_seulementLesComptagesDeLaTablette() {
        val liste = construire(lignes = listOf(ligne(1, 2.0)), deLEmplacement = false, catalogue = listOf(article(1)))
        assertEquals(ListeInventaire.Source.AUCUNE, liste.source)
        assertEquals(listOf("odoo:1"), liste.elements.map { it.cle })
        assertEquals("Stock inconnu", ListeInventaire.valeurs(liste.elements[0], liste.source))
    }

    @Test
    fun avisPreparation() {
        assertEquals(
            "Préparation de la liste dans Odoo : 2400 / 6378 lignes. Rafraîchissez dans une minute pour voir la suite.",
            ListeInventaire.avisPreparation(2400, 6378),
        )
        assertNull(ListeInventaire.avisPreparation(6378, 6378))
    }
}
