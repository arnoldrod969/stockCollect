package com.jdcosmetics.stockcollect.ui.session

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.domain.ArticleSaisie
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.ui.composants.ApercuCamera
import com.jdcosmetics.stockcollect.ui.composants.IndicateurScanner
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.StepperQuantite
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.util.FormatUtils
import java.math.BigDecimal

/** Tags de test de l'écran de saisie. */
object TagsSaisie {
    const val LISTE = "saisie_liste"
    const val RESULTATS = "saisie_resultats"
    fun ligne(codeProduit: String) = "saisie_ligne_$codeProduit"
    fun resultat(codeProduit: String) = "saisie_resultat_$codeProduit"
    const val FEUILLE_COMMANDE = "saisie_feuille_commande"
    const val FEUILLE_CLOTURE = "saisie_feuille_cloture"
    const val AJOUTER_COMMANDE = "saisie_ajouter_commande"
    const val FEUILLE_LOT = "saisie_feuille_lot"
    const val CHAMP_LOT = "saisie_champ_lot"
    const val AJOUTER_LOT = "saisie_ajouter_lot"
    fun lot(nom: String) = "saisie_lot_$nom"
    const val CONFIRMER_CLOTURE = "saisie_confirmer_cloture"
    const val CLOTURER = "saisie_cloturer"
    const val ENVOYER = "saisie_envoyer"
    const val RAFRAICHIR = "saisie_rafraichir"
    const val MENU = "saisie_menu"
    const val ABANDONNER = "saisie_abandonner"
    const val CONFIRMER_ABANDON = "saisie_confirmer_abandon"
    const val FILTRE_EN_STOCK = "saisie_filtre_en_stock"
    const val TOUT_AFFICHER = "saisie_tout_afficher"
    const val PROVENANCE_LOTS = "saisie_provenance_lots"
    const val AVERTISSEMENT_COMPLET = "saisie_avertissement_complet"
}

/** Durée de la mise en évidence d'une ligne après un ajout (contrat de direction : ~1,2 s). */
internal const val DUREE_MISE_EN_EVIDENCE_MS = 1200L

/**
 * Choix « caméra dépliée / repliée » de la saisie, gardé d'une session à l'autre : un magasinier
 * qui scanne à la douchette la replie une fois pour toutes. Préférences propres à l'écran.
 */
internal class PreferenceCamera(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("preferences_saisie", Context.MODE_PRIVATE)
    var depliee: Boolean
        get() = prefs.getBoolean("camera_depliee", true)
        set(valeur) = prefs.edit().putBoolean("camera_depliee", valeur).apply()
}

@Composable
internal fun rememberCameraDepliee(): Pair<Boolean, (Boolean) -> Unit> {
    val contexte = LocalContext.current
    val apercu = LocalInspectionMode.current
    val prefs = remember(contexte) { if (apercu) null else PreferenceCamera(contexte) }
    var depliee by remember { mutableStateOf(prefs?.depliee ?: true) }
    return depliee to { valeur -> depliee = valeur; prefs?.depliee = valeur }
}

/**
 * Bande de scan : aperçu caméra repliable, état de la douchette, bouton pour replier. Hors
 * aperçu caméra (repliée, ou [cameraDisponible] faux), la douchette et la recherche suffisent.
 */
