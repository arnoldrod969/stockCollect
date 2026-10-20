package com.jdcosmetics.stockcollect.ui.accueil

import androidx.compose.runtime.Composable
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Fiche article consultée hors session : stock dans tous les dépôts. N'ajoute jamais rien à une session.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranArticle(
    codeBarre: String?,
    codeProduit: String?,
    onRetour: () -> Unit,
) {
    EcranProvisoire(
        titre = "Article",
        sousTitre = codeProduit ?: codeBarre,
        onRetour = onRetour,
    )
}
