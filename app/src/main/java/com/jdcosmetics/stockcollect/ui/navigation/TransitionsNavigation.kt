package com.jdcosmetics.stockcollect.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect

/**
 * Transitions Material entre destinations :
 *
 * - entre deux destinations **principales** (barre de navigation) : *fade through* — l'ancienne
 *   s'efface vite, la nouvelle apparaît en léger agrandissement ;
 * - **en profondeur** (ouvrir un détail, revenir) : *shared axis X* — glissement de 30 dp dans le
 *   sens de la navigation, avec fondu ; au retour, le sens s'inverse. Le retour prédictif rejoue
 *   les transitions `pop*` sous le doigt.
 * - **animations supprimées** par le système : fondu court, aucun déplacement.
 *
 * Les glissements suivent un ressort critiquement amorti (interruptible) ; les fondus, des durées
 * Material courtes (90 ms de sortie, 210 ms d'entrée après elle).
 */
internal class TransitionsNavigation(private val reduites: Boolean, private val decalagePx: Int) {

    private fun AnimatedContentTransitionScope<NavBackStackEntry>.entrePrincipales(): Boolean =
        Routes.estPrincipale(initialState.destination.route) && Routes.estPrincipale(targetState.destination.route)

    val entree: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when {
            reduites -> fonduEntreeCourt()
            entrePrincipales() -> fadeThroughEntree()
            else -> axeXEntree(versAvant = true)
        }
    }

    val sortie: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when {
            reduites -> fonduSortieCourt()
            entrePrincipales() -> fadeThroughSortie()
            else -> axeXSortie(versAvant = true)
        }
    }

    val entreeRetour: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when {
            reduites -> fonduEntreeCourt()
            entrePrincipales() -> fadeThroughEntree()
            else -> axeXEntree(versAvant = false)
        }
    }

    val sortieRetour: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when {
            reduites -> fonduSortieCourt()
            entrePrincipales() -> fadeThroughSortie()
            else -> axeXSortie(versAvant = false)
        }
    }

    private fun fonduEntreeCourt() = fadeIn(tween(MouvementStockCollect.FONDU_COURT_MS))
    private fun fonduSortieCourt() = fadeOut(tween(MouvementStockCollect.FONDU_COURT_MS))

    private fun fadeThroughEntree(): EnterTransition =
        fadeIn(tween(DUREE_ENTREE_MS, delayMillis = DUREE_SORTIE_MS, easing = LinearOutSlowInEasing)) +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(DUREE_ENTREE_MS, delayMillis = DUREE_SORTIE_MS, easing = FastOutSlowInEasing),
            )

    private fun fadeThroughSortie(): ExitTransition =
        fadeOut(tween(DUREE_SORTIE_MS, easing = FastOutSlowInEasing))

    private fun axeXEntree(versAvant: Boolean): EnterTransition =
        slideInHorizontally(MouvementStockCollect.ressort<IntOffset>()) { if (versAvant) decalagePx else -decalagePx } +
            fadeIn(tween(DUREE_ENTREE_MS, delayMillis = DUREE_SORTIE_MS, easing = LinearOutSlowInEasing))

    private fun axeXSortie(versAvant: Boolean): ExitTransition =
        slideOutHorizontally(MouvementStockCollect.ressort<IntOffset>()) { if (versAvant) -decalagePx else decalagePx } +
            fadeOut(tween(DUREE_SORTIE_MS, easing = FastOutSlowInEasing))

    private companion object {
        const val DUREE_SORTIE_MS = 90
        const val DUREE_ENTREE_MS = 210
    }
}
