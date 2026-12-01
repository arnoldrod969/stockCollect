package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.remote.ConflitLigne
import com.jdcosmetics.stockcollect.data.remote.LigneDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les valeurs du document Odoo montrées par la tablette, et les conflits (TASK-34.4). */
class LignesOdooTest {

    private fun session(emplacementId: Long? = 8, luLe: String? = null) = SessionEntity(
        idSession = 1,
        typeOperation = TypeOperation.INVENTAIRE,
        dateHeureDebut = "2026-12-01T09:00:00",
        statut = StatutSession.BROUILLON,
        lieu = "WH/MAGASIN CENTRAL PF",
        catalogue = Catalogue.ODOO,
        emplacementId = emplacementId,
        modeInventaire = ModeInventaire.PARTIEL,
        inventaireOdooId = 4800,
        etatOdooLuLe = luLe,
    )

    private fun ligne(idProduit: Long = 32139, lot: String? = null, envoyee: Double? = null) = LigneCollecteEntity(
        idLigne = 1,
        idSession = 1,
        codeProduit = "00104",
        nomProduitSnap = "ARTICLE",
        quantite = 3.0,
        dateSaisie = "2026-12-01T09:10:00",
        idProduitOdoo = idProduit,
        lot = lot,
        quantiteEnvoyee = envoyee,
    )

    private fun odoo(
        idProduit: Long = 32139,
        lot: String = "",
        emplacement: Long = 8,
        theorique: Double? = 12.0,
        compte: Double? = 14.0,
        ecart: Double? = 2.0,
        tablettes: Double? = 14.0,
        part: Double? = 3.0,
        nature: String? = null,
        valeurOdoo: Double? = null,
        valeurTablettes: Double? = null,
        par: String? = null,
        le: String? = null,
        base: Double? = null,
    ) = LigneOdooEntity(
        idSession = 1,
        idProduitOdoo = idProduit,
        lot = lot,
        emplacementId = emplacement,
        theorique = theorique,
        compte = compte,
        ecart = ecart,
        compteTablettes = tablettes,
        part = part,
        conflitNature = nature,
        conflitValeurOdoo = valeurOdoo,
        conflitValeurTablettes = valeurTablettes,
        conflitModifiePar = par,
        conflitModifieLe = le,
        baseOdoo = base,
    )

    @Test
    fun versEntite_lotVideEtEmplacementDeLaSession() {
        val e = LignesOdoo.versEntite(
            1,
            LigneDocument(
                idProduitOdoo = 5, produit = "P", codeProduit = "C", lot = null, emplacementId = null,
                theorique = 1.0, compte = 2.0, ecart = 1.0, compteTablettes = 2.0, part = 2.0, prefill = false,
                conflit = ConflitLigne("modifiee_dans_odoo", 4.0, 2.0, "Awa", "2026-12-01T10:00:00"),
            ),
            emplacementSession = 8,
        )
        assertEquals("", e.lot)
        assertEquals(8L, e.emplacementId)
        assertEquals("modifiee_dans_odoo", e.conflitNature)
        assertEquals(4.0, e.conflitValeurOdoo!!, 0.0)
        assertEquals("Awa", e.conflitModifiePar)
        assertTrue(e.enConflit)
    }

    @Test
    fun parCle_cleDeLaLigne_sousEmplacementSuffixe() {
        val parCle = LignesOdoo.parCle(
            session(),
            listOf(odoo(lot = "L1"), odoo(idProduit = 7), odoo(idProduit = 9, lot = "L2", emplacement = 99)),
        )
        // La clé d'une ligne de l'emplacement de la session n'a pas changé (TASK-34.8).
        assertEquals(setOf("odoo:32139|L1", "odoo:7", "odoo:9|L2@99"), parCle.keys)
        assertEquals("odoo:32139|L1", ligne(lot = "L1").cle)
        assertEquals("odoo:9|L2@99", ligne(idProduit = 9, lot = "L2").copy(emplacementId = 99).cle)
        assertEquals(99L, LignesOdoo.sousEmplacement(session(), odoo(emplacement = 99)))
        assertEquals(null, LignesOdoo.sousEmplacement(session(), odoo(emplacement = 8)))
    }

    @Test
    fun valeurs_avantEnvoi_inconnues() {
        assertEquals("Valeurs Odoo connues après l'envoi", LignesOdoo.valeurs(ligne(), null))
    }

    @Test
    fun valeurs_envoyeeMaisPasEncoreLue() {
        assertEquals("Pas encore lu dans le document Odoo", LignesOdoo.valeurs(ligne(envoyee = 3.0), null))
    }

