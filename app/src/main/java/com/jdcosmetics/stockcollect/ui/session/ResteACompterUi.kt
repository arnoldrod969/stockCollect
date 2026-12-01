package com.jdcosmetics.stockcollect.ui.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.PreremplissageOdoo
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.remote.PreparationDocument
import com.jdcosmetics.stockcollect.domain.service.ListeInventaire
import com.jdcosmetics.stockcollect.domain.service.ResteACompter
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche
import com.jdcosmetics.stockcollect.ui.composants.StepperQuantite
import com.jdcosmetics.stockcollect.ui.composants.TailleStepper
import com.jdcosmetics.stockcollect.util.DateUtils

/** Tags du reste à compter (TASK-34.5). */
object TagsResteACompter {
    const val BANDEAU = "reste_bandeau"
    const val FEUILLE = "reste_feuille"
    const val RECHERCHE = "reste_recherche"
    const val LISTE_COMPLETE = "reste_liste_complete"
    const val PREPARATION = "liste_preparation"
    const val EN_STOCK = "liste_en_stock"
    const val A_COMPTER = "liste_a_compter"
    const val TOUT_AFFICHER = "liste_tout_afficher"
    const val DIALOGUE = "liste_dialogue_quantite"
    const val QUANTITE = "liste_quantite"
    const val ENREGISTRER = "liste_enregistrer"
    fun article(cle: String) = "reste_article_$cle"
}

/**
 * Au-dessus des lignes d'un inventaire complet : combien il reste à compter parmi les articles en
 * stock, la progression, de quoi ouvrir ce reste et, avec [onListeComplete], toute la liste de
 * l'inventaire (TASK-34.8). Un article non compté garde son stock à la validation dans Odoo.
 */
