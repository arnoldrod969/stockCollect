package com.jdcosmetics.stockcollect.ui.accueil

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.ui.composants.EcranProvisoire

/**
 * Accueil : ce qui attend une action (session en cours, sessions à envoyer), puis Nouvelle session et Consulter un article.
 *
 * **Bouchon** (TASK-25) : rend un écran provisoire pour que la navigation fonctionne de bout en
 * bout. Corps et signature à remplacer par l'écran réel ; ce fichier et le graphe qui l'appelle
 * appartiennent au même lot.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun EcranAccueil(
    onNouvelleSession: () -> Unit,
    onReprendreSession: (idSession: Long) -> Unit,
    onConsulterArticle: () -> Unit,
) {
    EcranProvisoire(
        titre = "StockCollect",
        sousTitre = "Accueil",
        logo = true,
    ) {
        OutlinedButton(onClick = onNouvelleSession, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Nouvelle session")
        }
        OutlinedButton(onClick = onConsulterArticle, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text("Consulter un article")
        }
    }
}
