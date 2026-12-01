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
 *
 * Connexion s'ouvre aussi depuis Stock et Import (connexion non réglée) : `launchSingleTop`
 * évite d'empiler deux fois le même écran.
 */
fun NavGraphBuilder.grapheReglagesEtStock(nav: NavHostController) {
    val ouvrirConnexion = { nav.navigate(Routes.CONNEXION) { launchSingleTop = true } }
    composable(Routes.STOCK) {
        EcranStock(
            onOuvrirArticle = { code -> nav.navigate(Routes.article(codeProduit = code)) },
            onConnexion = ouvrirConnexion,
        )
    }
    composable(Routes.REGLAGES) {
        EcranReglages(
            onImport = { nav.navigate(Routes.IMPORT) { launchSingleTop = true } },
            onConnexion = ouvrirConnexion,
            onApparence = { nav.navigate(Routes.APPARENCE) { launchSingleTop = true } },
        )
    }
    composable(Routes.IMPORT) { entree ->
        EcranImport(
            onRetour = { nav.retourDepuis(entree) },
            onConnexion = ouvrirConnexion,
        )
    }
    composable(Routes.CONNEXION) { entree ->
        EcranConnexion(onRetour = { nav.retourDepuis(entree) })
    }
    composable(Routes.APPARENCE) { entree ->
        EcranApparence(onRetour = { nav.retourDepuis(entree) })
    }
}
