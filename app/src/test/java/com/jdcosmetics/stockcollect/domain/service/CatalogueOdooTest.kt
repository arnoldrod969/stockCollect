package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.remote.ArticleOdooDistant
import com.jdcosmetics.stockcollect.data.remote.ReponsesNirgescom
import com.jdcosmetics.stockcollect.domain.ArticleSaisie
import org.junit.Assert.*
import org.junit.Test

/**
 * Catalogue Odoo (TASK-32) : import, détection du serveur, identité des lignes, corps d'envoi.
 * Le corps d'une ligne Nirgescom ne doit pas bouger d'un octet.
 */
class CatalogueOdooTest {

    private fun distant(id: Long?, code: String? = "00005", nom: String? = "CREME", lots: List<String> = emptyList()) =
        ArticleOdooDistant(id, code, null, nom, "Pièce(s)", lots.isNotEmpty(), lots, 1500.0)

    @Test
    fun `preparer - le stock de l'emplacement est garde tel quel, inconnu reste inconnu`() {
        // TASK-33.4 : null (catalogue sans emplacement) ne devient jamais 0.
        val prepare = ImportOdoo.preparer(
            listOf(distant(1).copy(stock = 12.0), distant(2).copy(stock = 0.0), distant(3)),
            "2026-11-30T10:00:00"
        )
        assertEquals(listOf(12.0, 0.0, null), prepare.articles.map { it.stock })
    }

    @Test
    fun `preparer - deux articles de meme code coexistent, identifies par leur id`() {
        val prepare = ImportOdoo.preparer(listOf(distant(1, nom = "CREME A"), distant(2, nom = "CREME B")), "2026-11-16T10:00:00")
        assertEquals(listOf(1L, 2L), prepare.articles.map { it.idProduitOdoo })
        assertEquals(listOf("00005", "00005"), prepare.articles.map { it.codeProduit })
        assertEquals(0, prepare.ecartes)
    }

    @Test
    fun `preparer - sans id, sans nom ou id en double ecartes et comptes`() {
        val prepare = ImportOdoo.preparer(
            listOf(distant(null), distant(3, nom = "  "), distant(4), distant(4, nom = "DOUBLON")),
            "2026-11-16T10:00:00"
        )
        assertEquals(listOf(4L), prepare.articles.map { it.idProduitOdoo })
        assertEquals("CREME", prepare.articles.single().nomProduit)
        assertEquals(3, prepare.ecartes)
    }

    @Test
    fun `preparer - lots nettoyes et dedoublonnes, code absent devient vide`() {
        val prepare = ImportOdoo.preparer(listOf(distant(7, code = null, lots = listOf(" L1 ", "L1", "", "L2"))), "x")
        assertEquals("", prepare.articles.single().codeProduit)
        assertTrue(prepare.articles.single().suiviLot)
        assertEquals(listOf("L1", "L2"), prepare.lots.map { it.nomLot })
    }

    @Test
    fun `sante - la cle odoo designe odoo-api, sinon Nirgescom`() {
        assertEquals(Catalogue.ODOO, ReponsesNirgescom.systemeDepuisSante(setOf("status", "odoo", "version_odoo")))
        assertEquals(Catalogue.NIRGESCOM, ReponsesNirgescom.systemeDepuisSante(setOf("status", "db", "version")))
    }

    @Test
    fun `cle - code pour Nirgescom, id et lot pour Odoo`() {
        assertEquals("P1", ligne(null, null).cle)
        assertEquals("odoo:12", ligne(12, null).cle)
        assertEquals("odoo:12|L1", ligne(12, "L1").cle)
        assertEquals("odoo:12", ArticleSaisie("00005", "CREME", idProduitOdoo = 12).cle)
        assertEquals("P1", ArticleSaisie("P1", "CREME").cle)
    }

    @Test
    fun `libelle - code entre crochets pour Odoo, comme Odoo l'affiche`() {
        assertEquals("[00005] CREME", ArticleSaisie("00005", "CREME", idProduitOdoo = 12).libelle)
        assertEquals("CREME", ArticleSaisie("", "CREME", idProduitOdoo = 12).libelle)
        assertEquals("CREME", ArticleSaisie("P1", "CREME").libelle)
    }

    @Test
    fun `corps - une ligne Odoo porte id et lot, une ligne Nirgescom aucune cle de plus`() {
        val corps = CorpsEnvoi.construire(
            session(), "u", "jdo", listOf(ligne(null, null), ligne(12, "L1"), ligne(13, null)), "2026-11-16T12:00:00"
        )
        @Suppress("UNCHECKED_CAST")
        val lignes = corps["lignes"] as List<Map<String, Any?>>
        assertEquals(listOf("code_barre", "code_produit", "nom_produit", "quantite", "prix_vente"), lignes[0].keys.toList())
        assertEquals(12L, lignes[1]["id_produit_odoo"])
        assertEquals("L1", lignes[1]["lot"])
        assertEquals(13L, lignes[2]["id_produit_odoo"])
        assertFalse(lignes[2].containsKey("lot"))
    }

    @Test
    fun `validation - un article Odoo sans code passe, un article Nirgescom sans code non`() {
        val sansCodeOdoo = ligne(12, null).copy(codeProduit = "")
        assertEquals(emptyList<String>(), ValidationEnvoi.verifier("BB SARL", "jdo", listOf(sansCodeOdoo)))
        val sansCode = ligne(null, null).copy(codeProduit = "")
        assertEquals(1, ValidationEnvoi.verifier("BB SARL", "jdo", listOf(sansCode)).size)
    }

    private fun session() = SessionEntity(
        idSession = 1, typeOperation = TypeOperation.INVENTAIRE, dateHeureDebut = "2026-11-16T10:00:00",
        dateHeureCloture = "2026-11-16T11:00:00", statut = StatutSession.CLOTUREE, lieu = "BB SARL",
        uuidSession = "u", catalogue = Catalogue.ODOO
    )

    private fun ligne(idOdoo: Long?, lot: String?) = LigneCollecteEntity(
        idSession = 1, codeProduit = "P1", codeBarreScanne = null, nomProduitSnap = "CREME",
        quantite = 2.0, dateSaisie = "2026-11-16T10:30:00", idProduitOdoo = idOdoo, lot = lot
    )
}
