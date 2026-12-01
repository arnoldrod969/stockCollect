package com.jdcosmetics.stockcollect.ui.import_catalogue

import com.jdcosmetics.stockcollect.domain.service.ImportResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RapportImportTest {

    private val ecartes = (1..40).map { ImportResult.libelleEcarte("60000000000$it", "10010100$it") }

    @Test
    fun `repos et chargement - pas de rapport`() {
        assertNull(RapportImport.depuis(ImportUiState.Idle, EtapeImport.CATALOGUE))
        assertNull(RapportImport.depuis(ImportUiState.Loading, EtapeImport.CODES_BARRES))
    }

    @Test
    fun `succes avec ecartes - tous listes, conseil a part et pas repete dans le resume`() {
        val resultat = ImportResult(success = true, nbImportes = 200, nbIgnores = ecartes.size, ecartes = ecartes)
        val rapport = RapportImport.depuis(ImportUiState.Success(resultat, depuisNirgescom = true), EtapeImport.CODES_BARRES)!!

        assertTrue(rapport.reussi)
        assertEquals("Codes-barres mis à jour depuis Nirgescom", rapport.titre)
        assertEquals(ecartes, rapport.ecartes)
        assertFalse(rapport.resume.contains(ImportResult.CONSEIL_ECARTES))
        assertTrue(rapport.resume.contains("40 codes-barres écartés"))
        assertEquals(ImportResult.CONSEIL_ECARTES, rapport.conseilEcartes)
    }

    @Test
    fun `echec qui porte des ecartes - affiche en erreur, ecartes tous gardes`() {
        val etat = ImportUiState.Message(
            titre = "Codes-barres non mis à jour",
            message = "Trop de lignes refusées.",
            erreurs = listOf("Ligne 3 : code produit vide"),
            ecartes = ecartes,
            refus = true,
        )
        val rapport = RapportImport.depuis(etat, EtapeImport.CODES_BARRES)!!

        assertFalse(rapport.reussi)
        assertEquals(ecartes, rapport.ecartes)
        val lignesEcartees = rapport.elements()
            .filterIsInstance<ElementRapport.Ligne>()
            .filter { it.famille == "ecarte" }
            .map { it.texte }
        assertEquals(ecartes, lignesEcartees)
    }

    @Test
    fun `deja a jour n'est pas une erreur`() {
        val rapport = RapportImport.depuis(ImportUiState.Message("Catalogue à jour", "Rien n'a changé."), EtapeImport.CATALOGUE)!!
        assertTrue(rapport.reussi)
        assertNull(rapport.conseilEcartes)
        assertEquals(1, rapport.elements().size)
    }

    @Test
    fun `erreur d'import du catalogue - titre et lignes`() {
        val rapport = RapportImport.depuis(
            ImportUiState.Error("Import refusé : 15 % de lignes en erreur.", listOf("Ligne 2", "Ligne 9")),
            EtapeImport.CATALOGUE,
        )!!
        assertFalse(rapport.reussi)
        assertEquals("Catalogue non importé", rapport.titre)
        val elements = rapport.elements()
        assertTrue(elements[1] is ElementRapport.TitreErreurs)
        assertEquals(4, elements.size)
    }

    @Test
    fun `erreur d'import des codes-barres qui porte des ecartes - tous listes avec le conseil`() {
        val ecartes = (1..25).map { ImportResult.libelleEcarte("600$it", "100$it") }
        val rapport = RapportImport.depuis(
            ImportUiState.Error("Trop de lignes refusées.", listOf("Ligne 3"), ecartes),
            EtapeImport.CODES_BARRES,
        )!!
        assertFalse(rapport.reussi)
        assertEquals("Codes-barres non importés", rapport.titre)
        assertEquals(ImportResult.CONSEIL_ECARTES, rapport.conseilEcartes)
        val lignesEcartees = rapport.elements()
            .filterIsInstance<ElementRapport.Ligne>()
            .filter { it.famille == "ecarte" }
            .map { it.texte }
        assertEquals(ecartes, lignesEcartees)
    }

    @Test
    fun `cles uniques sur l'ecran meme avec deux rapports de meme taille`() {
        val etat = ImportUiState.Message("x", "y", erreurs = listOf("a", "b"), ecartes = listOf("c"), refus = true)
        val cles = (RapportImport.depuis(etat, EtapeImport.CATALOGUE)!!.elements() +
            RapportImport.depuis(etat, EtapeImport.CODES_BARRES)!!.elements()).map { it.cle }
        assertEquals(cles.size, cles.toSet().size)
    }
}
