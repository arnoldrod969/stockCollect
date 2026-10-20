package com.jdcosmetics.stockcollect.ui.navigation

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.ui.composants.BandeauDefaults
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Coquille Compose (TASK-25) : la barre de navigation change de destination, ne s'affiche que sur
 * les quatre destinations principales, et le retour du bandeau ramène à l'onglet.
 *
 * Tourne sur les écrans bouchons (aucun ViewModel, pas de Hilt) : le thème reçoit une apparence
 * explicite au lieu de la lire dans les préférences.
 */
@RunWith(AndroidJUnit4::class)
class NavigationPrincipaleTest {

    @get:Rule
    val regle = createComposeRule()

    @Before
    fun lancer() {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                AppStockCollect()
            }
        }
    }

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

        titre().assertTextEquals("Apparence")
        onglet(Routes.REGLAGES).assertDoesNotExist()

        regle.onNodeWithContentDescription("Retour").performClick()
        regle.waitForIdle()
        titre().assertTextEquals("Réglages")
        onglet(Routes.REGLAGES).assertIsSelected()
    }
}
