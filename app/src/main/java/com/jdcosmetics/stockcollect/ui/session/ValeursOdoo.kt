package com.jdcosmetics.stockcollect.ui.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.remote.ReponsesInventaires
import com.jdcosmetics.stockcollect.domain.service.LignesOdoo

/** Tags des valeurs Odoo et des conflits (TASK-34.4). */
object TagsValeursOdoo {
    fun valeurs(cle: String) = "odoo_valeurs_$cle"
    fun conflit(cle: String) = "odoo_conflit_$cle"
    fun choisir(cle: String) = "odoo_choisir_$cle"
    const val AVIS_CONFLITS = "odoo_avis_conflits"
    const val PROVENANCE = "odoo_provenance"
    const val DIALOGUE = "odoo_dialogue_conflit"
    const val GARDER = "odoo_garder"
    const val ECRIRE = "odoo_ecrire"
    const val ADDITIONNER = "odoo_additionner"
    const val CONFIRMER = "odoo_confirmer_conflit"
}

/**
 * Sous une ligne d'un inventaire partagé : On Hand, compté, écart et part de la tablette tels que
 * le document Odoo les porte, et, en conflit, qui a saisi quoi dans Odoo web avec « Choisir ».
 */
@Composable
fun ValeursOdooLigne(
    ligne: LigneCollecteEntity,
    odoo: LigneOdooEntity?,
    onChoisir: ((LigneOdooEntity) -> Unit)?,
    modifier: Modifier = Modifier,
    /** Le texte de la ligne de valeurs ; par défaut, les valeurs lues dans le document. */
    texte: String = LignesOdoo.valeurs(ligne, odoo),
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            texte,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag(TagsValeursOdoo.valeurs(ligne.cle)),
        )
        if (odoo != null && odoo.enConflit) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TagsValeursOdoo.conflit(ligne.cle)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                ) {
                    Text(
                        LignesOdoo.messageConflit(odoo),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    if (onChoisir != null) {
                        TextButton(
                            onClick = { onChoisir(odoo) },
                            modifier = Modifier.testTag(TagsValeursOdoo.choisir(ligne.cle)),
                        ) {
                            Text("Choisir", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/** En tête de liste : combien de lignes attendent un choix. */
@Composable
fun AvisConflitsOdoo(message: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag(TagsValeursOdoo.AVIS_CONFLITS),
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

/**
 * Le choix sur une ligne en conflit : rien n'est présélectionné, et « Confirmer » reste grisé
 * tant que l'utilisateur n'a pas choisi — on ne remplace jamais la saisie de quelqu'un d'autre
 * par un geste distrait.
 */
@Composable
fun DialogueConflitOdoo(
    nomArticle: String,
    odoo: LigneOdooEntity,
    onConfirmer: (String) -> Unit,
    onFermer: () -> Unit,
) {
    var choix by remember(odoo) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onFermer,
        modifier = Modifier.testTag(TagsValeursOdoo.DIALOGUE),
        title = { Text("Conflit avec Odoo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(nomArticle, fontWeight = FontWeight.Medium)
                Text(LignesOdoo.messageConflit(odoo), style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Mettez-vous d'accord avec la personne qui a saisi dans Odoo avant de choisir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(Modifier.selectableGroup()) {
                    OptionConflit(
                        libelle = LignesOdoo.libelleGarder(odoo),
                        choisie = choix == ReponsesInventaires.CHOIX_GARDER_ODOO,
                        tag = TagsValeursOdoo.GARDER,
                        onChoisir = { choix = ReponsesInventaires.CHOIX_GARDER_ODOO },
                    )
                    OptionConflit(
                        libelle = LignesOdoo.libelleEcrire(odoo),
                        choisie = choix == ReponsesInventaires.CHOIX_ECRIRE_COMPTAGE,
                        tag = TagsValeursOdoo.ECRIRE,
                        onChoisir = { choix = ReponsesInventaires.CHOIX_ECRIRE_COMPTAGE },
                    )
                    if (LignesOdoo.peutAdditionner(odoo)) {
                        OptionConflit(
                            libelle = LignesOdoo.libelleAdditionner(odoo),
                            choisie = choix == ReponsesInventaires.CHOIX_ADDITIONNER,
                            tag = TagsValeursOdoo.ADDITIONNER,
                            onChoisir = { choix = ReponsesInventaires.CHOIX_ADDITIONNER },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { choix?.let(onConfirmer) },
                enabled = choix != null,
                modifier = Modifier.testTag(TagsValeursOdoo.CONFIRMER),
            ) { Text("Confirmer") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Plus tard") } },
    )
}

@Composable
private fun OptionConflit(libelle: String, choisie: Boolean, tag: String, onChoisir: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = choisie, onClick = onChoisir, role = Role.RadioButton)
            .padding(vertical = 4.dp)
            .testTag(tag),
    ) {
        RadioButton(selected = choisie, onClick = null)
        Text(libelle, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
    }
}
