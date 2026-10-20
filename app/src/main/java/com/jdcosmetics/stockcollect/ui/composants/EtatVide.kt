package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/**
 * État vide d'une liste ou d'un écran : dit **pourquoi** c'est vide et, si possible, quoi faire
 * (action pleine, la seule de l'écran à ce moment-là). Centré, largeur de lecture bornée.
 *
 * ```
 * EtatVide(
 *     icone = Icons.AutoMirrored.Filled.List,
 *     titre = "Aucune session",
 *     message = "Les sessions clôturées apparaîtront ici.",
 *     action = { Button(onClick = onNouvelle) { Text("Nouvelle session") } },
 * )
 * ```
 */
@Composable
fun EtatVide(
    icone: ImageVector,
    titre: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Icon(
            imageVector = icone,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = titre,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 480.dp),
        )
        if (action != null) {
            Spacer(Modifier.height(24.dp))
            action()
        }
    }
}

/**
 * Erreur affichée **dans** l'écran, à l'endroit concerné (pas un dialogue) : conteneur d'erreur,
 * icône, ce qui ne va pas et comment s'en sortir ; bouton facultatif (« Réessayer »…). Annoncée par
 * TalkBack dès son apparition (région active polie).
 *
 * @param titre court, le problème (« Nirgescom injoignable ») ; [message] dit quoi faire.
 */
@Composable
fun MessageErreur(
    message: String,
    modifier: Modifier = Modifier,
    titre: String? = null,
    libelleAction: String = "Réessayer",
    onAction: (() -> Unit)? = null,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = if (onAction != null) 4.dp else 12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.padding(top = 2.dp))
                Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (titre != null) Text(titre, style = MaterialTheme.typography.titleSmall)
                    Text(message, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (onAction != null) {
                TextButton(onClick = onAction, modifier = Modifier.align(Alignment.End)) {
                    Text(libelleAction, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}

@ApercusClairSombre
@Composable
private fun ApercuEtatVideEtErreur() {
    StockCollectTheme {
        Surface {
            Column(Modifier.padding(16.dp)) {
                MessageErreur(
                    titre = "Nirgescom injoignable",
                    message = "Vérifiez le WiFi du dépôt, puis réessayez. La session reste sur la tablette.",
                    onAction = {},
                )
                EtatVide(
                    icone = Icons.AutoMirrored.Filled.List,
                    titre = "Aucune session",
                    message = "Les sessions apparaîtront ici dès la première collecte.",
                    action = { Button(onClick = {}) { Text("Nouvelle session") } },
                )
            }
        }
    }
}
