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
 * Saisie : scan (caméra ou douchette) = +1, quantité corrigeable sur la ligne, Clôturer.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Composable
fun EcranSaisie(
    idSession: Long,
    onRetour: () -> Unit,
    onCloturee: (idSession: Long) -> Unit,
) {
    EcranProvisoire(
        titre = "Saisie",
        sousTitre = "Session $idSession",
        onRetour = onRetour,
    ) {
        OutlinedButton(onClick = { onCloturee(idSession) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Clôturer (provisoire)")
        }
    }
}
