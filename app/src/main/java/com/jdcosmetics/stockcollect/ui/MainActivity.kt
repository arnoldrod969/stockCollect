package com.jdcosmetics.stockcollect.ui

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jdcosmetics.stockcollect.domain.scanner.ScannerMateriel
import com.jdcosmetics.stockcollect.domain.scanner.saisieTexteActive
import com.jdcosmetics.stockcollect.ui.navigation.AppStockCollect
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Activité unique, entièrement en Compose (TASK-25). L'interface est [AppStockCollect] ; les
 * anciens fragments et `nav_graph.xml` compilent encore mais ne sont plus hébergés.
 *
 * Bord à bord : chaque écran pose ses propres marges de barres système (le bandeau d'en-tête
 * peint sous la barre d'état, la barre de navigation sous les boutons système).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var scannerMateriel: ScannerMateriel

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            StockCollectTheme {
                AppStockCollect()
            }
        }
    }

    /**
     * Scanners matériels en mode clavier : chaque frappe passe d'abord par [ScannerMateriel], qui
     * ne consomme que la touche de validation d'une rafale reconnue, et jamais quand un champ de
     * texte a le focus. Les écrans reçoivent les codes par `CollecterScansMateriels`.
     *
     * `RestrictedApi` : faux positif connu. `Activity.dispatchKeyEvent` est une API publique du
     * framework ; c'est la surcharge intermédiaire de `androidx.core.app.ComponentActivity` qui est
     * annotée `@RestrictTo`, et lint attribue la restriction à toute la chaîne.
     */
    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        scannerMateriel.intercepter(event, saisieTexteActive()) || super.dispatchKeyEvent(event)
}
