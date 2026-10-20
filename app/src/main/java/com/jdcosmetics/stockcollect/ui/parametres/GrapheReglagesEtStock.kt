package com.jdcosmetics.stockcollect.ui.parametres

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.jdcosmetics.stockcollect.ui.import_catalogue.EcranImport
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import com.jdcosmetics.stockcollect.ui.navigation.retourDepuis
import com.jdcosmetics.stockcollect.ui.stock.EcranStock

/**
 * Graphe des réglages et du stock (lot « réglages et stock ») : onglets [Routes.STOCK] et
 * [Routes.REGLAGES], puis [Routes.IMPORT], [Routes.CONNEXION] et [Routes.APPARENCE]. Écrans sous
 * `ui/stock/`, `ui/import_catalogue/` et `ui/parametres/`.
 */
fun NavGraphBuilder.grapheReglagesEtStock(nav: NavHostController) {
    composable(Routes.STOCK) {
        EcranStock(
            onOuvrirArticle = { code -> nav.navigate(Routes.article(codeProduit = code)) },
        )
    }
    composable(Routes.REGLAGES) {
        EcranReglages(
            onImport = { nav.navigate(Routes.IMPORT) },
            onConnexion = { nav.navigate(Routes.CONNEXION) },
            onApparence = { nav.navigate(Routes.APPARENCE) },
        )
    }
    composable(Routes.IMPORT) { entree ->
        EcranImport(onRetour = { nav.retourDepuis(entree) })
    }
    composable(Routes.CONNEXION) { entree ->
        EcranConnexion(onRetour = { nav.retourDepuis(entree) })
    }
    composable(Routes.APPARENCE) { entree ->
        EcranApparence(onRetour = { nav.retourDepuis(entree) })
    }
}