@Composable
internal fun BandeScan(
    cameraDisponible: Boolean,
    cameraDepliee: Boolean,
    onCameraDepliee: (Boolean) -> Unit,
    cameraActive: Boolean,
    scannerPret: Boolean,
    hauteurCamera: Dp,
    onCode: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduites = animationsReduites
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (cameraDisponible) {
            AnimatedVisibility(
                visible = cameraDepliee,
                enter = if (reduites) fadeIn(tween(MouvementStockCollect.FONDU_COURT_MS))
                else expandVertically(MouvementStockCollect.ressort()) + fadeIn(),
                exit = if (reduites) fadeOut(tween(MouvementStockCollect.FONDU_COURT_MS))
                else shrinkVertically(MouvementStockCollect.ressort()) + fadeOut(),
            ) {
                ApercuCamera(
                    onCode = onCode,
                    actif = cameraActive && cameraDepliee,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(hauteurCamera),
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IndicateurScanner(pret = scannerPret)
            Spacer(Modifier.weight(1f))
            if (cameraDisponible) {
                TextButton(onClick = { onCameraDepliee(!cameraDepliee) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(
                        if (cameraDepliee) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(if (cameraDepliee) "Masquer la caméra" else "Afficher la caméra")
                }
            }
        }
    }
}

/**
 * Une ligne de la session : nom, code, stock Nirgescom, prix figé en pré-commande, quantité au
 * stepper. [onRetirer] non nul (brouillon) : corbeille au dernier pas, menu d'appui long. Mise en évidence après un ajout ([ajoutAffiche] non nul) : conteneur `primaryContainer`
 * et pastille « +1 », dans la même image que le bip.
 *
 * Le libellé de stock change sans toucher au [StepperQuantite] : son texte en cours de frappe
 * est un état propre au stepper, gardé par la clé de la ligne dans la liste, et une
 * recomposition (stock relu, quantité changée ailleurs) ne le remplace pas.
 */
@Composable
internal fun LigneSaisie(
    ligne: LigneCollecteEntity,
    libelleStock: String?,
    ajoutAffiche: String?,
    onQuantite: (Double) -> Unit,
    modifier: Modifier = Modifier,
    onRetirer: (() -> Unit)? = null,
    mentionEnvoi: String? = null,
    onSaisie: ((Double) -> Unit)? = null,
) {
    val couleurs = MaterialTheme.colorScheme
    var menuOuvert by remember { mutableStateOf(false) }
    val haptique = LocalHapticFeedback.current
    val reduites = animationsReduites
    val evidence = ajoutAffiche != null
    val fond by animateColorAsState(
        targetValue = if (evidence) couleurs.primaryContainer else couleurs.surface,
        animationSpec = if (reduites) tween(MouvementStockCollect.FONDU_COURT_MS) else MouvementStockCollect.ressort(),
        label = "fond ligne",
    )
    val contenu = if (evidence) couleurs.onPrimaryContainer else couleurs.onSurface
    val secondaire = if (evidence) couleurs.onPrimaryContainer.copy(alpha = 0.8f) else couleurs.onSurfaceVariant
    Surface(color = fond, contentColor = contenu, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .then(
                    if (onRetirer == null) {
                        Modifier
                    } else {
                        // Appui long : menu « Retirer de la session », visible quelle que soit la
                        // quantité (la corbeille du stepper n'apparaît qu'au dernier pas).
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(onLongPress = {
                                haptique.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuOuvert = true
                            })
                        }
                    },
                )
                .heightIn(min = 72.dp)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    ligne.nomProduitSnap,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        ligne.codeProduit.takeIf { it.isNotBlank() }, ligne.lot?.let { "lot $it" }, libelleStock, mentionEnvoi,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = secondaire,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ligne.prixVenteSnap?.let { prix ->
                    Text(
                        "${FormatUtils.formatPrix(prix)} l'unité · ${FormatUtils.formatPrix(montant(ligne.quantite, prix))}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = secondaire,
                    )
                }
            }
            AnimatedVisibility(
                visible = evidence,
                enter = if (reduites) fadeIn(tween(MouvementStockCollect.FONDU_COURT_MS))
                else scaleIn(MouvementStockCollect.ressort()) + fadeIn(),
                exit = fadeOut(tween(MouvementStockCollect.FONDU_COURT_MS)),
            ) {
                Surface(shape = MaterialTheme.shapes.small, color = couleurs.primary, contentColor = couleurs.onPrimary) {
                    Text(
                        ajoutAffiche.orEmpty(),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            StepperQuantite(
                quantite = ligne.quantite,
                onChange = onQuantite,
                libelle = "Quantité de ${ligne.nomProduitSnap}",
                // Sur primaryContainer, le tonal par défaut des « − » / « + » disparaît en clair.
                couleurBoutons = if (evidence) couleurs.surface else Color.Unspecified,
                onRetirer = onRetirer,
                libelleRetrait = libelleRetrait(ligne.nomProduitSnap),
                onSaisie = onSaisie,
            )
        }
        DropdownMenu(expanded = menuOuvert, onDismissRequest = { menuOuvert = false }) {
            DropdownMenuItem(
                text = { Text(LIBELLE_RETIRER_DE_LA_SESSION) },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                onClick = {
                    menuOuvert = false
                    onRetirer?.invoke()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

/** Action du menu d'appui long et de TalkBack sur une ligne de brouillon. */
internal const val LIBELLE_RETIRER_DE_LA_SESSION = "Retirer de la session"

/** Nom lu par TalkBack du bouton corbeille d'une ligne (« Retirer SÉRUM ÉCLAT »). */
internal fun libelleRetrait(nomProduit: String): String = "Retirer $nomProduit"

/**
 * [LigneSaisie] retirable, sans dialogue : la Snackbar « Annuler » qui suit rend le retrait
 * réversible (principe 4). Trois chemins (TASK-29) : la corbeille qui remplace « − » au dernier
 * pas (visible), l'appui long « Retirer de la session », le balayage dans les deux sens ; TalkBack
 * a la même action par « Retirer de la session ». L'écran de saisie n'affiche que des brouillons :
 * aucun retrait n'existe ailleurs (Détail, Fin de session).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LigneSaisieBalayable(
    ligne: LigneCollecteEntity,
    libelleStock: String?,
    ajoutAffiche: String?,
    onQuantite: (Double) -> Unit,
    onSupprimer: () -> Unit,
    modifier: Modifier = Modifier,
    mentionEnvoi: String? = null,
    onSaisie: ((Double) -> Unit)? = null,
) {
    val onSupprimerCourant by rememberUpdatedState(onSupprimer)
    val etat = rememberSwipeToDismissBoxState()
    LaunchedEffect(etat.currentValue) {
        if (etat.currentValue != SwipeToDismissBoxValue.Settled) onSupprimerCourant()
    }
    SwipeToDismissBox(
        state = etat,
        backgroundContent = {
            val versLaFin = etat.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                contentAlignment = if (versLaFin) Alignment.CenterStart else Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (etat.dismissDirection == SwipeToDismissBoxValue.Settled) Color.Transparent
                        else MaterialTheme.colorScheme.errorContainer,
                    )
                    .padding(horizontal = 24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text("Retirer", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        modifier = modifier
            .testTag(TagsSaisie.ligne(ligne.cle))
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(LIBELLE_RETIRER_DE_LA_SESSION) { onSupprimerCourant(); true },
                )
            },
    ) {
        LigneSaisie(
            ligne, libelleStock, ajoutAffiche, onQuantite,
            onRetirer = { onSupprimerCourant() }, mentionEnvoi = mentionEnvoi, onSaisie = onSaisie,
        )
    }
}

/**
 * Ligne déjà reçue par l'inventaire Odoo partagé (TASK-34.2) : ni balayage, ni corbeille, ni
 * appui long — elle ne se retire plus. Le « − » descend jusqu'à 0, qui reste un comptage.
 */
@Composable
internal fun LigneSaisieEnvoyee(
    ligne: LigneCollecteEntity,
    libelleStock: String?,
    ajoutAffiche: String?,
    onQuantite: (Double) -> Unit,
    mentionEnvoi: String?,
    modifier: Modifier = Modifier,
    onSaisie: ((Double) -> Unit)? = null,
) {
    LigneSaisie(
        ligne, libelleStock, ajoutAffiche, onQuantite,
        modifier = modifier.testTag(TagsSaisie.ligne(ligne.cle)),
        onRetirer = null,
        mentionEnvoi = mentionEnvoi,
        onSaisie = onSaisie,
    )
}

/**
 * Un résultat de recherche : toute la ligne ajoute l'article (inventaire : +1 ; pré-commande :
 * feuille de quantité), comme un scan. Le stock est montré comme à l'ancienne recherche.
 */
@Composable
internal fun ResultatRecherche(
    article: ArticleSaisie,
    libelleStock: String?,
    commande: Boolean,
    onChoisir: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = if (commande) "Choisir la quantité" else "Compter 1") { onChoisir() }
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag(TagsSaisie.resultat(article.cle)),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(article.libelle, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    article.codeProduit.takeIf { it.isNotEmpty() },
                    article.codeBarre.takeIf { article.idProduitOdoo != null },
                    "suivi par lot".takeIf { article.suiviLot },
                    libelleStock,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Cible de focus invisible, posée à la racine d'un écran ou d'une feuille et focalisée à
 * l'ouverture. Une douchette en mode clavier fait quitter à Android le mode tactile : sans cible,
 * le focus irait au premier élément focalisable — la flèche Retour, cerclée de gris, qu'un Entrée
 * égaré « cliquerait ». Ici le focus est tenu par un nœud qui ne fait rien.
 */
@Composable
internal fun CibleFocusRacine(requete: FocusRequester) {
    Box(
        Modifier
            .focusRequester(requete)
            .focusTarget(),
    )
}

/** [CibleFocusRacine] focalisée dès son affichage (feuilles modales, qui ont leur propre fenêtre). */
@Composable
internal fun CibleFocusFeuille() {
    val requete = remember { FocusRequester() }
    CibleFocusRacine(requete)
    LaunchedEffect(requete) { runCatching { requete.requestFocus() } }
}

/** Quantité × prix en décimal (3 × 0.1 ne donne pas 0.30000000000000004). */
internal fun montant(quantite: Double, prix: Double): Double =
    (BigDecimal(quantite.toString()) * BigDecimal(prix.toString())).toDouble()