    @Test
    fun valeurs_lignesDuDocument_tellesQuelles() {
        assertEquals(
            "En stock 12 · Compté 14 · Écart +2 · Vous 3",
            LignesOdoo.valeurs(ligne(envoyee = 3.0), odoo()),
        )
        assertEquals(
            "En stock 10,5 · Compté 8,25 · Écart −2,25 · Vous 8,25",
            LignesOdoo.valeurs(ligne(envoyee = 3.0), odoo(theorique = 10.5, compte = 8.25, ecart = -2.25, part = 8.25)),
        )
        assertEquals(
            "En stock 4 · Compté 4 · Écart 0",
            LignesOdoo.valeurs(ligne(envoyee = 3.0), odoo(theorique = 4.0, compte = 4.0, ecart = 0.0, part = null)),
        )
    }

    @Test
    fun valeurs_sansLigneDansOdoo() {
        assertEquals(
            "Pas de ligne dans Odoo · Tablettes 5 · Vous 3",
            LignesOdoo.valeurs(ligne(envoyee = 3.0), odoo(theorique = null, compte = null, ecart = null, tablettes = 5.0)),
        )
    }

    @Test
    fun messageConflit_parNature_avecAuteurEtDate() {
        assertEquals(
            "Modifiée dans Odoo par Awa le 01/12/2026 10:05 : 9. Les tablettes ont compté 14.",
            LignesOdoo.messageConflit(
                odoo(nature = LignesOdoo.NATURE_MODIFIEE, valeurOdoo = 9.0, valeurTablettes = 14.0, par = "Awa", le = "2026-12-01T10:05:00")
            ),
        )
        assertEquals(
            "Ligne saisie dans Odoo : 2. Les tablettes ont compté 3.",
            LignesOdoo.messageConflit(odoo(nature = LignesOdoo.NATURE_AJOUTEE, valeurOdoo = 2.0, valeurTablettes = 3.0)),
        )
        assertEquals(
            "Ligne supprimée dans Odoo par Awa. Les tablettes ont compté 3.",
            LignesOdoo.messageConflit(odoo(nature = LignesOdoo.NATURE_SUPPRIMEE, valeurTablettes = 3.0, par = "Awa")),
        )
        assertEquals(
            "La valeur d'Odoo (9) avait été gardée ; le comptage des tablettes a changé depuis : 15.",
            LignesOdoo.messageConflit(odoo(nature = LignesOdoo.NATURE_CHANGE_APRES_CHOIX, valeurOdoo = 9.0, valeurTablettes = 15.0)),
        )
    }

    @Test
    fun libellesDesChoix() {
        val modifiee = odoo(nature = LignesOdoo.NATURE_MODIFIEE, valeurOdoo = 9.0, valeurTablettes = 14.0)
        assertEquals("Garder la valeur d'Odoo : 9", LignesOdoo.libelleGarder(modifiee))
        assertEquals("Écrire le comptage des tablettes : 14", LignesOdoo.libelleEcrire(modifiee))
        assertEquals(
            "Garder Odoo : pas de ligne pour cet article",
            LignesOdoo.libelleGarder(odoo(nature = LignesOdoo.NATURE_SUPPRIMEE, valeurTablettes = 3.0)),
        )
    }

    @Test
    fun conflits_comptesSurLesLignesDeLaTablette() {
        val parCle = LignesOdoo.parCle(
            session(),
            listOf(
                odoo(nature = LignesOdoo.NATURE_MODIFIEE),
                odoo(idProduit = 7, nature = LignesOdoo.NATURE_AJOUTEE),
                odoo(idProduit = 8),
            ),
        )
        // L'article 7 est en conflit, mais cette tablette ne l'a pas compté.
        assertEquals(1, LignesOdoo.nombreConflits(listOf(ligne(), ligne(idProduit = 8)), parCle))
        assertNull(LignesOdoo.avisConflits(0))
        assertTrue(LignesOdoo.avisConflits(1)!!.startsWith("1 ligne en conflit"))
        assertTrue(LignesOdoo.avisConflits(2)!!.startsWith("2 lignes en conflit"))
    }

    private fun saisie(quantite: Double, lot: String? = null) = ligne(lot = lot).copy(quantite = quantite)

    @Test
    fun enDirect_onHandDuDocument_ecartDeLaQuantiteSaisie() {
        val v = LignesOdoo.enDirect(saisie(40.0), odoo(theorique = 45.0, tablettes = null, part = null), documentLu = true, stockCatalogue = 99.0)
        assertEquals(45.0, v.onHand!!, 0.0)
        assertEquals(-5.0, v.ecart!!, 0.0)
        assertEquals("En stock 45 · Écart −5", LignesOdoo.texteEnDirect(v))
        // La quantité change : l'écart suit, sans envoi.
        assertEquals("En stock 45 · Écart +2", LignesOdoo.texteEnDirect(LignesOdoo.enDirect(saisie(47.0), odoo(theorique = 45.0, tablettes = null, part = null), true, null)))
    }

