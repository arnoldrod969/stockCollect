package com.jdcosmetics.stockcollect.ui.stock

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.db.entity.MagasinEntity
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.domain.service.ModeStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ResultatStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigne
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Écran Stock (TASK-25) : les onglets basculent, et une consultation en ligne sans stock
 * (`200` vide, SPEC §9) dit « aucun stock connu » au lieu d'une liste vide muette.
 * Sans ViewModel : l'ossature et les onglets sont des composables sans état.
 */
@RunWith(AndroidJUnit4::class)
class EcranStockTest {

    @get:Rule
    val regle = createComposeRule()

    private val depot = MagasinEntity("DEMO09", "DÉPÔT GARE DÉMO", "")

    @Test
    fun les_onglets_basculent_et_le_stock_vide_est_explique() {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                var onglet by rememberSaveable { mutableStateOf(OngletStock.MON_DEPOT) }
                MiseEnPageStock(onglet = onglet, onOnglet = { onglet = it }, sousTitre = "En ligne") { affiche ->
                    when (affiche) {
                        OngletStock.MON_DEPOT -> Text("Copie hors ligne")
                        OngletStock.AUTRE_DEPOT -> OngletAutreDepot(
                            configure = true,
                            magasins = listOf(depot),
                            magasinRegle = "DEMO01",
                            depotChoisi = depot,
                            consultation = ConsultationStock(
                                resultat = ResultatStockEnLigne.Vide(
                                    ModeStockEnLigne.DEPOT, "DEMO09", StockEnLigne.MESSAGE_VIDE_DEPOT, null,
                                ),
                            ),
                            afficherZeros = false, onAfficherZeros = {},
                            filtre = "", onFiltre = {},
                            onChoisirDepot = {}, onActualiser = {}, onConnexion = {},
                        )
                        OngletStock.UN_ARTICLE -> OngletUnArticle(
                            configure = true,
                            recherche = "", onRecherche = {},
                            resultatsRecherche = emptyList(),
                            articleChoisi = ArticleConsulte("1001010033", "SÉRUM ÉCLAT"),
                            consultation = ConsultationStock(
                                resultat = ResultatStockEnLigne.Vide(
                                    ModeStockEnLigne.ARTICLE, "1001010033", StockEnLigne.MESSAGE_VIDE_ARTICLE, null,
                                ),
                            ),
                            afficherZeros = false, onAfficherZeros = {},
                            onChoisirArticle = {}, onChoisirCode = {}, onOublier = {},
                            onActualiser = {}, onOuvrirFiche = {}, onConnexion = {},
                        )
                    }
                }
            }
        }

        regle.onNodeWithText("Copie hors ligne").assertIsDisplayed()

        regle.onNodeWithTag(TagsStock.ONGLET_PREFIXE + OngletStock.AUTRE_DEPOT.name).performClick()
        regle.onNodeWithTag(TagsStock.ONGLET_PREFIXE + OngletStock.AUTRE_DEPOT.name).assertIsSelected()
        regle.onNodeWithText(StockEnLigne.MESSAGE_VIDE_DEPOT, substring = true).assertIsDisplayed()
        regle.onNodeWithText("Copie hors ligne").assertDoesNotExist()

        regle.onNodeWithTag(TagsStock.ONGLET_PREFIXE + OngletStock.UN_ARTICLE.name).performClick()
        regle.onNodeWithText(StockEnLigne.MESSAGE_VIDE_ARTICLE, substring = true).assertIsDisplayed()
        regle.onNodeWithText("Fiche article").assertIsDisplayed()

        regle.onNodeWithTag(TagsStock.ONGLET_PREFIXE + OngletStock.MON_DEPOT.name).performClick()
        regle.onNodeWithText("Copie hors ligne").assertIsDisplayed()
    }
}
