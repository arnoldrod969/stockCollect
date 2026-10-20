package com.jdcosmetics.stockcollect.ui.session

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Nouvelle session : inventaire ou pré-commande (client), sur le dépôt réglé.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranNouvelleSession(
    onRetour: () -> Unit,
    onSessionCreee: (idSession: Long) -> Unit,
) {
    EcranProvisoire(
        titre = "Nouvelle session",
        onRetour = onRetour,
    ) {
        OutlinedButton(onClick = { onSessionCreee(0L) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Démarrer une session (provisoire)")
        }
    }
}
