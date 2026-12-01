package com.jdcosmetics.stockcollect.ui.session

import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.jdcosmetics.stockcollect.ui.export.ExportViewModel
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import com.jdcosmetics.stockcollect.ui.navigation.argumentIdSession
import com.jdcosmetics.stockcollect.ui.navigation.entreeGrapheSession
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
 * pas), et Fin de session revient à l'Accueil. Un brouillon abandonné depuis la Saisie (TASK-31)
 * revient aussi à l'Accueil, ce qui libère le ViewModel du graphe.
 */
fun NavGraphBuilder.grapheSession(nav: NavHostController) {
    navigation(startDestination = Routes.NOUVELLE_SESSION, route = Routes.GRAPHE_SESSION) {
        composable(Routes.NOUVELLE_SESSION) { entree ->
            val vm: SaisieViewModel = hiltViewModel(entreeGrapheSession(nav, entree))
            EcranNouvelleSession(
                vm = vm,
                onRetour = { nav.retourDepuis(entree) },
                onSessionCreee = { id ->
                    nav.navigate(Routes.saisie(id)) {
                        popUpTo(Routes.NOUVELLE_SESSION) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.SAISIE, arguments = argumentIdSession) { entree ->
            val vm: SaisieViewModel = hiltViewModel(entreeGrapheSession(nav, entree))
            EcranSaisie(
                vm = vm,
                idSession = entree.idSession,
                onRetour = { nav.retourDepuis(entree) },
                onCloturee = { id ->
                    nav.navigate(Routes.finSession(id)) {
                        popUpTo(Routes.SAISIE) { inclusive = true }
                    }
                },
                onAbandonnee = { nav.revenirAccueil() },
                onFermeeDansOdoo = { id ->
                    nav.navigate(Routes.detail(id)) {
                        popUpTo(Routes.SAISIE) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.FIN_SESSION, arguments = argumentIdSession) { entree ->
            val vmFin: FinSessionViewModel = hiltViewModel()
            val vmExport: ExportViewModel = hiltViewModel()
            EcranFinSession(
                vmFin = vmFin,
                vmExport = vmExport,
                idSession = entree.idSession,
                onTerminer = { nav.revenirAccueil() },
            )
        }
    }
}
