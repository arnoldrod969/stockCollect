package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.prefs.ModeTheme
import com.jdcosmetics.stockcollect.data.prefs.PreferencesApparence
import com.jdcosmetics.stockcollect.ui.theme.OutilsCouleur
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Écran Apparence (TASK-25) branché sur de vraies [PreferencesApparence] : un toucher écrit le
 * réglage, le thème le relit, une saisie hexadécimale invalide est dite au champ sans rien changer.
 */
@RunWith(AndroidJUnit4::class)
class EcranApparenceTest {

    @get:Rule
    val regle = createComposeRule()

    private lateinit var preferences: PreferencesApparence

    @Before
    fun preparer() {
        preferences = PreferencesApparence(InstrumentationRegistry.getInstrumentation().targetContext)
        runBlocking { preferences.reinitialiser() }
        regle.setContent {
            val apparence by preferences.etat.collectAsState()
            StockCollectTheme(apparence = apparence) {
                ContenuApparence(
                    apparence = apparence,
                    logo = LogoUiState.Idle,
                    onRetour = {},
                    onMode = preferences::definirMode,
                    onCouleur = preferences::definirCouleurSource,
                    onCouleurHex = preferences::definirCouleurDepuisHex,
                    onChoisirLogo = {},
                    onLogoParDefaut = {},
                    onToutReinitialiser = {},
                )
            }
        }
    }

    @After
    fun nettoyer() {
        runBlocking { preferences.reinitialiser() }
    }

    @Test
    fun le_mode_choisi_est_enregistre() {
        regle.onNodeWithTag(TagsApparence.mode(ModeTheme.SOMBRE)).performClick()
        regle.waitForIdle()
        assertEquals(ModeTheme.SOMBRE, preferences.apparence.mode)

        regle.onNodeWithTag(TagsApparence.mode(ModeTheme.CLAIR)).performClick()
        regle.waitForIdle()
        assertEquals(ModeTheme.CLAIR, preferences.apparence.mode)
    }

    @Test
    fun la_couleur_predefinie_et_la_saisie_hexadecimale_sont_enregistrees() {
        val emeraude = OutilsCouleur.PALETTE_PREDEFINIE.first { it.nom == "Émeraude" }.argb
        regle.onNodeWithTag(TagsApparence.couleur(emeraude)).performScrollTo().performClick()
        regle.waitForIdle()
        assertEquals(emeraude, preferences.apparence.couleurSource)

        // Saisie invalide : erreur au champ, couleur inchangée.
        regle.onNodeWithTag(TagsApparence.CHAMP_HEX).performScrollTo().performTextReplacement("#12345G")
        regle.onNodeWithTag(TagsApparence.APPLIQUER_HEX).performClick()
        regle.onNodeWithText("Code invalide", substring = true).assertIsDisplayed()
        assertEquals(emeraude, preferences.apparence.couleurSource)

        regle.onNodeWithTag(TagsApparence.CHAMP_HEX).performTextReplacement("#8E2443")
        regle.onNodeWithTag(TagsApparence.APPLIQUER_HEX).performClick()
        regle.waitForIdle()
        assertEquals(0xFF8E2443.toInt(), preferences.apparence.couleurSource)
    }
}
