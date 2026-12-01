package com.jdcosmetics.stockcollect.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument

/**
 * Aides de navigation partagées par les quatre graphes. Les routes elles-mêmes sont dans
 * [Routes] ; ici, ce qui touche au `NavController`.
 */

/**
 * Ouvre une destination principale comme le fait la barre de navigation : une seule copie de
 * chaque onglet, état de l'onglet quitté sauvegardé et restauré au retour.
 */
fun NavHostController.naviguerVersPrincipale(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Ouvre l'onglet Sessions filtré sur « À envoyer » : même navigation que la barre, puis la
 * demande est posée dans l'état de l'entrée ([Routes.CLE_SESSIONS_A_ENVOYER]), que l'onglet lit.
 */
fun NavHostController.naviguerVersSessionsAEnvoyer() {
    naviguerVersPrincipale(Routes.SESSIONS)
    runCatching { getBackStackEntry(Routes.SESSIONS) }.getOrNull()
        ?.savedStateHandle
        ?.set(Routes.CLE_SESSIONS_A_ENVOYER, true)
}

/** Revient à l'Accueil en vidant la pile (fin de clôture, session abandonnée…). */
fun NavHostController.revenirAccueil() {
    if (!popBackStack(Routes.ACCUEIL, inclusive = false)) {
        navigate(Routes.ACCUEIL) { launchSingleTop = true }
    }
}

/**
 * Retour « haut » depuis [entree], **une seule fois** : un double appui pendant la transition
 * dépilerait sinon deux écrans. Ignoré si [entree] n'est plus l'écran au premier plan.
 *
 * ```
 * composable(Routes.DETAIL) { entree -> EcranDetail(onRetour = { nav.retourDepuis(entree) }) }
 * ```
 */
fun NavHostController.retourDepuis(entree: NavBackStackEntry) {
    if (entree.lifecycle.currentState == Lifecycle.State.RESUMED) navigateUp()
}

/** `idSession` d'une entrée [Routes.SAISIE], [Routes.FIN_SESSION] ou [Routes.DETAIL]. */
val NavBackStackEntry.idSession: Long
    get() = arguments?.getLong(Routes.ARG_ID_SESSION) ?: 0L

/** `codeBarre` d'une entrée [Routes.ARTICLE], `null` s'il est absent. */
val NavBackStackEntry.codeBarre: String?
    get() = arguments?.getString(Routes.ARG_CODE_BARRE)

/** `codeProduit` d'une entrée [Routes.ARTICLE], `null` s'il est absent. */
val NavBackStackEntry.codeProduit: String?
    get() = arguments?.getString(Routes.ARG_CODE_PRODUIT)

/** Déclaration de l'argument `idSession` (Long, obligatoire). */
internal val argumentIdSession = listOf(navArgument(Routes.ARG_ID_SESSION) { type = NavType.LongType })

/** Déclaration des deux arguments facultatifs de [Routes.ARTICLE]. */
internal val argumentsArticle = listOf(
    navArgument(Routes.ARG_CODE_BARRE) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
    navArgument(Routes.ARG_CODE_PRODUIT) {
        type = NavType.StringType
        nullable = true
        defaultValue = null
    },
)

/**
 * L'entrée du graphe [Routes.GRAPHE_SESSION], propriétaire du `SaisieViewModel` partagé entre
 * Nouvelle session, Saisie et Fin de session :
 *
 * ```
 * composable(Routes.SAISIE, arguments = argumentIdSession) { entree ->
 *     val vm: SaisieViewModel = hiltViewModel(entreeGrapheSession(nav, entree))
 * }
 * ```
 */
@Composable
fun entreeGrapheSession(nav: NavHostController, entree: NavBackStackEntry): NavBackStackEntry =
    remember(entree) { nav.getBackStackEntry(Routes.GRAPHE_SESSION) }
