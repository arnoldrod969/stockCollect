package com.jdcosmetics.stockcollect.ui.navigation

import androidx.compose.ui.test.assertAny
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.ui.MainActivity
import com.jdcosmetics.stockcollect.ui.composants.BandeauDefaults
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Coquille Compose (TASK-25) : la barre de navigation change de destination, ne s'affiche que sur
 * les quatre destinations principales, et le retour du bandeau ramène à l'onglet.
 *
 * Lance la vraie [MainActivity] : les écrans ont désormais des ViewModels Hilt et lisent
 * l'apparence par un point d'entrée, ce qu'un `createComposeRule()` nu ne fournit pas.
 */
@RunWith(AndroidJUnit4::class)
class NavigationPrincipaleTest {

    @get:Rule
    val regle = createAndroidComposeRule<MainActivity>()

    private fun titre() = regle.onNodeWithTag(BandeauDefaults.TAG_TITRE, useUnmergedTree = true)

    private fun onglet(route: String) = regle.onNodeWithTag(tagOngletNavigation(route))

    @Test
    fun la_barre_change_de_destination() {
        titre().assertTextEquals("StockCollect")
        onglet(Routes.ACCUEIL).assertIsSelected()

        onglet(Routes.SESSIONS).performClick()
        regle.waitForIdle()
        titre().assertTextEquals("Sessions")
        onglet(Routes.SESSIONS).assertIsSelected()

        onglet(Routes.STOCK).performClick()
        regle.waitForIdle()
        titre().assertTextEquals("Stock")

        onglet(Routes.REGLAGES).performClick()
        regle.waitForIdle()
        titre().assertTextEquals("Réglages")

        onglet(Routes.ACCUEIL).performClick()
        regle.waitForIdle()
        titre().assertTextEquals("StockCollect")
    }

    @Test
    fun la_barre_disparait_en_profondeur_et_revient_au_retour() {
        onglet(Routes.REGLAGES).performClick()
        regle.waitForIdle()
        regle.onNodeWithText("Apparence").performClick()
        regle.waitForIdle()

        // L'aperçu du thème dessine son propre bandeau (« StockCollect ») : deux titres coexistent.
        regle.onAllNodesWithTag(BandeauDefaults.TAG_TITRE, useUnmergedTree = true).assertAny(hasText("Apparence"))
        onglet(Routes.REGLAGES).assertDoesNotExist()

        regle.onNodeWithContentDescription("Retour").performClick()
        regle.waitForIdle()
        titre().assertTextEquals("Réglages")
        onglet(Routes.REGLAGES).assertIsSelected()
    }
}
