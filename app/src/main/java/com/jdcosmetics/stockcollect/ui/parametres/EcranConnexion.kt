package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.runtime.Composable
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Connexion : adresse et clé de l'API, dépôt, identifiant de tablette.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranConnexion(
    onRetour: () -> Unit,
) {
    EcranProvisoire(
        titre = "Connexion et dépôt",
        sousTitre = "Réglages",
        onRetour = onRetour,
    )
}
