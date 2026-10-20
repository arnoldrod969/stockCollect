package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Réglages : connexion à Nirgescom, dépôt, tablette, import du catalogue, apparence.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranReglages(
    onImport: () -> Unit,
    onConnexion: () -> Unit,
    onApparence: () -> Unit,
) {
    EcranProvisoire(
        titre = "Réglages",
    ) {
        OutlinedButton(onClick = onConnexion, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Connexion et dépôt")
        }
        OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Import du catalogue")
        }
        OutlinedButton(onClick = onApparence, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Apparence")
        }
    }
}
