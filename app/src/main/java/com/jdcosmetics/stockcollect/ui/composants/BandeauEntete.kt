package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.animation.core.animate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.ui.theme.LogoApp
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import kotlin.math.roundToInt

/**
 * Couleurs et réglages du [BandeauEntete].
 *
 * Clair : `primary` plein et texte `onPrimary`, comme le veut le contrat de direction. Sombre :
 * `primaryContainer` / `onPrimaryContainer` — en sombre, `primary` est une teinte claire (ton 80)
 * qui, étalée sur tout le haut de l'écran, éblouit dans un entrepôt peu éclairé ; le conteneur
 * garde la couleur de marque, en profondeur, avec un texte clair (comme la maquette sombre).
 */
object BandeauDefaults {

    val conteneur: Color
        @Composable @ReadOnlyComposable get() = with(MaterialTheme.colorScheme) {
            if (estSchemaSombre()) primaryContainer else primary
        }

    val contenu: Color
        @Composable @ReadOnlyComposable get() = with(MaterialTheme.colorScheme) {
            if (estSchemaSombre()) onPrimaryContainer else onPrimary
        }

    /** Barre d'état comprise : le bandeau peint dessous et décale son contenu. */
    val windowInsets: WindowInsets
        @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    /** Tag de test du titre (assertions de navigation). */
    const val TAG_TITRE = "bandeau_titre"

    /** Opacité du texte secondaire, teinté du texte du bandeau plutôt que gris (≥ 4,5:1). */
    internal const val OPACITE_SECONDAIRE = 0.86f
}

@Composable
@ReadOnlyComposable
private fun estSchemaSombre(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * Le geste identitaire de l'app : bandeau d'en-tête plein dans la couleur de marque, du bord haut
 * de l'écran (barre d'état comprise) jusque sous le titre.
 *
 * À poser dans le `topBar` d'un `Scaffold`, qui en déduit la marge haute du contenu :
 *
 * ```
 * val repli = rememberRepliBandeau()
 * Scaffold(
 *     modifier = Modifier.nestedScroll(repli.nestedScrollConnection),
 *     topBar = {
 *         BandeauEntete(
 *             titre = "Inventaire", sousTitre = "Dépôt Central · Brouillon",
 *             onRetour = nav::popBackStack,
 *             chiffreCle = { ChiffreCle("47", "articles") },
 *             repli = repli,
 *         )
 *     },
 * ) { marges -> … }
 * ```
 *
 * @param titre titre de l'écran, annoncé comme en-tête par TalkBack.
 * @param sousTitre ligne de contexte (dépôt, statut, client…), sous le titre.
 * @param sousTitreLignes lignes au plus pour [sousTitre] (1 : une ligne, coupée par « … »).
 * @param onRetour affiche la flèche de retour ; `null` sur une destination principale.
 * @param actions icônes d'action à droite (`IconButton`, 48 dp) ; elles héritent de la couleur
 *   du bandeau par `LocalContentColor`.
 * @param logo affiche le logo de l'app à gauche du titre (Accueil), si [onRetour] est `null`.
 * @param chiffreCle le chiffre clé de l'écran en grand, sous le titre (en général [ChiffreCle]).
 * @param repli si fourni ([rememberRepliBandeau], branché en `nestedScroll`), la partie
 *   [chiffreCle] se replie quand la liste défile et revient en haut de liste ; le titre reste.
 */
@Composable
fun BandeauEntete(
    titre: String,
    sousTitre: String? = null,
    sousTitreLignes: Int = 2,
    onRetour: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    logo: Boolean = false,
    chiffreCle: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    repli: RepliBandeau? = null,
    windowInsets: WindowInsets = BandeauDefaults.windowInsets,
) {
    Surface(
        color = BandeauDefaults.conteneur,
        contentColor = BandeauDefaults.contenu,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.windowInsetsPadding(windowInsets)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(start = if (onRetour != null) 4.dp else 16.dp, end = 4.dp),
            ) {
                if (onRetour != null) {
                    IconButton(onClick = onRetour) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                    Spacer(Modifier.width(4.dp))
                } else if (logo) {
                    LogoApp(taille = 40.dp, description = null)
                    Spacer(Modifier.width(12.dp))
                }
                Column(
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                ) {
                    Text(
                        text = titre,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag(BandeauDefaults.TAG_TITRE),
                    )
                    if (!sousTitre.isNullOrBlank()) {
                        Text(
                            text = sousTitre,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalContentColor.current.copy(alpha = BandeauDefaults.OPACITE_SECONDAIRE),
                            maxLines = sousTitreLignes,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
            if (chiffreCle != null) {
                PartieRepliable(repli) {
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp)) {
                        chiffreCle()
                    }
                }
            }
        }
    }
}

