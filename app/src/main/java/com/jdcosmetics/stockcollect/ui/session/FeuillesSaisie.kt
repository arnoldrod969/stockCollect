package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import com.jdcosmetics.stockcollect.domain.service.totalIndicatif
import com.jdcosmetics.stockcollect.ui.composants.StepperQuantite
import com.jdcosmetics.stockcollect.ui.composants.TailleStepper
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.FormatUtils
import kotlinx.coroutines.launch

/**
 * Pré-commande : la quantité d'un article scanné ou choisi, au gros chiffre, avec le prix rayon
 * qui sera figé et le total indicatif. Un prix que Nirgescom refuserait a déjà été arrêté avant
 * l'ouverture (`SaisieViewModel.ajoutRefuse`) : la feuille ne s'ouvre pas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeuilleQuantiteCommande(
    enAttente: ArticleAQuantifier,
    onAjouter: (Double) -> Unit,
    onFermer: () -> Unit,
) {
    val etatFeuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var quantite by remember(enAttente) { mutableDoubleStateOf(1.0) }
    // Un double appui ne doit pas ajouter deux fois : la feuille met un instant à se refermer.
    var confirmee by remember(enAttente) { mutableStateOf(false) }
    val probleme = when {
        quantite <= 0.0 -> "Indiquez au moins une unité."
        else -> ValidationEnvoi.problemeQuantite(quantite)?.let { "La quantité $it." }
    }

    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = etatFeuille,
        modifier = Modifier.testTag(TagsSaisie.FEUILLE_COMMANDE),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            // Douchette : le focus reste ici, jamais sur « Ajouter à la commande » qu'un Entrée
            // égaré déclencherait.
            CibleFocusFeuille()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    enAttente.article.libelle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    listOfNotNull(enAttente.article.codeProduit, enAttente.codeBarre).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LigneValeur(
                    "Prix rayon (figé)",
                    enAttente.prixFige?.let(FormatUtils::formatPrix) ?: "Sans prix",
                )
                Text(
                    enAttente.libelleStock,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                enAttente.quantiteDejaCommandee?.let { deja ->
                    LigneValeur("Déjà dans la commande", formatUnites(deja))
                }
            }
            StepperQuantite(
                quantite = quantite,
                onChange = { quantite = it },
                taille = TailleStepper.Grande,
                libelle = "Quantité de ${enAttente.article.nomProduit}",
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            if (probleme != null) {
                Text(probleme, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            enAttente.prixFige?.let { prix ->
                LigneValeur("Total indicatif", FormatUtils.formatPrix(montant(quantite, prix)), fort = true)
            }
            Button(
                onClick = {
                    // Une quantité tapée sans « Entrée » est écrite à la perte du focus : on la
                    // provoque avant de lire la quantité, sinon c'est l'ancienne qui partirait.
                    focus.clearFocus()
                    val choisie = quantite
                    if (confirmee || choisie <= 0.0 || ValidationEnvoi.problemeQuantite(choisie) != null) return@Button
                    confirmee = true
                    scope.launch { etatFeuille.hide() }.invokeOnCompletion { onAjouter(choisie) }
                },
                enabled = probleme == null && !confirmee,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(TagsSaisie.AJOUTER_COMMANDE),
            ) {
                Icon(Icons.Filled.ShoppingCart, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Ajouter à la commande")
            }
        }
    }
}

/**
 * Article Odoo suivi par lot (TASK-32) : le lot, puis la quantité. Les lots en stock au dernier
 * import sont proposés en puces, le dernier compté présélectionné ; un lot absent de la liste se
 * tape (odoo-api le refusera s'il n'existe pas dans Odoo). Une ligne par lot.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FeuilleLot(
    enAttente: ArticleALot,
    onAjouter: (lot: String, quantite: Double) -> Unit,
    onFermer: () -> Unit,
) {
    val etatFeuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var lot by remember(enAttente) {
        mutableStateOf(enAttente.lotPropose ?: enAttente.lots.singleOrNull().orEmpty())
    }
    var quantite by remember(enAttente) { mutableDoubleStateOf(1.0) }
    var confirmee by remember(enAttente) { mutableStateOf(false) }
    val probleme = when {
        lot.isBlank() -> "Choisissez ou tapez le lot."
        lot.trim().length > LONGUEUR_LOT_MAX -> "Le lot dépasse $LONGUEUR_LOT_MAX caractères."
        quantite <= 0.0 -> "Indiquez au moins une unité."
        else -> ValidationEnvoi.problemeQuantite(quantite)?.let { "La quantité $it." }
    }

    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = etatFeuille,
        modifier = Modifier.testTag(TagsSaisie.FEUILLE_LOT),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            CibleFocusFeuille()
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    enAttente.article.libelle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "Article suivi par lot : indiquez le lot compté.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (enAttente.lots.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    enAttente.lots.forEach { nom ->
                        FilterChip(
                            selected = lot.trim() == nom,
                            onClick = { lot = nom },
                            label = { Text(nom) },
                            modifier = Modifier.testTag(TagsSaisie.lot(nom)),
                        )
                    }
                }
            } else {
                Text(
                    "Aucun lot en stock connu pour cet article : tapez-le.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Provenance (TASK-33.4) : ces lots sont ceux qu'Odoo avait au téléchargement.
            enAttente.provenance?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(TagsSaisie.PROVENANCE_LOTS),
                )
            }
            OutlinedTextField(
                value = lot,
                onValueChange = { lot = it },
                label = { Text("Lot") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TagsSaisie.CHAMP_LOT),
            )
            StepperQuantite(
                quantite = quantite,
                onChange = { quantite = it },
                taille = TailleStepper.Grande,
                libelle = "Quantité de ${enAttente.article.nomProduit}",
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            if (probleme != null) {
                Text(probleme, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = {
                    focus.clearFocus()
                    val choisie = quantite
                    val nom = lot.trim()
                    if (confirmee || nom.isEmpty() || choisie <= 0.0 || ValidationEnvoi.problemeQuantite(choisie) != null) {
                        return@Button
                    }
                    confirmee = true
                    scope.launch { etatFeuille.hide() }.invokeOnCompletion { onAjouter(nom, choisie) }
                },
                enabled = probleme == null && !confirmee,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(TagsSaisie.AJOUTER_LOT),
            ) { Text("Compter dans ce lot") }
        }
    }
}

/** Longueur maximale d'un nom de lot, celle qu'odoo-api accepte. */
internal const val LONGUEUR_LOT_MAX = 64

