package com.jdcosmetics.stockcollect.ui.accueil

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Accueil (TASK-25), rendu sans ViewModel ni Hilt à partir d'un [EtatAccueil] : le chiffre clé
 * compte les sessions à envoyer, et « Tout envoyer » n'existe que si l'envoi est réglé.
 */
@RunWith(AndroidJUnit4::class)
class EcranAccueilTest {

    @get:Rule
    val regle = createComposeRule()

    private val deuxAEnvoyer = listOf(
        sessionApercu(1),
        sessionApercu(2, TypeOperation.COMMANDE, client = "Mme A. Diallo", numero = "CMD-D1-T1-20261020-0003"),
    )

    private fun afficher(etat: EtatAccueil, onToutEnvoyer: () -> Unit = {}, onReglerConnexion: () -> Unit = {}) {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                ContenuAccueil(
                    etat = etat, message = null, onMessageAffiche = {}, onToutEnvoyer = onToutEnvoyer,
                    onNouvelleSession = {}, onReprendreSession = {}, onConsulterArticle = {},
                    onImporter = {}, onReglerConnexion = onReglerConnexion,
                )
            }
        }
    }

    @Test
    fun non_configure_compte_les_sessions_et_cache_l_envoi() {
        var reglages = 0
        afficher(
            EtatAccueil(charge = true, envoiConfigure = false, aEnvoyer = deuxAEnvoyer, nbArticlesCatalogue = 10),
            onReglerConnexion = { reglages++ },
        )

        regle.onNodeWithTag(TagsAccueil.CHIFFRE_A_ENVOYER).assert(hasText("2")).assert(hasText("sessions à envoyer"))
        regle.onNodeWithTag(TagsAccueil.CARTE_A_ENVOYER).assertIsDisplayed()
        regle.onNodeWithText("Pré-commande · Mme A. Diallo").assertIsDisplayed()
        regle.onNodeWithTag(TagsAccueil.TOUT_ENVOYER).assertDoesNotExist()
        regle.onNodeWithText("Aucun dépôt réglé").assertIsDisplayed()

        regle.onNodeWithText("Régler la connexion").performClick()
        assertEquals(1, reglages)
    }

    @Test
    fun configure_propose_tout_envoyer() {
        var envois = 0
        afficher(
            EtatAccueil(
                charge = true, envoiConfigure = true, magasinLibelle = "DEPOT CENTRAL DEMO",
                aEnvoyer = deuxAEnvoyer, nbArticlesCatalogue = 10,
            ),
            onToutEnvoyer = { envois++ },
        )

        regle.onNodeWithTag(TagsAccueil.CHIFFRE_A_ENVOYER).assert(hasText("2"))
        regle.onNodeWithText("DEPOT CENTRAL DEMO").assertIsDisplayed()
        regle.onNodeWithTag(TagsAccueil.TOUT_ENVOYER).assertIsDisplayed().performClick()
        assertEquals(1, envois)
    }

    @Test
    fun rien_a_envoyer_cache_la_carte_et_montre_la_session_en_cours() {
        afficher(
            EtatAccueil(
                charge = true, envoiConfigure = true, nbArticlesCatalogue = 10,
                sessionEnCours = SessionEnCours(sessionApercu(5, statut = StatutSession.BROUILLON), 2, 7.0),
            ),
        )

        regle.onNodeWithTag(TagsAccueil.CHIFFRE_A_ENVOYER).assert(hasText("0"))
        regle.onNodeWithTag(TagsAccueil.CARTE_A_ENVOYER).assertDoesNotExist()
        regle.onNodeWithTag(TagsAccueil.SESSION_EN_COURS).assertIsDisplayed()
        regle.onNodeWithText("Reprendre le comptage").assertIsDisplayed()
    }

    @Test
    fun recettes_proposees_seulement_si_la_connexion_est_reglee() {
        afficher(EtatAccueil(charge = true, nbArticlesCatalogue = 10, consultationConfiguree = false))
        regle.onNodeWithTag(TagsAccueil.RECETTES).assertDoesNotExist()
    }

    @Test
    fun recettes_ouvertes_depuis_l_accueil() {
        var ouvertures = 0
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                ContenuAccueil(
                    etat = EtatAccueil(charge = true, nbArticlesCatalogue = 10, consultationConfiguree = true),
                    message = null, onMessageAffiche = {}, onToutEnvoyer = {},
                    onNouvelleSession = {}, onReprendreSession = {}, onConsulterArticle = {},
                    onImporter = {}, onReglerConnexion = {}, onRecettes = { ouvertures++ },
                )
            }
        }
        regle.onNodeWithText("Recettes des caisses").performScrollTo().performClick()
        assertEquals(1, ouvertures)
    }

    @Test
    fun catalogue_vide_invite_a_importer() {
        afficher(EtatAccueil(charge = true, nbArticlesCatalogue = 0))
        regle.onNodeWithText("Catalogue vide").assertIsDisplayed()
        regle.onNodeWithText("Importer le catalogue").assertIsDisplayed()
    }
}
