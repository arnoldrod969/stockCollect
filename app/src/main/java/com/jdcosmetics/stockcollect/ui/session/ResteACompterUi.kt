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
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.domain.service.ResteACompter
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche

/** Tags du reste à compter (TASK-34.5). */
object TagsResteACompter {
    const val BANDEAU = "reste_bandeau"
    const val FEUILLE = "reste_feuille"
    const val RECHERCHE = "reste_recherche"
    fun article(cle: String) = "reste_article_$cle"
}

/**
 * Au-dessus des lignes d'un inventaire complet : combien il reste à compter, la progression, et
 * de quoi ouvrir la liste. Un article non compté passe à 0 à la validation dans Odoo.
 */
@Composable
fun BandeauResteACompter(etat: ResteACompter.Etat, onOuvrir: () -> Unit, modifier: Modifier = Modifier) {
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
                    contentDescription = "Voir la liste",
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

/**
 * La liste des articles attendus que personne n'a comptés, par code. Un appui compte l'article
 * comme un résultat de recherche ; un produit absent du catalogue téléchargé se compte en le
 * scannant ou en le cherchant.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FeuilleResteACompter(
    etat: ResteACompter.Etat.Connu,
    session: SessionEntity,
    onCompter: (ArticleOdooEntity, lot: String?) -> Unit,
    onFermer: () -> Unit,
) {
    val etatFeuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var filtre by rememberSaveable { mutableStateOf("") }
    val restants = remember(etat.restants, filtre) { ResteACompter.filtrer(etat.restants, filtre) }
    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = etatFeuille,
        modifier = Modifier.testTag(TagsResteACompter.FEUILLE),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(ResteACompter.titre(etat), style = MaterialTheme.typography.titleLarge)
            Text(
                "${ResteACompter.progression(etat)}. À la validation dans Odoo, un article non compté passe à 0.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                ResteACompter.provenance(etat, session),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (etat.restants.size > 8) {
                ChampRecherche(
                    valeur = filtre,
                    onValeurChange = { filtre = it },
                    indication = "Filtrer par nom ou code",
                    modifier = Modifier.fillMaxWidth().testTag(TagsResteACompter.RECHERCHE),
                )
            }
        }
        LazyColumn(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 24.dp)) {
            items(restants, key = { it.cle }) { a ->
                val article = a.article
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .then(if (article != null) Modifier.clickable { onCompter(article, a.lot) } else Modifier)
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                        .testTag(TagsResteACompter.article(a.cle)),
                ) {
                    Text(
                        a.nom,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        ResteACompter.detail(a),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(Modifier.padding(start = 24.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