/**
 * Récapitulatif avant la clôture : **toutes** les lignes, les totaux, et ce qui ne pourra plus
 * être fait. La clôture est irréversible (principe 4) ; elle se voit avant d'être faite.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeuilleCloture(
    session: SessionEntity?,
    lignes: List<LigneCollecteEntity>,
    enCours: Boolean,
    onConfirmer: () -> Unit,
    onFermer: () -> Unit,
) {
    val etatFeuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val commande = session?.typeOperation == TypeOperation.COMMANDE
    val unites = totalUnites(lignes)
    val total = totalIndicatif(lignes)
    ModalBottomSheet(
        onDismissRequest = { if (!enCours) onFermer() },
        sheetState = etatFeuille,
        modifier = Modifier.testTag(TagsSaisie.FEUILLE_CLOTURE),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        ) {
            CibleFocusFeuille()
            Text(
                "Clôturer ${if (commande) "la pré-commande" else "l'inventaire"} ?",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            if (commande) {
                Text(
                    listOfNotNull(session?.nomClient, session?.numDocument).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${pluriel(lignes.size, "article")} · ${formatUnites(unites)} ${libelleUnites(unites)}" +
                    (total?.let { " · total indicatif ${FormatUtils.formatPrix(it)}" } ?: ""),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
            Surface(
                // Avertissement (irréversible), pas une erreur : l'ambre des brouillons.
                color = StockCollectTheme.couleursStatut.brouillon.conteneur,
                contentColor = StockCollectTheme.couleursStatut.brouillon.surConteneur,
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
                    Icon(Icons.Filled.Lock, contentDescription = null)
                    Text(
                        "Une fois clôturée, la session ne se modifie plus : plus d'ajout ni de " +
                            "correction. Vous pourrez ensuite l'envoyer à ${Catalogue.label(session?.catalogue ?: Catalogue.NIRGESCOM)} ou l'exporter en CSV.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            avertissementInventaireComplet(session)?.let { texte ->
                Surface(
                    color = StockCollectTheme.couleursStatut.brouillon.conteneur,
                    contentColor = StockCollectTheme.couleursStatut.brouillon.surConteneur,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.testTag(TagsSaisie.AVERTISSEMENT_COMPLET),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Filled.Warning, contentDescription = null)
                        Text(texte, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        LazyColumn(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(top = 8.dp),
        ) {
            items(lignes, key = { it.idLigne }) { ligne ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(ligne.nomProduitSnap, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            ligne.codeProduit + (ligne.lot?.let { " · lot $it" } ?: "") + (ligne.prixVenteSnap?.let { " · ${FormatUtils.formatPrix(it)} l'unité" } ?: ""),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        FormatUtils.formatQuantiteAffichage(ligne.quantite),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            OutlinedButton(
                onClick = onFermer,
                enabled = !enCours,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp),
            ) { Text("Continuer la saisie") }
            Button(
                onClick = onConfirmer,
                enabled = !enCours,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .testTag(TagsSaisie.CONFIRMER_CLOTURE),
            ) {
                if (enCours) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Text("Clôturer")
                }
            }
        }
    }
}

@Composable
private fun LigneValeur(libelle: String, valeur: String, fort: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(libelle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(
            valeur,
            style = (if (fort) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
                .copy(fontFeatureSettings = "tnum"),
        )
    }
}
