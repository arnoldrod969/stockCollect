package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.runtime.Composable
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Apparence : thème, couleur, logo, avec aperçu immédiat.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranApparence(
    onRetour: () -> Unit,
) {
    EcranProvisoire(
        titre = "Apparence",
        sousTitre = "Réglages",
        onRetour = onRetour,
    )
}
