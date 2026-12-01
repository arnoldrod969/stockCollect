package com.jdcosmetics.stockcollect.ui.composants

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Mouvement de l'app (contrat de direction) :
 *
 * - par défaut, **ressort critiquement amorti** (`dampingRatio = 1`, raideur moyenne) : arrive
 *   vite, sans rebond, et reste interruptible — un ressort repart de la vitesse courante quand la
 *   cible change, là où un `tween` repartirait de zéro ;
 * - léger rebond **seulement** pour une feuille lancée au geste ([ressortFeuille]) ;
 * - réglage système « Supprimer les animations » ([LocalAnimationsReduites]) : coupe nette
 *   ([ressortOuCoupe]) ou fondu court, jamais de déplacement.
 */
object MouvementStockCollect {

    /** Ressort par défaut, pour tout ce qui bouge ou change de taille. */
    fun <T> ressort(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)

    /** Ressort à peine rebondissant, réservé aux feuilles lâchées au geste. */
    fun <T> ressortFeuille(): SpringSpec<T> =
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

    /** [ressort], ou coupe nette quand l'utilisateur a supprimé les animations. */
    fun <T> ressortOuCoupe(reduites: Boolean): FiniteAnimationSpec<T> =
        if (reduites) snap() else ressort()

    /** Durée d'un fondu de remplacement quand les animations sont supprimées (ms). */
    const val FONDU_COURT_MS = 120
}

/**
 * Vrai quand l'utilisateur a choisi « Supprimer les animations » (échelle de durée des
 * animations à 0). Fourni par `AppStockCollect`, relu à chaque retour au premier plan.
 */
val LocalAnimationsReduites = staticCompositionLocalOf { false }

/** Raccourci de lecture de [LocalAnimationsReduites]. */
val animationsReduites: Boolean
    @Composable @ReadOnlyComposable get() = LocalAnimationsReduites.current

/** Lit le réglage système ; une valeur illisible vaut « animations normales ». */
fun lireAnimationsReduites(context: Context): Boolean =
    runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }.getOrDefault(false)
