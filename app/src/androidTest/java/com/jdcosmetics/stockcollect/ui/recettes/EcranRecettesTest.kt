package com.jdcosmetics.stockcollect.ui.recettes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.PeriodeRapide
import com.jdcosmetics.stockcollect.domain.service.RecettesConsultees
import com.jdcosmetics.stockcollect.domain.service.RecettesEnLigne
import com.jdcosmetics.stockcollect.domain.service.ResultatRecettes
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Écran Recettes (TASK-26), rendu sans ViewModel ni réseau à partir d'un [EtatRecettes] : les
 * états (chargement, vide, erreur, non configuré), les totaux et le filtre par caisse, et le
 * changement de période qui relance une consultation.
 */
@RunWith(AndroidJUnit4::class)
class EcranRecettesTest {

    @get:Rule
    val regle = createComposeRule()

    private val aujourdhui = LocalDate.of(2026, 10, 21)
    private val initial = EtatRecettes.initial(configure = true, aujourdhui = aujourdhui)
    private val demo = ResultatRecettes.Succes(recettesDemo(aujourdhui))

    private companion object {
        const val AUJOURDHUI = "Aujourd'hui · mercredi 21 octobre"
        const val HIER = "Hier · mardi 20 octobre"
    }

    private fun afficher(
        etat: EtatRecettes,
        onConnexion: () -> Unit = {},
        onActualiser: () -> Unit = {},
    ) {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                ContenuRecettes(
                    etat = etat,
                    onRetour = {}, onConnexion = onConnexion,
                    onPeriodeRapide = {}, onPeriode = { _, _ -> }, onCaisse = {},
                    onActualiser = onActualiser,
                    windowInsetsBandeau = WindowInsets(0),
                )
            }
        }
    }

    @Test
    fun chargement_sans_resultat() {
        afficher(initial.copy(enCours = true))
        regle.onNodeWithTag(TagsRecettes.CHARGEMENT).assertIsDisplayed()
        regle.onNodeWithText("du 15/10 au 21/10 · toutes les caisses").assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.CHIFFRE_TOTAL).assertDoesNotExist()
    }

    @Test
    fun non_configure_mene_a_la_connexion() {
        var connexions = 0
        afficher(initial.copy(configure = false), onConnexion = { connexions++ })
        regle.onNodeWithTag(TagsRecettes.NON_CONFIGURE).assertIsDisplayed()
        regle.onNodeWithText("Régler la connexion").performClick()
        assertEquals(1, connexions)
        regle.onNodeWithTag(TagsRecettes.pucePeriode(PeriodeRapide.SEPT_JOURS)).assertDoesNotExist()
    }

    @Test
    fun periode_vide_le_dit() {
        afficher(initial.copy(resultat = ResultatRecettes.Succes(RecettesConsultees(initial.periode, emptyList()))))
        regle.onNodeWithTag(TagsRecettes.VIDE).assertIsDisplayed()
        regle.onNodeWithText(RecettesEnLigne.MESSAGE_VIDE).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.TOTAUX).assertDoesNotExist()
    }

    @Test
    fun erreur_reessayable_propose_reessayer() {
        var essais = 0
        afficher(
            initial.copy(resultat = ResultatRecettes.Echec("Serveur injoignable", "Vérifiez le WiFi.", reessayable = true)),
            onActualiser = { essais++ },
        )
        regle.onNodeWithText("Serveur injoignable").assertIsDisplayed()
        regle.onNodeWithText("Réessayer").performClick()
        assertEquals(1, essais)
    }

    @Test
    fun erreur_serveur_ne_propose_pas_de_reessayer() {
        afficher(
            initial.copy(
                resultat = ResultatRecettes.Echec("Serveur mal configuré", "Prévenez le service informatique.", reessayable = false),
            ),
        )
        regle.onNodeWithText("Serveur mal configuré").assertIsDisplayed()
        regle.onNodeWithText("Réessayer").assertDoesNotExist()
    }

    @Test
    fun totaux_journees_et_filtre_par_caisse() {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                var caisse by remember { mutableStateOf<CaisseRecettes?>(null) }
                // Largeur de téléphone : filtres, totaux et journées dans la même liste.
                Box(Modifier.width(400.dp)) {
                    ContenuRecettes(
                        etat = initial.copy(resultat = demo, caisse = caisse),
                        onRetour = {}, onConnexion = {}, onPeriodeRapide = {}, onPeriode = { _, _ -> },
                        onCaisse = { caisse = it }, onActualiser = {},
                        windowInsetsBandeau = WindowInsets(0),
                    )
                }
            }
        }
        val toutes = demo.recettes.selection(null).totaux.total
        regle.onNodeWithTag(TagsRecettes.CHIFFRE_TOTAL).assert(hasText(FormatUtils.formatMontant(toutes)))
        regle.onNodeWithTag(TagsRecettes.TOTAUX).assertIsDisplayed()
        // La liste est paresseuse : on y fait défiler jusqu'à la journée cherchée.
        regle.onNodeWithTag(TagsRecettes.LISTE).performScrollToNode(hasText(AUJOURDHUI, substring = true))
        regle.onNodeWithText(AUJOURDHUI, substring = true).assertExists()

        // Retour en haut de liste (téléphone : les puces sont dans la liste).
        regle.onNodeWithTag(TagsRecettes.LISTE).performScrollToNode(hasTestTag(TagsRecettes.puceCaisse("DEMOC2")))
        regle.onNodeWithTag(TagsRecettes.puceCaisse("DEMOC2")).performClick()
        regle.onNodeWithTag(TagsRecettes.puceCaisse("DEMOC2")).assertIsSelected()
        regle.onNodeWithText("du 15/10 au 21/10 · CAISSE DEMO GARE").assertIsDisplayed()
        val gare = demo.recettes.selection("DEMOC2").totaux.total
        regle.onNodeWithTag(TagsRecettes.CHIFFRE_TOTAL).assert(hasText(FormatUtils.formatMontant(gare)))
        // La caisse de la gare n'a encaissé qu'hier.
        regle.onNodeWithTag(TagsRecettes.LISTE).performScrollToNode(hasText(HIER, substring = true))
        regle.onNodeWithText(AUJOURDHUI, substring = true).assertDoesNotExist()

        regle.onNodeWithTag(TagsRecettes.LISTE).performScrollToNode(hasTestTag(TagsRecettes.PUCE_TOUTES_CAISSES))
        regle.onNodeWithTag(TagsRecettes.PUCE_TOUTES_CAISSES).performClick()
        regle.onNodeWithText("du 15/10 au 21/10 · toutes les caisses").assertIsDisplayed()
    }

    @Test
    fun changer_de_periode_relance_la_consultation() {
        val demandes = mutableListOf<PeriodeRapide>()
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                var etat by remember { mutableStateOf(initial.copy(resultat = demo)) }
                ContenuRecettes(
                    etat = etat,
                    onRetour = {}, onConnexion = {},
                    onPeriodeRapide = { rapide ->
                        demandes += rapide
                        // Ce que fait le ViewModel : nouvelle période, résultat gardé, lecture en cours.
                        etat = etat.copy(periode = rapide.periode(aujourdhui), rapide = rapide, enCours = true)
                    },
                    onPeriode = { _, _ -> }, onCaisse = {}, onActualiser = {},
                    windowInsetsBandeau = WindowInsets(0),
                )
            }
        }
        regle.onNodeWithTag(TagsRecettes.pucePeriode(PeriodeRapide.SEPT_JOURS)).assertIsSelected()

        regle.onNodeWithTag(TagsRecettes.pucePeriode(PeriodeRapide.AUJOURDHUI)).performClick()
        assertEquals(listOf(PeriodeRapide.AUJOURDHUI), demandes)
        regle.onNodeWithTag(TagsRecettes.pucePeriode(PeriodeRapide.AUJOURDHUI)).assertIsSelected()
        regle.onNodeWithText("le 21/10 · toutes les caisses").assertIsDisplayed()

        regle.onNodeWithTag(TagsRecettes.pucePeriode(PeriodeRapide.CE_MOIS)).performClick()
        regle.onNodeWithText("du 01/10 au 21/10 · toutes les caisses").assertIsDisplayed()
        assertEquals(listOf(PeriodeRapide.AUJOURDHUI, PeriodeRapide.CE_MOIS), demandes)
    }

    @Test
    fun periode_refusee_est_expliquee() {
        afficher(initial.copy(resultat = demo, refusPeriode = "Période trop longue : 92 jours au plus."))
        regle.onNodeWithText("Période refusée").assertIsDisplayed()
        regle.onNodeWithText("Période trop longue : 92 jours au plus.").assertIsDisplayed()
    }
}
