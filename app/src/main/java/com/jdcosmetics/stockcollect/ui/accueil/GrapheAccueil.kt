package com.jdcosmetics.stockcollect.ui.accueil

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import com.jdcosmetics.stockcollect.ui.navigation.argumentsArticle
import com.jdcosmetics.stockcollect.ui.navigation.codeBarre
import com.jdcosmetics.stockcollect.ui.navigation.codeProduit
import com.jdcosmetics.stockcollect.ui.navigation.retourDepuis

/**
 * Graphe de l'Accueil (lot « accueil ») : [Routes.ACCUEIL] et la fiche article consultée hors
 * session, [Routes.ARTICLE]. Appelé une fois par `AppStockCollect` ; le lot qui possède ce fichier
 * en possède aussi les écrans, sous `ui/accueil/`.
 */
fun NavGraphBuilder.grapheAccueil(nav: NavHostController) {
    composable(Routes.ACCUEIL) {
        EcranAccueil(
            onNouvelleSession = { nav.navigate(Routes.NOUVELLE_SESSION) },
            onReprendreSession = { id -> nav.navigate(Routes.saisie(id)) },
            onConsulterArticle = { nav.navigate(Routes.article()) },
        )
    }
    composable(Routes.ARTICLE, arguments = argumentsArticle) { entree ->
        EcranArticle(
            codeBarre = entree.codeBarre,
            codeProduit = entree.codeProduit,
            onRetour = { nav.retourDepuis(entree) },
        )
    }
}
