package com.jdcosmetics.stockcollect.ui.import_catalogue

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.domain.service.ImportResult
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Rapport d'import (TASK-21, TASK-25) : les codes-barres écartés sont **tous** listés, à part des
 * erreurs et avec le conseil, y compris quand l'import a échoué.
 */
@RunWith(AndroidJUnit4::class)
class RapportImportEcranTest {

    @get:Rule
    val regle = createComposeRule()

    private val ecartes = (1..60).map { ImportResult.libelleEcarte("6001234567${100 + it}", "10010100${100 + it}") }

    private fun afficher(codesBarres: ImportUiState) {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                ContenuImport(
                    nbArticles = 11042,
                    nbCodesBarres = 266,
                    dernierImport = null,
                    nirgescomConfigure = true,
                    catalogue = ImportUiState.Idle,
                    codesBarres = codesBarres,
                    hote = remember { SnackbarHostState() },
                    onRetour = {}, onConnexion = {},
                    onCatalogueFichier = {}, onCatalogueNirgescom = {},
                    onCodesBarresFichier = {}, onCodesBarresNirgescom = {},
                    onFermerRapport = {},
                )
            }
        }
    }

    private fun verifierTousLesEcartes() {
        val liste = regle.onNodeWithTag(TagsImport.LISTE)
        liste.performScrollToNode(hasTestTag(TagsImport.TITRE_ECARTES))
        regle.onNodeWithText("Codes-barres écartés (${ecartes.size})").assertIsDisplayed()
        regle.onNodeWithText(ImportResult.CONSEIL_ECARTES).assertIsDisplayed()
        ecartes.forEach { ecarte ->
            liste.performScrollToNode(hasText(ecarte))
            regle.onNodeWithText(ecarte).assertIsDisplayed()
        }
    }

    @Test
    fun import_reussi_liste_tous_les_ecartes() {
        afficher(
            ImportUiState.Success(
                ImportResult(success = true, nbImportes = 206, nbIgnores = ecartes.size, ecartes = ecartes),
                depuisNirgescom = true,
            ),
        )
        regle.onNodeWithText("Codes-barres mis à jour depuis Nirgescom").assertIsDisplayed()
        verifierTousLesEcartes()
    }

    @Test
    fun import_echoue_liste_aussi_tous_les_ecartes() {
        afficher(
            ImportUiState.Message(
                titre = "Codes-barres non mis à jour",
                message = "Trop de lignes refusées : rien n'a été modifié.",
                erreurs = listOf("Ligne 4 : code produit vide"),
                ecartes = ecartes,
                refus = true,
            ),
        )
        verifierTousLesEcartes()
        regle.onNodeWithTag(TagsImport.LISTE).performScrollToNode(hasText("Ligne 4 : code produit vide"))
    }
}
