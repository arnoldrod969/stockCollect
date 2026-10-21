package com.jdcosmetics.stockcollect.ui.accueil

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import com.jdcosmetics.stockcollect.ui.navigation.argumentsArticle
import com.jdcosmetics.stockcollect.ui.navigation.naviguerVersSessionsAEnvoyer
import com.jdcosmetics.stockcollect.ui.navigation.retourDepuis

/**
 * Graphe de l'Accueil (lot « accueil ») : [Routes.ACCUEIL] et la fiche article consultée hors
 * session, [Routes.ARTICLE]. Appelé une fois par `AppStockCollect` ; le lot qui possède ce fichier
 * en possède aussi les écrans, sous `ui/accueil/`.
 *
 * Les arguments de [Routes.ARTICLE] (`codeBarre`, `codeProduit`) sont lus par `ArticleViewModel`
 * dans son `SavedStateHandle`, que `hiltViewModel()` remplit depuis l'entrée de navigation.
 */
fun NavGraphBuilder.grapheAccueil(nav: NavHostController) {
    composable(Routes.ACCUEIL) {
        EcranAccueil(
            onNouvelleSession = { nav.navigate(Routes.NOUVELLE_SESSION) },
            onReprendreSession = { id -> nav.navigate(Routes.saisie(id)) },
            onConsulterArticle = { nav.navigate(Routes.article()) },
            onImporter = { nav.navigate(Routes.IMPORT) },
            onReglerConnexion = { nav.navigate(Routes.CONNEXION) },
            onVoirAEnvoyer = { nav.naviguerVersSessionsAEnvoyer() },
        )
    }
    composable(Routes.ARTICLE, arguments = argumentsArticle) { entree ->
        EcranArticle(onRetour = { nav.retourDepuis(entree) })
    }
}