@Composable
fun BandeauResteACompter(
    etat: ResteACompter.Etat,
    onOuvrir: () -> Unit,
    modifier: Modifier = Modifier,
    onListeComplete: (() -> Unit)? = null,
) {
    val connu = etat as? ResteACompter.Etat.Connu
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .then(if (connu != null) Modifier.clickable(role = Role.Button, onClick = onOuvrir) else Modifier)
            .testTag(TagsResteACompter.BANDEAU),
    ) {
        if (connu == null) {
            Text(
                ResteACompter.MESSAGE_INCONNU,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(ResteACompter.titre(connu), style = MaterialTheme.typography.titleSmall)
                    LinearProgressIndicator(
                        progress = { if (connu.attendus == 0) 1f else connu.comptes.toFloat() / connu.attendus },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        ResteACompter.progression(connu),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Voir ce qu'il reste à compter",
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
    if (onListeComplete != null) {
        TextButton(
            onClick = onListeComplete,
            modifier = Modifier.padding(horizontal = 8.dp).testTag(TagsResteACompter.LISTE_COMPLETE),
        ) { Text("Toute la liste de l'inventaire") }
    }
}

/**
 * La liste complète de l'inventaire, comme Odoo (TASK-34.8) : une ligne par article, lot et
 * emplacement, filtrable par texte, « En stock seulement » (par défaut : la façon d'inventorier
 * d'avant) et « À compter ». Un appui saisit la quantité comptée de cette ligne.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeuilleListeInventaire(
    liste: ListeInventaire.Liste,
    session: SessionEntity,
    preparation: PreparationDocument?,
    aCompterAuDepart: Boolean,
    rafraichissementEnCours: Boolean,
    saisiePossible: Boolean,
    onRafraichir: () -> Unit,
    onSaisir: (ListeInventaire.Element) -> Unit,
    onFermer: () -> Unit,
) {
    val etatFeuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var texte by rememberSaveable { mutableStateOf("") }
    var enStock by rememberSaveable { mutableStateOf(true) }
    var aCompter by rememberSaveable { mutableStateOf(aCompterAuDepart) }
    val filtre = ListeInventaire.Filtre(texte, enStock, aCompter)
    val vue = remember(liste, filtre) { ListeInventaire.filtrer(liste.elements, filtre) }
    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = etatFeuille,
        modifier = Modifier.testTag(TagsResteACompter.FEUILLE),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Liste de l'inventaire", style = MaterialTheme.typography.titleLarge)
            Text(
                "${pluriel(liste.elements.size, "ligne")} : article, lot et emplacement, comme dans Odoo. " +
                    PreremplissageOdoo.nonCompte(session.preremplissageOdoo),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                provenanceListe(liste.source, session),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            preparation?.let { ListeInventaire.avisPreparation(it.lignesPosees, it.lignesAttendues) }?.let { avis ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag(TagsResteACompter.PREPARATION)) {
                    Text(avis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = onRafraichir, enabled = !rafraichissementEnCours) { Text("Rafraîchir") }
                }
            }
            ChampRecherche(
                valeur = texte,
                onValeurChange = { texte = it },
                indication = "Filtrer par nom, code, lot ou emplacement",
                modifier = Modifier.fillMaxWidth().testTag(TagsResteACompter.RECHERCHE),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PuceFiltre("En stock seulement", enStock, { enStock = it }, Modifier.testTag(TagsResteACompter.EN_STOCK))
                PuceFiltre("À compter", aCompter, { aCompter = it }, Modifier.testTag(TagsResteACompter.A_COMPTER))
            }
            ListeInventaire.avisMasquees(vue)?.let { avis ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        avis,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { enStock = false; aCompter = false },
                        modifier = Modifier.testTag(TagsResteACompter.TOUT_AFFICHER),
                    ) { Text("Tout afficher") }
                }
            }
        }
        LazyColumn(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp)) {
            items(vue.visibles, key = { it.cle }) { e ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .then(if (saisiePossible) Modifier.clickable { onSaisir(e) } else Modifier)
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .testTag(TagsResteACompter.article(e.cle)),
                ) {
                    Text(
                        e.nom,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    ListeInventaire.detail(e).takeIf { it.isNotEmpty() }?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        ListeInventaire.valeurs(e, liste.source) + if (e.enConflit) " · Conflit avec Odoo" else "",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = when {
                            e.enConflit -> MaterialTheme.colorScheme.error
                            e.ligne != null -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                HorizontalDivider(Modifier.padding(start = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun PuceFiltre(libelle: String, actif: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = actif,
        onClick = { onChange(!actif) },
        label = { Text(libelle) },
        leadingIcon = if (actif) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        modifier = modifier,
    )
}

private fun provenanceListe(source: ListeInventaire.Source, session: SessionEntity): String = when (source) {
    ListeInventaire.Source.DOCUMENT -> session.etatOdooLuLe?.let {
        "D'après le document Odoo lu le ${DateUtils.toDisplay(it)}, tablettes et Odoo web compris."
    } ?: "D'après le document Odoo, tablettes et Odoo web compris."
    ListeInventaire.Source.CATALOGUE ->
        "Document Odoo pas encore lu : articles en stock du catalogue téléchargé, comptages des " +
            "autres tablettes inconnus. Rafraîchissez avec le réseau pour la liste complète."
    ListeInventaire.Source.AUCUNE -> ResteACompter.MESSAGE_INCONNU
}

private fun pluriel(n: Int, mot: String): String = "$n $mot${if (n > 1) "s" else ""}"

/**
 * La quantité comptée d'une ligne de la liste : celle de cette tablette si elle l'a déjà comptée,
 * sinon le stock (On Hand), comme Odoo pré-remplit Compté. L'écart se lit pendant la saisie.
 */
@Composable
internal fun DialogueQuantiteListe(
    element: ListeInventaire.Element,
    source: ListeInventaire.Source,
    onValider: (Double) -> Unit,
    onFermer: () -> Unit,
) {
    val depart = element.ligne?.quantite ?: (element.onHand ?: 0.0).coerceAtLeast(0.0)
    var quantite by remember(element.cle) { mutableDoubleStateOf(depart) }
    val probleme = ValidationEnvoi.problemeQuantite(quantite)?.let { "La quantité $it." }
    val apercu = ListeInventaire.valeurs(
        element.copy(
            ligne = (element.ligne ?: LigneCollecteEntity(
                idSession = 0, codeProduit = element.codeProduit.orEmpty(), nomProduitSnap = element.nom,
                quantite = quantite, dateSaisie = "", idProduitOdoo = element.idProduitOdoo, lot = element.lot,
                emplacementId = element.emplacementId,
            )).copy(quantite = quantite),
        ),
        source,
    )
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(element.nom, maxLines = 3, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ListeInventaire.detail(element).takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
                StepperQuantite(
                    quantite = quantite,
                    onChange = { quantite = it },
                    onSaisie = { quantite = it },
                    taille = TailleStepper.Ligne,
                    libelle = "Quantité comptée",
                    modifier = Modifier.testTag(TagsResteACompter.QUANTITE),
                )
                Text(
                    probleme ?: apercu,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if (probleme != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onValider(quantite) },
                enabled = probleme == null && quantite >= 0.0,
                modifier = Modifier.testTag(TagsResteACompter.ENREGISTRER),
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
        modifier = Modifier.testTag(TagsResteACompter.DIALOGUE),
    )
}
