package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.jdcosmetics.stockcollect.domain.scanner.ScannerMateriel
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import dagger.hilt.EntryPoint
import kotlinx.coroutines.launch
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * Point d'entrée Hilt pour lire le [ScannerMateriel] (singleton) depuis un composable, sans
 * ViewModel — même principe que `PointEntreeApparence` pour le thème.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PointEntreeScanner {
    fun scannerMateriel(): ScannerMateriel
}

/**
 * Le [ScannerMateriel] de l'app. `null` en aperçu Android Studio (pas de Hilt). Un ViewModel peut
 * aussi l'injecter directement (`@Inject constructor(…, scanner: ScannerMateriel)`).
 */
@Composable
fun rememberScannerMateriel(): ScannerMateriel? {
    if (LocalInspectionMode.current) return null
    val contexte = LocalContext.current.applicationContext
    return remember(contexte) {
        EntryPointAccessors.fromApplication(contexte, PointEntreeScanner::class.java).scannerMateriel()
    }
}

/**
 * Faux tant qu'un écran couvre la navigation (la porte de connexion Odoo, TASK-33.2) : les écrans
 * cachés dessous restent `RESUMED`, mais ne doivent pas recevoir de scans qu'on ne verrait pas.
 */
val LocalScansMaterielsActifs = staticCompositionLocalOf { true }

/**
 * Reçoit les codes des douchettes (scanners en mode clavier) **tant que ce composable est affiché
 * et que sa destination est au premier plan** (`RESUMED`) : dans un `NavHost`, l'écran recouvert
 * ou en cours de sortie n'en reçoit plus, ni l'écran couvert par la porte de connexion
 * ([LocalScansMaterielsActifs]). Un code lu quand aucun écran n'écoute est perdu, voulu
 * (pas de scan fantôme appliqué plus tard à la mauvaise session).
 *
 * Passer chaque code au même chemin que la caméra (`ApercuCamera(onCode = …)`). Quand un champ de
 * texte a le focus, la douchette tape dans le champ et rien n'arrive ici (`ScannerMateriel`).
 *
 * @param onIllisible appelé quand une rafale de douchette se termine sans code lisible (sa touche
 *   Entrée a été consommée) ; `null` pour l'ignorer.
 * @param onCode appelé sur le thread principal, une fois par scan.
 */
@Composable
fun CollecterScansMateriels(onIllisible: (() -> Unit)? = null, onCode: (String) -> Unit) {
    if (!LocalScansMaterielsActifs.current) return
    val scanner = rememberScannerMateriel() ?: return
    val onCodeCourant by rememberUpdatedState(onCode)
    val onIllisibleCourant by rememberUpdatedState(onIllisible)
    val cycleDeVie = LocalLifecycleOwner.current
    LaunchedEffect(scanner, cycleDeVie) {
        cycleDeVie.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            launch { scanner.illisibles.collect { onIllisibleCourant?.invoke() } }
            scanner.codes.collect { onCodeCourant(it) }
        }
    }
}

/**
 * Pastille d'état de la douchette, à côté de l'aperçu caméra : « Scanner prêt » (point vert)
 * quand l'écran écoute ([CollecterScansMateriels]), « Scanner en pause » (point creux) quand un
 * champ de texte a le focus et reçoit les frappes. Information, pas un bouton : pas de clic.
 */
@Composable
fun IndicateurScanner(modifier: Modifier = Modifier, pret: Boolean = true) {
    val vert = StockCollectTheme.couleursStatut.synchronisee.accent
    Surface(
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .heightIn(min = 32.dp)
                .padding(horizontal = 12.dp),
        ) {
            Box(
                Modifier
                    .size(8.dp)
                    .then(
                        if (pret) Modifier.background(vert, CircleShape)
                        else Modifier.background(MaterialTheme.colorScheme.outline, CircleShape)
                            .padding(1.5.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                    ),
            )
            Text(
                text = if (pret) "Scanner prêt" else "Scanner en pause",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@ApercusClairSombre
@Composable
private fun ApercuIndicateurScanner() {
    StockCollectTheme {
        Surface {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                IndicateurScanner()
                IndicateurScanner(pret = false)
            }
        }
    }
}
