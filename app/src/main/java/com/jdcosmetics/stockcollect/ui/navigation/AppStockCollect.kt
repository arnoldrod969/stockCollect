package com.jdcosmetics.stockcollect.ui.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jdcosmetics.stockcollect.ui.accueil.grapheAccueil
import com.jdcosmetics.stockcollect.ui.composants.BandeauDefaults
import com.jdcosmetics.stockcollect.ui.composants.LocalAnimationsReduites
import com.jdcosmetics.stockcollect.ui.composants.LocalScansMaterielsActifs
import com.jdcosmetics.stockcollect.ui.composants.lireAnimationsReduites
import com.jdcosmetics.stockcollect.domain.service.EtapeConnexion
import com.jdcosmetics.stockcollect.ui.connexion.ConnexionOdooViewModel
import com.jdcosmetics.stockcollect.ui.connexion.PorteConnexionOdoo
import com.jdcosmetics.stockcollect.ui.historique.grapheSessions
import com.jdcosmetics.stockcollect.ui.parametres.grapheReglagesEtStock
import com.jdcosmetics.stockcollect.ui.session.grapheSession

/** Une destination de la barre / du rail de navigation. */
internal data class DestinationPrincipale(
    val route: String,
    val libelle: String,
    val iconeChoisie: ImageVector,
    val icone: ImageVector,
)

/**
 * Les quatre onglets, dans l'ordre de [Routes.PRINCIPALES]. En mode Odoo, l'onglet Stock (le stock
 * Nirgescom, en copie et en ligne) disparaît : voir [destinationsPrincipales].
 */
internal val DESTINATIONS_PRINCIPALES = listOf(
    DestinationPrincipale(Routes.ACCUEIL, "Accueil", Icons.Filled.Home, Icons.Outlined.Home),
    DestinationPrincipale(Routes.SESSIONS, "Sessions", Icons.Filled.DateRange, Icons.Outlined.DateRange),
    DestinationPrincipale(Routes.STOCK, "Stock", Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List),
    DestinationPrincipale(Routes.REGLAGES, "Réglages", Icons.Filled.Settings, Icons.Outlined.Settings),
)

/** Les onglets affichés : sans Stock en mode Odoo (TASK-33.3), le code Nirgescom reste. */
internal fun destinationsPrincipales(modeOdoo: Boolean): List<DestinationPrincipale> =
    if (modeOdoo) DESTINATIONS_PRINCIPALES.filter { it.route != Routes.STOCK } else DESTINATIONS_PRINCIPALES

/** Tag de test d'un onglet : `nav_accueil`, `nav_sessions`… */
fun tagOngletNavigation(route: String): String = "nav_$route"

/** Largeur à partir de laquelle la barre du bas devient un rail latéral (tablette, paysage). */
private const val LARGEUR_RAIL_DP = 600

/**
 * Racine de l'interface (TASK-25) : `NavHost` + navigation adaptative, sans `Scaffold` (chaque
 * écran a le sien, avec son [BandeauEntete][com.jdcosmetics.stockcollect.ui.composants.BandeauEntete]).
 *
 * - Barre de navigation en bas sous 600 dp de large, rail à gauche au-delà ; affichée seulement
 *   sur les quatre destinations principales, jamais en profondeur.
 * - Les marges système consommées par la barre ou le rail sont retirées de celles que voient les
 *   écrans : un `Scaffold` d'écran n'ajoute pas une deuxième marge basse au-dessus de la barre.
 * - Fournit [LocalAnimationsReduites] (relu à chaque retour au premier plan) et règle les icônes
 *   des barres système sur la teinte du bandeau.
 *
 * En mode Odoo, la [PorteConnexionOdoo] couvre le tout tant que la tablette n'est pas connectée
 * avec un emplacement choisi (TASK-33.2). La navigation dessous ne reçoit alors ni toucher, ni
 * focus clavier, ni scan de douchette ([LocalScansMaterielsActifs]).
 *
 * Le `NavHost` n'appelle que quatre fonctions, chacune dans son propre fichier : [grapheAccueil],
 * [grapheSession], [grapheSessions], [grapheReglagesEtStock].
 */
