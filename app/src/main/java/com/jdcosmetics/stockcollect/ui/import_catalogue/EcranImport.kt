package com.jdcosmetics.stockcollect.ui.import_catalogue

import androidx.compose.runtime.Composable
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Import : catalogue et codes-barres, par fichier CSV ou depuis Nirgescom.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranImport(
    onRetour: () -> Unit,
) {
    EcranProvisoire(
        titre = "Import du catalogue",
        sousTitre = "Réglages",
        onRetour = onRetour,
    )
}
