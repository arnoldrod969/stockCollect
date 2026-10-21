package com.jdcosmetics.stockcollect.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.data.prefs.ModeTheme
import com.jdcosmetics.stockcollect.data.prefs.PreferencesApparence
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Couleurs d'un statut, prêtes pour Compose. Voir [TeinteStatut]. */
@Immutable
data class CouleurStatut(
    val conteneur: Color,
    val surConteneur: Color,
    val accent: Color,
    val surAccent: Color,
)

/**
 * Couleurs sémantiques des statuts de session et de synchro, clair ou sombre selon le thème.
 * Lues par `LocalCouleursStatut.current` (ou [StockCollectTheme.couleursStatut]).
 */
@Immutable
data class CouleursStatut(
    val brouillon: CouleurStatut,
    val cloturee: CouleurStatut,
    val exportee: CouleurStatut,
    /** Brouillon abandonné (TASK-31) : gris neutre, une trace sans action. */
    val abandonnee: CouleurStatut,
    /** Envoyée et acceptée par Nirgescom — colonne de synchro, distincte du statut de session. */
    val synchronisee: CouleurStatut,
    val erreur: CouleurStatut,
) {
    /** Couleur d'un `StatutSession` ; `null` pour un statut inconnu (au code appelant le neutre). */
    fun pourStatutSession(statut: String): CouleurStatut? = when (statut) {
        StatutSession.BROUILLON -> brouillon
        StatutSession.CLOTUREE -> cloturee
        StatutSession.EXPORTEE -> exportee
        StatutSession.ABANDONNEE -> abandonnee
        else -> null
    }

    companion object {
        fun depuis(palette: PaletteStatut): CouleursStatut {
            fun TeinteStatut.compose() =
                CouleurStatut(Color(conteneur), Color(surConteneur), Color(accent), Color(surAccent))
            return CouleursStatut(
                brouillon = palette.brouillon.compose(),
                cloturee = palette.cloturee.compose(),
                exportee = palette.exportee.compose(),
                abandonnee = palette.abandonnee.compose(),
                synchronisee = palette.synchronisee.compose(),
                erreur = palette.erreur.compose(),
            )
        }
    }
}

val LocalCouleursStatut = staticCompositionLocalOf {
    CouleursStatut.depuis(SchemaCouleurs.paletteStatut(sombre = false))
}

/** Apparence en vigueur (logo notamment), fournie par [StockCollectTheme]. */
val LocalApparence = staticCompositionLocalOf { Apparence.PAR_DEFAUT }

/** Accès groupé aux compléments du thème, à la manière de `MaterialTheme.colorScheme`. */
object StockCollectTheme {
    val couleursStatut: CouleursStatut
        @Composable get() = LocalCouleursStatut.current

    val apparence: Apparence
        @Composable get() = LocalApparence.current
}

/**
 * Point d'entrée Hilt pour lire [PreferencesApparence] depuis un composable, sans ViewModel :
 * le thème enveloppe tout, y compris des écrans qui n'en ont pas.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface PointEntreeApparence {
    fun preferencesApparence(): PreferencesApparence
}

/**
 * Thème de l'app, branché sur les préférences d'apparence : se recompose dès que l'utilisateur
 * change de mode, de couleur ou de logo. En aperçu Android Studio (`@Preview`, pas de Hilt), il
 * prend l'apparence par défaut.
 *
 * ```
 * setContent { StockCollectTheme { MonEcran() } }
 * ```
 */
@Composable
fun StockCollectTheme(content: @Composable () -> Unit) {
    StockCollectTheme(apparence = apparenceCourante(), content = content)
}

/**
 * Thème pour une [apparence] donnée (aperçus, tests). [sombre] se déduit du mode et du système,
 * mais peut être forcé.
 */
@Composable
fun StockCollectTheme(
    apparence: Apparence,
    sombre: Boolean = estSombre(apparence.mode),
    content: @Composable () -> Unit,
) {
    val schema = remember(apparence.couleurSource, sombre) {
        SchemaCouleurs.roles(apparence.couleurSource, sombre).versColorScheme(sombre)
    }
    val statut = remember(sombre) { CouleursStatut.depuis(SchemaCouleurs.paletteStatut(sombre)) }
    CompositionLocalProvider(
        LocalCouleursStatut provides statut,
        LocalApparence provides apparence,
    ) {
        MaterialTheme(
            colorScheme = schema,
            typography = TypographieStockCollect,
            shapes = FormesStockCollect,
            content = content,
        )
    }
}

