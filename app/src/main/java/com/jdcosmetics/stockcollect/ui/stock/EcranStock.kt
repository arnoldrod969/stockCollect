package com.jdcosmetics.stockcollect.ui.stock

import androidx.compose.runtime.Composable
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Stock : mon dépôt (copie hors ligne), un autre dépôt, un article partout (en ligne).
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EcranStock(
    onOuvrirArticle: (codeProduit: String) -> Unit,
) {
    EcranProvisoire(
        titre = "Stock",
    )
}
