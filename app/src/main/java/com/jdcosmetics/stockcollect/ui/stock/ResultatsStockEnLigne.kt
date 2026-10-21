package com.jdcosmetics.stockcollect.ui.stock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.domain.service.LigneStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ModeStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ResultatStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigne
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.composants.Pastille

/** Tags de test de l'écran Stock. */
object TagsStock {
    const val ONGLET_PREFIXE = "stock_onglet_"
    const val MESSAGE_VIDE = "stock_en_ligne_vide"
    const val LIGNE = "stock_ligne"
}

/**
 * Le résultat d'une consultation en ligne, en éléments de liste paresseuse : chargement, liste
 * (zéros masqués mais comptés, filtre local en mode dépôt), « vide », échec, non configuré.
 *
 * @param invite ce que l'écran dit tant que rien n'est consulté (aucun dépôt, aucun article).
 */
internal fun LazyListScope.resultatEnLigne(
    mode: ModeStockEnLigne,
    consultation: ConsultationStock,
    afficherZeros: Boolean,
    onAfficherZeros: (Boolean) -> Unit,
    filtre: String,
    onFiltre: (String) -> Unit,
    onReessayer: () -> Unit,
    onConnexion: () -> Unit,
    invite: @Composable () -> Unit,
) {
    when (val resultat = consultation.resultat) {
        null -> item(key = "invite") {
            if (consultation.enCours) ChargementEnLigne() else invite()
        }
        is ResultatStockEnLigne.Succes -> {
            val stock = resultat.stock
            val visibles = AffichageStock.filtrer(stock.visibles(afficherZeros), mode, filtre)
            item(key = "entete") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stock.descriptionDate(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (mode == ModeStockEnLigne.DEPOT && stock.depotRegle) Pastille("Mon dépôt", couleur = null)
                    }
                    if (stock.lignesIgnorees > 0) {
                        Text(
                            AffichageStock.lignesIgnorees(stock.lignesIgnorees),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (mode == ModeStockEnLigne.DEPOT) {
                        ChampRecherche(valeur = filtre, onValeurChange = onFiltre, indication = "Filtrer par nom ou code")
                    }
                    if (stock.nbZeros > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (afficherZeros) {
                                    "Zéros affichés (${stock.nbZeros})"
                                } else {
                                    AffichageStock.zerosMasques(stock.zerosMasques(afficherZeros), mode)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onAfficherZeros(!afficherZeros) }) {
                                Text(if (afficherZeros) "Masquer" else "Afficher")
                            }
                        }
                    }
                }
            }
            if (visibles.isEmpty()) {
                item(key = "aucune") {
                    EtatVide(
                        icone = Icons.Filled.Search,
                        titre = if (filtre.isNotBlank()) "Aucune ligne ne correspond" else "Tout est à zéro",
                        message = if (filtre.isNotBlank()) {
                            "Rien ne correspond à « ${filtre.trim()} » dans ce résultat."
                        } else {
                            "Toutes les lignes sont à zéro ; affichez-les pour les voir."
                        },
                    )
                }
            } else {
                // Clé par position : la consultation en ligne ne dédoublonne pas (une même paire
                // dépôt/produit peut revenir deux fois), et une clé en double ferait planter la liste.
                itemsIndexed(visibles, key = { i, _ -> "ligne_$i" }) { _, ligne ->
                    LigneEnLigne(ligne, mode)
                }
            }
        }
        is ResultatStockEnLigne.Vide -> item(key = "vide") {
            Column(Modifier.semantics(mergeDescendants = true) {}.testTag(TagsStock.MESSAGE_VIDE)) {
                EtatVide(
                    icone = Icons.Filled.Info,
                    titre = "Aucun stock",
                    message = resultat.message + "\n" + StockEnLigne.descriptionDate(resultat.arreteLe),
                    action = { TextButton(onClick = onReessayer) { Text("Actualiser") } },
                )
            }
        }
        is ResultatStockEnLigne.Echec -> item(key = "echec") {
            MessageErreur(
                titre = "Consultation impossible",
                message = resultat.message,
                onAction = onReessayer,
                modifier = Modifier.padding(16.dp),
            )
        }
        is ResultatStockEnLigne.NonConfigure -> item(key = "non_configure") {
            NonConfigure(resultat.message, onConnexion)
        }
    }
}

/** Connexion non réglée : où la régler. */
@Composable
internal fun NonConfigure(message: String, onConnexion: () -> Unit) {
    EtatVide(
        icone = Icons.Filled.Lock,
        titre = "Connexion non réglée",
        message = message,
        action = { Button(onClick = onConnexion, modifier = Modifier.heightIn(min = 48.dp)) { Text("Régler la connexion") } },
    )
}

@Composable
internal fun ChargementEnLigne() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
    ) {
        CircularProgressIndicator()
        Text(
            "Lecture du stock dans Nirgescom…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Le chiffre d'une quantité de stock : chiffres tabulaires, négatif en couleur d'erreur. */
@Composable
internal fun TexteQuantite(quantite: Double?, modifier: Modifier = Modifier) {
    val inconnue = quantite == null
    Text(
        text = AffichageStock.quantite(quantite),
        style = if (inconnue) {
            MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic)
        } else {
            MaterialTheme.typography.titleMedium.merge(TextStyle(fontFeatureSettings = "tnum"))
        },
        color = when {
            inconnue -> MaterialTheme.colorScheme.onSurfaceVariant
            AffichageStock.estNegative(quantite) -> MaterialTheme.colorScheme.error
            else -> Color.Unspecified
        },
        modifier = modifier,
    )
}

/**
 * Une ligne de résultat. Mode dépôt : le produit ; mode article : le dépôt, celui de la tablette
 * en `primaryContainer` avec « Mon dépôt » écrit (la couleur n'est qu'un appui).
 */
@Composable
private fun LigneEnLigne(ligne: LigneStockEnLigne, mode: ModeStockEnLigne) {
    val miseEnAvant = mode == ModeStockEnLigne.ARTICLE && ligne.estDepotRegle
    ListItem(
        headlineContent = {
            Text(if (mode == ModeStockEnLigne.DEPOT) ligne.libelleProduit else ligne.libelleDepot)
        },
        supportingContent = {
            val code = if (mode == ModeStockEnLigne.DEPOT) ligne.codeProduit else ligne.codeMagasin
            Text(if (miseEnAvant) "$code · Mon dépôt" else code)
        },
        trailingContent = { TexteQuantite(ligne.quantite) },
        colors = if (miseEnAvant) {
            ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                headlineColor = MaterialTheme.colorScheme.onPrimaryContainer,
                supportingColor = MaterialTheme.colorScheme.onPrimaryContainer,
                trailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            ListItemDefaults.colors()
        },
        modifier = Modifier
            .testTag(TagsStock.LIGNE)
            .semantics(mergeDescendants = true) {},
    )
}
