package com.jdcosmetics.stockcollect.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Socle Compose (TASK-24) : le thème s'applique bien à partir d'une apparence donnée, en clair et
 * en sombre. Les calculs de couleur eux-mêmes sont testés en JVM (`SchemaCouleursTest`).
 */
@RunWith(AndroidJUnit4::class)
class StockCollectThemeTest {

    @get:Rule
    val regle = createComposeRule()

    @Test
    fun theme_applique_le_schema_genere_depuis_la_couleur_source() {
        val bordeaux = 0xFF8E2443.toInt()
        var primaire = 0
        var brouillon = 0
        regle.setContent {
            StockCollectTheme(apparence = Apparence(couleurSource = bordeaux), sombre = true) {
                primaire = MaterialTheme.colorScheme.primary.toArgb()
                brouillon = StockCollectTheme.couleursStatut.brouillon.conteneur.toArgb()
                Text("Inventaire")
            }
        }
        regle.onNodeWithText("Inventaire").assertExists()
        assertEquals(SchemaCouleurs.roles(bordeaux, sombre = true).primary, primaire)
        assertEquals(SchemaCouleurs.paletteStatut(sombre = true).brouillon.conteneur, brouillon)
    }
}