    @Test
    fun enDirect_autresTablettes_totalEtVous() {
        // Lu : total des tablettes 14 dont ma part 3 ; je corrige ma part à 5.
        val v = LignesOdoo.enDirect(saisie(5.0), odoo(theorique = 12.0, tablettes = 14.0, part = 3.0), true, null)
        assertEquals(11.0, v.autres, 0.0)
        assertEquals(16.0, v.total, 0.0)
        assertEquals("En stock 12 · Total 16 : vous 5, autres tablettes 11 · Écart +4", LignesOdoo.texteEnDirect(v))
    }

    @Test
    fun enDirect_additionne_odooWebDansLeTotal() {
        // Additionner (TASK-35) : Odoo web 3 gardé ; les tablettes 6 dont moi 4.
        val v = LignesOdoo.enDirect(saisie(4.0), odoo(theorique = 12.0, tablettes = 6.0, part = 4.0, base = 3.0), true, null)
        assertEquals(9.0, v.total, 0.0)
        assertEquals("En stock 12 · Total 9 : vous 4, autres tablettes 2, Odoo web 3 · Écart −3", LignesOdoo.texteEnDirect(v))
        val seul = LignesOdoo.enDirect(saisie(4.0), odoo(theorique = 12.0, tablettes = 4.0, part = 4.0, base = 3.0), true, null)
        assertEquals("En stock 12 · Total 7 : vous 4, Odoo web 3 · Écart −5", LignesOdoo.texteEnDirect(seul))
    }

    @Test
    fun conflit_additionner_seulementSiOdooPorteUneValeur() {
        val ajoutee = odoo(nature = LignesOdoo.NATURE_AJOUTEE, valeurOdoo = 5.0, valeurTablettes = 2.0)
        assertTrue(LignesOdoo.peutAdditionner(ajoutee))
        assertEquals(
            "Additionner : Odoo 5 + tablettes 2 = 7 (comptés à deux endroits différents)",
            LignesOdoo.libelleAdditionner(ajoutee),
        )
        assertFalse(LignesOdoo.peutAdditionner(odoo(nature = LignesOdoo.NATURE_SUPPRIMEE, valeurOdoo = null, valeurTablettes = 2.0)))
    }

    @Test
    fun enDirect_sansLigneDansLeDocumentLu_valeZero() {
        val v = LignesOdoo.enDirect(saisie(2.0, lot = "L9"), null, documentLu = true, stockCatalogue = null)
        assertEquals("En stock 0 · Écart +2", LignesOdoo.texteEnDirect(v, avecLot = true))
    }

    @Test
    fun enDirect_avantLecture_catalogueSansLotSeulement() {
        assertEquals(
            "En stock 7 · Écart −6,5",
            LignesOdoo.texteEnDirect(LignesOdoo.enDirect(saisie(0.5), null, documentLu = false, stockCatalogue = 7.0)),
        )
        // Le stock du catalogue est par produit : rien n'est dit pour un lot.
        assertEquals(
            "Stock du lot inconnu",
            LignesOdoo.texteEnDirect(LignesOdoo.enDirect(saisie(1.0, lot = "L1"), null, false, 7.0), avecLot = true),
        )
        assertEquals("Stock inconnu", LignesOdoo.texteEnDirect(LignesOdoo.enDirect(saisie(1.0), null, false, null)))
    }

    @Test
    fun enDirect_sansDerive() {
        val v = LignesOdoo.enDirect(saisie(2.2), odoo(theorique = 0.1, tablettes = 1.1 + 2.2, part = 2.2), true, null)
        assertEquals(3.3, v.total, 0.0)
        assertEquals(3.2, v.ecart!!, 0.0)
    }

    @Test
    fun provenanceStock_documentCatalogueOuInconnu() {
        assertEquals("Stock Odoo lu le 01/12/2026 10:05", LignesOdoo.provenanceStock(true, "2026-12-01T10:05:00", true, "2026-11-30T12:50:00"))
        assertEquals("Stock du catalogue Odoo lu le 30/11/2026 12:50", LignesOdoo.provenanceStock(false, null, true, "2026-11-30T12:50:00"))
        assertTrue(LignesOdoo.provenanceStock(false, null, false, null).startsWith("Stock Odoo inconnu"))
    }

    @Test
    fun provenance_dateDeLecture() {
        assertNull(LignesOdoo.provenance(session()))
        assertEquals("Valeurs Odoo lues le 01/12/2026 10:05", LignesOdoo.provenance(session(luLe = "2026-12-01T10:05:00")))
    }
}