@Composable
fun AppStockCollect(
    modifier: Modifier = Modifier,
    nav: NavHostController = rememberNavController(),
) {
    val contexte = LocalContext.current
    var reduites by remember { mutableStateOf(lireAnimationsReduites(contexte)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { reduites = lireAnimationsReduites(contexte) }

    IconesBarresSysteme()

    val porte: ConnexionOdooViewModel = hiltViewModel()
    val etape by porte.etape.collectAsStateWithLifecycle()
    val porteAffichee = etape != EtapeConnexion.PRETE
    val modeOdoo by porte.modeOdoo.collectAsStateWithLifecycle()
    val onglets = remember(modeOdoo) { destinationsPrincipales(modeOdoo) }

    val entree by nav.currentBackStackEntryAsState()
    val destination = entree?.destination
    val afficherNavigation = destination == null || Routes.estPrincipale(destination.route)
    val rail = LocalConfiguration.current.screenWidthDp >= LARGEUR_RAIL_DP
    val decalage = with(LocalDensity.current) { 30.dp.roundToPx() }
    val transitions = remember(reduites, decalage) { TransitionsNavigation(reduites, decalage) }

    val margesConsommees = when {
        !afficherNavigation -> WindowInsets(0)
        rail -> WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Start)
        else -> WindowInsets.navigationBars
    }

    CompositionLocalProvider(
        LocalAnimationsReduites provides reduites,
        LocalScansMaterielsActifs provides !porteAffichee,
    ) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxSize()) {
            Box {
                Row(
                    Modifier
                        .fillMaxSize()
                        .sousLaPorte(porteAffichee),
                ) {
                    if (rail && afficherNavigation) {
                        // La bande sous la barre d'état, au-dessus du rail, prend la couleur du
                        // bandeau des écrans : le haut de l'écran reste d'une seule teinte (et
                        // l'heure, à gauche, lisible). Le rail ne pose donc plus lui-même la marge
                        // haute ; il garde celles du début (encoche, barre à gauche) et du bas.
                        RailNavigation(onglets, destination, nav)
                    }
                    Column(Modifier.weight(1f)) {
                        NavHost(
                            navController = nav,
                            startDestination = Routes.ACCUEIL,
                            enterTransition = transitions.entree,
                            exitTransition = transitions.sortie,
                            popEnterTransition = transitions.entreeRetour,
                            popExitTransition = transitions.sortieRetour,
                            modifier = Modifier
                                .weight(1f)
                                .consumeWindowInsets(margesConsommees),
                        ) {
                            grapheAccueil(nav)
                            grapheSession(nav)
                            grapheSessions(nav)
                            grapheReglagesEtStock(nav)
                        }
                        if (!rail && afficherNavigation) {
                            NavigationBar {
                                onglets.forEach { d ->
                                    val choisie = destination.estDans(d.route)
                                    NavigationBarItem(
                                        selected = choisie,
                                        onClick = { nav.naviguerVersPrincipale(d.route) },
                                        icon = { Icon(if (choisie) d.iconeChoisie else d.icone, contentDescription = null) },
                                        label = { Text(d.libelle) },
                                        modifier = Modifier.testTag(tagOngletNavigation(d.route)),
                                    )
                                }
                            }
                        }
                    }
                }
                // Mode Odoo : connexion et choix de l'emplacement par-dessus la navigation (TASK-33.2).
                PorteConnexionOdoo(porte)
            }
        }
    }
}

/** Rail de navigation (tablette), coiffé de la bande de barre d'état teintée comme le bandeau. */
@Composable
private fun RailNavigation(
    onglets: List<DestinationPrincipale>,
    destination: NavDestination?,
    nav: NavHostController,
) {
    Column(
        Modifier
            .fillMaxHeight()
            .width(IntrinsicSize.Max),
    ) {
        Spacer(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(BandeauDefaults.conteneur),
        )
        NavigationRail(
            windowInsets = WindowInsets.systemBars
                .union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Start + WindowInsetsSides.Bottom),
            modifier = Modifier.weight(1f),
        ) {
            Spacer(Modifier.height(8.dp))
            onglets.forEach { d ->
                val choisie = destination.estDans(d.route)
                NavigationRailItem(
                    selected = choisie,
                    onClick = { nav.naviguerVersPrincipale(d.route) },
                    icon = { Icon(if (choisie) d.iconeChoisie else d.icone, contentDescription = null) },
                    label = { Text(d.libelle) },
                    modifier = Modifier.testTag(tagOngletNavigation(d.route)),
                )
            }
        }
    }
}

/**
 * La navigation recouverte par la porte de connexion : la porte arrête déjà les touchers, ceci
 * en écarte aussi le focus clavier (une douchette tape Entrée, qui cliquerait un bouton caché)
 * et TalkBack.
 */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.sousLaPorte(couverte: Boolean): Modifier =
    focusProperties { if (couverte) enter = { FocusRequester.Cancel } }
        .focusGroup()
        .then(if (couverte) Modifier.clearAndSetSemantics {} else Modifier)

private fun NavDestination?.estDans(route: String): Boolean =
    this?.hierarchy?.any { it.route == route } == true

/**
 * Icônes de la barre d'état claires ou sombres selon la teinte du bandeau qui passe dessous
 * (et non selon le mode sombre, que `enableEdgeToEdge` suit par défaut) ; celles de la barre de
 * navigation selon le fond.
 */
@Composable
private fun IconesBarresSysteme() {
    val vue = LocalView.current
    if (vue.isInEditMode) return
    val statutClair = BandeauDefaults.conteneur.luminance() > 0.5f
    val navigationClaire = MaterialTheme.colorScheme.background.luminance() > 0.5f
    SideEffect {
        val fenetre = vue.context.trouverActivite()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(fenetre, vue).apply {
            isAppearanceLightStatusBars = statutClair
            isAppearanceLightNavigationBars = navigationClaire
        }
    }
}

private tailrec fun Context.trouverActivite(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.trouverActivite()
    else -> null
}
