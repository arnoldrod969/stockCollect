package com.jdcosmetics.stockcollect.ui.session

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import com.jdcosmetics.stockcollect.ui.navigation.argumentIdSession
import com.jdcosmetics.stockcollect.ui.navigation.idSession
import com.jdcosmetics.stockcollect.ui.navigation.retourDepuis
import com.jdcosmetics.stockcollect.ui.navigation.revenirAccueil

/**
 * Graphe de la session en cours (lot « session ») : graphe imbriqué [Routes.GRAPHE_SESSION] qui
 * regroupe [Routes.NOUVELLE_SESSION], [Routes.SAISIE] et [Routes.FIN_SESSION]. Le `SaisieViewModel`
 * partagé appartient à l'entrée du graphe :
 *
 * ```
 * val vm: SaisieViewModel = hiltViewModel(entreeGrapheSession(nav, entree))
 * ```
 *
 * Piles voulues : Nouvelle session est remplacée par Saisie (le retour de Saisie mène à l'écran
 * d'où l'on venait), Saisie est remplacée par Fin de session (une session clôturée ne se rouvre
 * pas), et Fin de session revient à l'Accueil.
 */
fun NavGraphBuilder.grapheSession(nav: NavHostController) {
    navigation(startDestination = Routes.NOUVELLE_SESSION, route = Routes.GRAPHE_SESSION) {
        composable(Routes.NOUVELLE_SESSION) { entree ->
            EcranNouvelleSession(
                onRetour = { nav.retourDepuis(entree) },
                onSessionCreee = { id ->
                    nav.navigate(Routes.saisie(id)) {
                        popUpTo(Routes.NOUVELLE_SESSION) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.SAISIE, arguments = argumentIdSession) { entree ->
            EcranSaisie(
                idSession = entree.idSession,
                onRetour = { nav.retourDepuis(entree) },
                onCloturee = { id ->
                    nav.navigate(Routes.finSession(id)) {
                        popUpTo(Routes.SAISIE) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.FIN_SESSION, arguments = argumentIdSession) { entree ->
            EcranFinSession(
                idSession = entree.idSession,
                onTerminer = { nav.revenirAccueil() },
            )
        }
    }
}
