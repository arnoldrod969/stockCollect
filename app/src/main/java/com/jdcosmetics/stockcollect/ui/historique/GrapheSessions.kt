package com.jdcosmetics.stockcollect.ui.historique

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
 */
fun NavGraphBuilder.grapheSessions(nav: NavHostController) {
    composable(Routes.SESSIONS) {
        EcranSessions(
            onOuvrirSession = { id -> nav.navigate(Routes.detail(id)) },
        )
    }
    composable(Routes.DETAIL, arguments = argumentIdSession) { entree ->
        EcranDetail(
            idSession = entree.idSession,
            onRetour = { nav.retourDepuis(entree) },
        )
    }
}
