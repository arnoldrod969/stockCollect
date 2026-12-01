package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.domain.service.DureeMaxRecettes
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Réglages › Recettes (TASK-28) : la ligne résume la durée maximale, un toucher ouvre un dialogue
 * à choix unique, un choix l'applique et ferme le dialogue, « Annuler » ne change rien.
 */
@RunWith(AndroidJUnit4::class)
class EcranReglagesTest {

    @get:Rule
    val regle = createComposeRule()

    private fun afficher(depart: DureeMaxRecettes, choix: MutableList<DureeMaxRecettes>) {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                var resume by remember { mutableStateOf(ResumeReglages(dureeMaxRecettes = depart)) }
                ContenuReglages(
                    resume = resume,
                    apparence = Apparence.PAR_DEFAUT,
                    onImport = {}, onConnexion = {}, onApparence = {},
                    onDureeMaxRecettes = { duree ->
                        choix += duree
                        resume = resume.copy(dureeMaxRecettes = duree)
                    },
                )
            }
        }
    }

    @Test
    fun sans_limite_par_defaut_puis_trois_mois() {
        val choix = mutableListOf<DureeMaxRecettes>()
        afficher(ResumeReglages().dureeMaxRecettes, choix)
        regle.onNodeWithTag(TagsReglages.SECTION_RECETTES).performScrollTo()
            .assert(hasText("Durée maximale d'une consultation : sans limite", substring = true))
            .performClick()

        regle.onNodeWithTag(TagsReglages.DIALOGUE_DUREE).assertIsDisplayed()
        regle.onNodeWithText("Durée maximale des recettes").assertIsDisplayed()
        regle.onNodeWithTag(TagsReglages.duree(DureeMaxRecettes.SANS_LIMITE)).assertIsSelected()
        regle.onNodeWithTag(TagsReglages.duree(DureeMaxRecettes.TROIS_MOIS)).assertIsNotSelected().performClick()

        regle.onNodeWithTag(TagsReglages.DIALOGUE_DUREE).assertDoesNotExist()
        assertEquals(listOf(DureeMaxRecettes.TROIS_MOIS), choix)
        regle.onNodeWithTag(TagsReglages.SECTION_RECETTES)
            .assert(hasText("Durée maximale d'une consultation : 3 mois", substring = true))
    }

    @Test
    fun annuler_ne_change_rien() {
        val choix = mutableListOf<DureeMaxRecettes>()
        afficher(DureeMaxRecettes.UN_AN, choix)
        regle.onNodeWithTag(TagsReglages.SECTION_RECETTES).performScrollTo().performClick()
        regle.onNodeWithTag(TagsReglages.duree(DureeMaxRecettes.UN_AN)).assertIsSelected()
        regle.onNodeWithText("Annuler").performClick()
        regle.onNodeWithTag(TagsReglages.DIALOGUE_DUREE).assertDoesNotExist()
        assertEquals(emptyList<DureeMaxRecettes>(), choix)
    }
}
