package com.jdcosmetics.stockcollect.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Pastille de statut témoin, pour vérifier la palette d'un coup d'œil dans l'aperçu. */
@Composable
private fun PastilleApercu(libelle: String, couleur: CouleurStatut) {
    Text(
        text = libelle,
        color = couleur.surConteneur,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .background(couleur.conteneur, MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Preview(name = "Clair", widthDp = 420)
@Preview(name = "Sombre", widthDp = 420, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ApercuThemeStockCollect() {
    StockCollectTheme {
        Surface {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LogoApp()
                    Text("StockCollect", style = MaterialTheme.typography.headlineSmall)
                }
                Text("Inventaire du dépôt", style = MaterialTheme.typography.bodyLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val statut = StockCollectTheme.couleursStatut
                    PastilleApercu("Brouillon", statut.brouillon)
                    PastilleApercu("Clôturée", statut.cloturee)
                    PastilleApercu("Exportée", statut.exportee)
                    PastilleApercu("Abandonnée", statut.abandonnee)
                    PastilleApercu("Envoyée", statut.synchronisee)
                    PastilleApercu("Erreur", statut.erreur)
                }
                Button(onClick = {}) { Text("Scanner") }
            }
        }
    }
}