@Composable
private fun estSombre(mode: ModeTheme): Boolean = when (mode) {
    ModeTheme.SYSTEME -> isSystemInDarkTheme()
    ModeTheme.CLAIR -> false
    ModeTheme.SOMBRE -> true
}

@Composable
private fun apparenceCourante(): Apparence {
    if (LocalInspectionMode.current) return Apparence.PAR_DEFAUT
    val contexte = LocalContext.current.applicationContext
    val preferences = remember(contexte) {
        EntryPointAccessors.fromApplication(contexte, PointEntreeApparence::class.java)
            .preferencesApparence()
    }
    val apparence by preferences.etat.collectAsStateWithLifecycle()
    return apparence
}

/** Tous les rôles sont fournis : aucune valeur par défaut de la bibliothèque ne se glisse. */
internal fun RolesCouleur.versColorScheme(sombre: Boolean): ColorScheme =
    if (sombre) versSchemaSombre(this) else versSchemaClair(this)

private fun versSchemaClair(r: RolesCouleur) = lightColorScheme(
    primary = Color(r.primary), onPrimary = Color(r.onPrimary),
    primaryContainer = Color(r.primaryContainer), onPrimaryContainer = Color(r.onPrimaryContainer),
    inversePrimary = Color(r.inversePrimary),
    secondary = Color(r.secondary), onSecondary = Color(r.onSecondary),
    secondaryContainer = Color(r.secondaryContainer), onSecondaryContainer = Color(r.onSecondaryContainer),
    tertiary = Color(r.tertiary), onTertiary = Color(r.onTertiary),
    tertiaryContainer = Color(r.tertiaryContainer), onTertiaryContainer = Color(r.onTertiaryContainer),
    background = Color(r.background), onBackground = Color(r.onBackground),
    surface = Color(r.surface), onSurface = Color(r.onSurface),
    surfaceVariant = Color(r.surfaceVariant), onSurfaceVariant = Color(r.onSurfaceVariant),
    surfaceTint = Color(r.surfaceTint),
    inverseSurface = Color(r.inverseSurface), inverseOnSurface = Color(r.inverseOnSurface),
    error = Color(r.error), onError = Color(r.onError),
    errorContainer = Color(r.errorContainer), onErrorContainer = Color(r.onErrorContainer),
    outline = Color(r.outline), outlineVariant = Color(r.outlineVariant),
    scrim = Color(r.scrim),
    surfaceBright = Color(r.surfaceBright), surfaceDim = Color(r.surfaceDim),
    surfaceContainer = Color(r.surfaceContainer),
    surfaceContainerHigh = Color(r.surfaceContainerHigh),
    surfaceContainerHighest = Color(r.surfaceContainerHighest),
    surfaceContainerLow = Color(r.surfaceContainerLow),
    surfaceContainerLowest = Color(r.surfaceContainerLowest),
)

private fun versSchemaSombre(r: RolesCouleur) = darkColorScheme(
    primary = Color(r.primary), onPrimary = Color(r.onPrimary),
    primaryContainer = Color(r.primaryContainer), onPrimaryContainer = Color(r.onPrimaryContainer),
    inversePrimary = Color(r.inversePrimary),
    secondary = Color(r.secondary), onSecondary = Color(r.onSecondary),
    secondaryContainer = Color(r.secondaryContainer), onSecondaryContainer = Color(r.onSecondaryContainer),
    tertiary = Color(r.tertiary), onTertiary = Color(r.onTertiary),
    tertiaryContainer = Color(r.tertiaryContainer), onTertiaryContainer = Color(r.onTertiaryContainer),
    background = Color(r.background), onBackground = Color(r.onBackground),
    surface = Color(r.surface), onSurface = Color(r.onSurface),
    surfaceVariant = Color(r.surfaceVariant), onSurfaceVariant = Color(r.onSurfaceVariant),
    surfaceTint = Color(r.surfaceTint),
    inverseSurface = Color(r.inverseSurface), inverseOnSurface = Color(r.inverseOnSurface),
    error = Color(r.error), onError = Color(r.onError),
    errorContainer = Color(r.errorContainer), onErrorContainer = Color(r.onErrorContainer),
    outline = Color(r.outline), outlineVariant = Color(r.outlineVariant),
    scrim = Color(r.scrim),
    surfaceBright = Color(r.surfaceBright), surfaceDim = Color(r.surfaceDim),
    surfaceContainer = Color(r.surfaceContainer),
    surfaceContainerHigh = Color(r.surfaceContainerHigh),
    surfaceContainerHighest = Color(r.surfaceContainerHighest),
    surfaceContainerLow = Color(r.surfaceContainerLow),
    surfaceContainerLowest = Color(r.surfaceContainerLowest),
)
