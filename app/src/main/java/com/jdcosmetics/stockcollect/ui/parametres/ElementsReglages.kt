package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.data.db.entity.MagasinEntity
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/**
 * Éléments communs aux écrans du lot « réglages et stock » (Réglages, Connexion, Apparence, Import,
 * Stock). Locaux au lot : `ui/composants/` reste le seul jeu partagé de l'app.
 */

/** Largeur de lecture d'un formulaire ou d'une liste de réglages, centrée sur tablette. */
internal val LARGEUR_CONTENU = 720.dp

/** Titre de section d'un formulaire : `titleSmall` en `primary`, annoncé comme en-tête. */
@Composable
internal fun TitreSection(texte: String, modifier: Modifier = Modifier) {
    Text(
        text = texte,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

/**
 * Résultat réussi affiché **dans** l'écran (pendant de `MessageErreur`) : conteneur « envoyée »
 * de la palette des statuts, icône, texte. Reste affiché jusqu'à la tentative suivante.
 */
@Composable
internal fun MessageSucces(message: String, modifier: Modifier = Modifier, titre: String? = null) {
    val couleur = StockCollectTheme.couleursStatut.synchronisee
    Surface(
        color = couleur.conteneur,
        contentColor = couleur.surConteneur,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.padding(top = 2.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (titre != null) Text(titre, style = MaterialTheme.typography.titleSmall)
                Text(message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * Champ « liste de choix » : l'allure d'un champ de formulaire M3 (libellé, valeur, flèche), mais
 * un toucher ouvre le choix ([onClick]) au lieu du clavier. Lu par TalkBack comme un bouton.
 */
@Composable
internal fun ChampChoix(
    libelle: String,
    valeur: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    indication: String = "",
    aide: String? = null,
    erreur: String? = null,
    enabled: Boolean = true,
) {
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = valeur,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(libelle) },
            placeholder = if (indication.isNotEmpty()) ({ Text(indication) }) else null,
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            isError = erreur != null,
            supportingText = (erreur ?: aide)?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        // Calque transparent au-dessus du champ : un champ en lecture seule ne réagit pas au
        // toucher par lui-même.
        Box(
            Modifier
                .matchParentSize()
                .clickable(enabled = enabled, role = Role.Button, onClickLabel = libelle, onClick = onClick),
        )
    }
}

/**
 * Choix d'un dépôt dans le cache `magasins`, en dialogue (une décision qui interrompt). Les dépôts
 * que [choisissable] refuse **restent listés**, sans bouton radio, avec [detail] pour dire
 * pourquoi : les masquer laisserait chercher un dépôt absent sans jamais savoir pourquoi.
 * Un champ de recherche apparaît au-delà de [SEUIL_RECHERCHE] dépôts.
 */
@Composable
internal fun DialogueChoixDepot(
    titre: String,
    magasins: List<MagasinEntity>,
    codeChoisi: String?,
    libelle: (MagasinEntity) -> String,
    detail: (MagasinEntity) -> String?,
    onChoisir: (MagasinEntity) -> Unit,
    onFermer: () -> Unit,
    choisissable: (MagasinEntity) -> Boolean = { true },
) {
    var recherche by remember { mutableStateOf("") }
    val visibles = remember(magasins, recherche) {
        val r = recherche.trim()
        if (r.isEmpty()) magasins
        else magasins.filter {
            it.codeMagasin.contains(r, ignoreCase = true) || it.nomMagasin.orEmpty().contains(r, ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(titre) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (magasins.size > SEUIL_RECHERCHE) {
                    ChampRecherche(valeur = recherche, onValeurChange = { recherche = it }, indication = "Nom ou code du dépôt")
                }
                if (visibles.isEmpty()) {
                    Text(
                        "Aucun dépôt ne correspond.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .selectableGroup(),
                ) {
                    items(visibles, key = { it.codeMagasin }) { magasin ->
                        LigneDepot(
                            libelle = libelle(magasin),
                            detail = detail(magasin),
                            choisi = magasin.codeMagasin == codeChoisi,
                            choisissable = choisissable(magasin),
                            onClick = { onChoisir(magasin) },
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

@Composable
private fun LigneDepot(
    libelle: String,
    detail: String?,
    choisi: Boolean,
    choisissable: Boolean,
    onClick: () -> Unit,
) {
    val couleurTexte = if (choisissable) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(
                if (choisissable) Modifier.selectable(selected = choisi, role = Role.RadioButton, onClick = onClick)
                else Modifier,
            )
            .padding(vertical = 6.dp),
    ) {
        if (choisissable) {
            RadioButton(selected = choisi, onClick = null)
        } else {
            Box(Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(libelle, style = MaterialTheme.typography.bodyLarge, color = couleurTexte)
            if (!detail.isNullOrBlank()) {
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (choisissable) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** Au-delà, le dialogue de choix d'un dépôt propose une recherche. */
private const val SEUIL_RECHERCHE = 8

/** Modificateur commun : largeur de lecture bornée, centrée par le parent. */
internal fun Modifier.largeurContenu(): Modifier = this.widthIn(max = LARGEUR_CONTENU).fillMaxWidth()

@ApercusClairSombre
@Composable
private fun ApercuElementsReglages() {
    StockCollectTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                TitreSection("Dépôt")
                ChampChoix(
                    libelle = "Dépôt",
                    valeur = "DÉPÔT CENTRAL DÉMO (DEMO01)",
                    onClick = {},
                    aide = "Celui de la clé d'API.",
                )
                MessageSucces("Connexion établie. Nirgescom version 1.4.0.")
            }
        }
    }
}
