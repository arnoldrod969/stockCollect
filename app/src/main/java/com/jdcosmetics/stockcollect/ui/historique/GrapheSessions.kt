package com.jdcosmetics.stockcollect.ui.historique

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.jdcosmetics.stockcollect.ui.detail.EcranDetail
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import com.jdcosmetics.stockcollect.ui.navigation.argumentIdSession
import com.jdcosmetics.stockcollect.ui.navigation.idSession
import com.jdcosmetics.stockcollect.ui.navigation.retourDepuis

/**
 * Graphe de l'historique (lot « sessions ») : [Routes.SESSIONS] (onglet) et [Routes.DETAIL].
 * Écrans sous `ui/historique/` et `ui/detail/`.
 *
 * C'est ici que se décide où mène une session touchée : un brouillon se reprend dans la Saisie
 * (graphe de la session en cours), une session clôturée ou exportée s'ouvre dans le Détail
 * ([PresentationSessions.routeOuverture]). L'ancien écran Export n'a plus de route : le Détail
 * exporte directement par le dialogue d'enregistrement du système.
 */
fun NavGraphBuilder.grapheSessions(nav: NavHostController) {
    composable(Routes.SESSIONS) { entree ->
        // Demande de l'Accueil (« et N autres ») : ouvrir sur le filtre « À envoyer ».
        val aEnvoyerDemande by entree.savedStateHandle
            .getStateFlow(Routes.CLE_SESSIONS_A_ENVOYER, false)
            .collectAsState()
        EcranSessions(
            filtreAEnvoyerDemande = aEnvoyerDemande,
            onFiltreDemandeApplique = { entree.savedStateHandle[Routes.CLE_SESSIONS_A_ENVOYER] = false },
            onOuvrirSession = { session ->
                // Double appui pendant la transition : la seconde ouverture serait empilée.
                if (entree.estAuPremierPlan()) nav.navigate(PresentationSessions.routeOuverture(session))
            },
            onNouvelleSession = { if (entree.estAuPremierPlan()) nav.navigate(Routes.NOUVELLE_SESSION) },
            onReprendreSaisie = { id -> if (entree.estAuPremierPlan()) nav.navigate(Routes.saisie(id)) },
        )
    }
    composable(Routes.DETAIL, arguments = argumentIdSession) { entree ->
        EcranDetail(
            idSession = entree.idSession,
            onRetour = { nav.retourDepuis(entree) },
            // Route périmée vers un brouillon : la Saisie remplace le Détail, le retour ramène à
            // la liste et non à cet écran vide.
            onReprendreSaisie = { id ->
                if (entree.estAuPremierPlan()) {
                    nav.navigate(Routes.saisie(id)) { popUpTo(Routes.DETAIL) { inclusive = true } }
                }
            },
        )
    }
}

private fun NavBackStackEntry.estAuPremierPlan(): Boolean = lifecycle.currentState == Lifecycle.State.RESUMED
