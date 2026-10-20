package com.jdcosmetics.stockcollect.ui.detail

import androidx.compose.runtime.Composable
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Détail d'une session : lignes, statut, envoi, export.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranDetail(
    idSession: Long,
    onRetour: () -> Unit,
) {
    EcranProvisoire(
        titre = "Détail de la session",
        sousTitre = "Session $idSession",
        onRetour = onRetour,
    )
}