/**
 * Le chiffre clé, replié de la hauteur dont la liste a défilé. La limite de repli est la hauteur
 * naturelle du contenu, mesurée ; le fondu suit la fraction repliée (lue au dessin seulement).
 */
@Composable
private fun PartieRepliable(repli: RepliBandeau?, contenu: @Composable () -> Unit) {
    Layout(
        content = contenu,
        modifier = Modifier
            .clipToBounds()
            .graphicsLayer { alpha = 1f - (repli?.fraction ?: 0f) },
    ) { mesurables, contraintes ->
        val place = mesurables.first().measure(contraintes.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        repli?.limite = -place.height.toFloat()
        val hauteur = (place.height + (repli?.decalage ?: 0f)).roundToInt().coerceIn(0, place.height)
        layout(contraintes.maxWidth, hauteur) { place.placeRelative(0, 0) }
    }
}

/**
 * État du repli du [BandeauEntete] (équivalent maison de `exitUntilCollapsedScrollBehavior`, dont
 * l'API est encore expérimentale) : le chiffre clé se replie quand le contenu défile vers le haut,
 * et ne revient que quand le contenu est revenu en haut. Lâché à mi-course, il finit sa course vers
 * l'état le plus proche (ressort critiquement amorti).
 *
 * À brancher sur le conteneur qui défile : `Modifier.nestedScroll(repli.nestedScrollConnection)`.
 */
@Stable
class RepliBandeau {

    /** Décalage maximal, négatif : moins la hauteur du chiffre clé (mesurée par le bandeau). */
    internal var limite: Float
        get() = limiteEtat
        set(valeur) {
            if (limiteEtat != valeur) {
                limiteEtat = valeur
                decalageEtat = decalageEtat.coerceIn(valeur, 0f)
            }
        }
    private var limiteEtat by mutableFloatStateOf(0f)

    private var decalageEtat by mutableFloatStateOf(0f)

    /** Décalage courant, entre [limite] et 0. */
    internal val decalage: Float get() = decalageEtat

    /** 0 déplié, 1 replié. */
    val fraction: Float get() = if (limiteEtat == 0f) 0f else decalageEtat / limiteEtat

    private fun deplacer(dy: Float): Float {
        val avant = decalageEtat
        decalageEtat = (avant + dy).coerceIn(limiteEtat, 0f)
        return decalageEtat - avant
    }

    val nestedScrollConnection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
            if (available.y < 0f) Offset(0f, deplacer(available.y)) else Offset.Zero

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
            if (available.y > 0f) Offset(0f, deplacer(available.y)) else Offset.Zero

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            val f = fraction
            if (f > 0f && f < 1f) {
                val cible = if (f < 0.5f) 0f else limiteEtat
                animate(decalageEtat, cible, animationSpec = MouvementStockCollect.ressort()) { valeur, _ ->
                    decalageEtat = valeur.coerceIn(limiteEtat, 0f)
                }
            }
            return Velocity.Zero
        }
    }
}

/** Un [RepliBandeau] pour l'écran courant. */
@Composable
fun rememberRepliBandeau(): RepliBandeau = remember { RepliBandeau() }

/**
 * Le chiffre clé d'un écran, pour le bandeau : grande valeur en chiffres tabulaires, libellé à
 * côté, lus d'un seul tenant par TalkBack (« 2 sessions à envoyer »).
 *
 * @param valeur déjà formatée (`FormatUtils.formatQuantite`, nombre entier…).
 * @param libelle ce que compte la valeur, au pluriel accordé par l'appelant.
 */
@Composable
fun ChiffreCle(valeur: String, libelle: String, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = valeur,
            style = MaterialTheme.typography.displaySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            modifier = Modifier.alignByBaseline(),
        )
        Text(
            text = libelle,
            style = MaterialTheme.typography.titleMedium,
            color = LocalContentColor.current.copy(alpha = BandeauDefaults.OPACITE_SECONDAIRE),
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@ApercusClairSombre
@Composable
private fun ApercuBandeauAccueil() {
    StockCollectTheme {
        BandeauEntete(
            titre = "StockCollect",
            sousTitre = "Dépôt Central Démo",
            logo = true,
            chiffreCle = { ChiffreCle("2", "sessions à envoyer") },
            windowInsets = WindowInsets(0),
        )
    }
}

@ApercusClairSombre
@Composable
private fun ApercuBandeauSaisie() {
    StockCollectTheme {
        BandeauEntete(
            titre = "Inventaire",
            sousTitre = "Dépôt Central Démo · Brouillon",
            onRetour = {},
            actions = {
                IconButton(onClick = {}) { Icon(Icons.Filled.MoreVert, contentDescription = "Plus d'actions") }
            },
            windowInsets = WindowInsets(0),
        )
    }
}
