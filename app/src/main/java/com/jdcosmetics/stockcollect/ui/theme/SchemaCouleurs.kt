package com.jdcosmetics.stockcollect.ui.theme

import android.annotation.SuppressLint
import com.google.android.material.color.utilities.DynamicColor
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.TonalPalette
import com.google.android.material.color.utilities.Variant
import kotlin.math.max

/**
 * Tous les rôles d'un `ColorScheme` Material 3, en `Int` ARGB, pour que leur calcul reste testable
 * en JVM (`SchemaCouleursTest`) sans Compose ni Android.
 */
data class RolesCouleur(
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val inversePrimary: Int,
    val secondary: Int,
    val onSecondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiary: Int,
    val onTertiary: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val background: Int,
    val onBackground: Int,
    val surface: Int,
    val onSurface: Int,
    val surfaceVariant: Int,
    val onSurfaceVariant: Int,
    val surfaceTint: Int,
    val inverseSurface: Int,
    val inverseOnSurface: Int,
    val error: Int,
    val onError: Int,
    val errorContainer: Int,
    val onErrorContainer: Int,
    val outline: Int,
    val outlineVariant: Int,
    val scrim: Int,
    val surfaceBright: Int,
    val surfaceDim: Int,
    val surfaceContainer: Int,
    val surfaceContainerHigh: Int,
    val surfaceContainerHighest: Int,
    val surfaceContainerLow: Int,
    val surfaceContainerLowest: Int,
)

/** Couple fond / texte d'un statut, plus une variante pleine (pastille pleine, icône). */
data class TeinteStatut(
    val conteneur: Int,
    val surConteneur: Int,
    val accent: Int,
    val surAccent: Int,
)

/** Couleurs sémantiques des statuts, indépendantes de la couleur source choisie. */
data class PaletteStatut(
    val brouillon: TeinteStatut,
    val cloturee: TeinteStatut,
    val exportee: TeinteStatut,
    val synchronisee: TeinteStatut,
    val erreur: TeinteStatut,
    val abandonnee: TeinteStatut,
) {
    val toutes: List<TeinteStatut> get() = listOf(brouillon, cloturee, exportee, synchronisee, erreur, abandonnee)
}

/**
 * Génération des couleurs du thème à partir d'une couleur source.
 *
 * **Pourquoi les utilitaires de `com.google.android.material`** : c'est l'implémentation de
 * référence de Material Color Utilities (espace HCT, contraintes de contraste entre rôles), déjà
 * embarquée par la dépendance `material` 1.12 des écrans actuels — zéro dépendance de plus, et les
 * mêmes couleurs que celles que Material You calcule. Elle est marquée `@RestrictTo(LIBRARY_GROUP)`
 * (API non garantie hors de la bibliothèque) : l'avertissement `RestrictedApi` est donc levé
 * **ici seulement**, dans cet objet, qui est le seul à y toucher. Si une mise à jour de `material`
 * cassait ces appels, c'est ce fichier seul qu'il faudrait réécrire (repli : la bibliothèque
 * `com.materialkolor`, qui en est le portage Kotlin).
 *
 * **Quelle variante de schéma.** Aucune des variantes prêtes à l'emploi ne convient telle quelle :
 * - `SchemeTonalSpot` (le défaut d'Android) plafonne la chroma du primaire à 36 : le bleu JD
 *   (chroma 48) sort délavé en `#3B608F` ;
 * - `SchemeFidelity` / `SchemeContent` gardent la chroma mais posent la source en *conteneur* et
 *   assombrissent le primaire pour l'en écarter (`#004A88`), avec des conteneurs foncés ;
 * - `SchemeVibrant` sature tout au maximum : une couleur volontairement sourde (Ardoise) virerait
 *   au bleu vif.
 *
 * On construit donc le schéma TonalSpot (tons standard : primaire 40 / 80, conteneurs 90 / 30)
 * sur des palettes **à la chroma de la source**, comme Fidelity : le primaire clair du bleu JD
 * ressort à `#1960A6`, quasiment la couleur de la marque, une couleur sourde reste sourde, et
 * toutes les contraintes de contraste de `MaterialDynamicColors` s'appliquent (`SchemaCouleursTest`).
 */
@SuppressLint("RestrictedApi")
object SchemaCouleurs {

    /** Contraste standard (0.0) : les contraintes Material garantissent déjà ≥ 4,5:1 pour les « on ». */
    private const val NIVEAU_CONTRASTE = 0.0

    private fun schema(couleurSource: Int, sombre: Boolean): DynamicScheme {
        val source = Hct.fromInt(OutilsCouleur.opaque(couleurSource))
        val teinte = source.hue
        val chroma = source.chroma
        return DynamicScheme(
            source,
            Variant.TONAL_SPOT,
            sombre,
            NIVEAU_CONTRASTE,
            // Primaire : la chroma de la source, ni plus ni moins (formule de SchemeFidelity).
            TonalPalette.fromHueAndChroma(teinte, chroma),
            // Secondaire : même teinte, nettement moins saturée (formule de SchemeFidelity).
            TonalPalette.fromHueAndChroma(teinte, max(chroma - 32.0, chroma * 0.5)),
            // Tertiaire : teinte voisine à +60°, chroma modérée (formule de SchemeTonalSpot).
            TonalPalette.fromHueAndChroma((teinte + 60.0) % 360.0, 24.0),
            // Neutres teintés de la source, d'autant moins qu'elle est sourde (SchemeFidelity).
            TonalPalette.fromHueAndChroma(teinte, chroma / 8.0),
            TonalPalette.fromHueAndChroma(teinte, chroma / 8.0 + 4.0),
        )
    }

    fun roles(couleurSource: Int, sombre: Boolean): RolesCouleur {
        val schema = schema(couleurSource, sombre)
        val c = MaterialDynamicColors()
        fun DynamicColor.argb(): Int = getArgb(schema)
        return RolesCouleur(
            primary = c.primary().argb(),
            onPrimary = c.onPrimary().argb(),
            primaryContainer = c.primaryContainer().argb(),
            onPrimaryContainer = c.onPrimaryContainer().argb(),
            inversePrimary = c.inversePrimary().argb(),
            secondary = c.secondary().argb(),
            onSecondary = c.onSecondary().argb(),
            secondaryContainer = c.secondaryContainer().argb(),
            onSecondaryContainer = c.onSecondaryContainer().argb(),
            tertiary = c.tertiary().argb(),
            onTertiary = c.onTertiary().argb(),
            tertiaryContainer = c.tertiaryContainer().argb(),
            onTertiaryContainer = c.onTertiaryContainer().argb(),
            background = c.background().argb(),
            onBackground = c.onBackground().argb(),
            surface = c.surface().argb(),
            onSurface = c.onSurface().argb(),
            surfaceVariant = c.surfaceVariant().argb(),
            onSurfaceVariant = c.onSurfaceVariant().argb(),
            surfaceTint = c.surfaceTint().argb(),
            inverseSurface = c.inverseSurface().argb(),
            inverseOnSurface = c.inverseOnSurface().argb(),
            error = c.error().argb(),
            onError = c.onError().argb(),
            errorContainer = c.errorContainer().argb(),
            onErrorContainer = c.onErrorContainer().argb(),
            outline = c.outline().argb(),
            outlineVariant = c.outlineVariant().argb(),
            scrim = c.scrim().argb(),
            surfaceBright = c.surfaceBright().argb(),
            surfaceDim = c.surfaceDim().argb(),
            surfaceContainer = c.surfaceContainer().argb(),
            surfaceContainerHigh = c.surfaceContainerHigh().argb(),
            surfaceContainerHighest = c.surfaceContainerHighest().argb(),
            surfaceContainerLow = c.surfaceContainerLow().argb(),
            surfaceContainerLowest = c.surfaceContainerLowest().argb(),
        )
    }

    /**
     * Teintes HCT (teinte, chroma) des statuts. Fixes, et non dérivées de la couleur source : un
     * brouillon doit rester orangé et une erreur rouge quelle que soit la couleur choisie, sinon le
     * code couleur change de sens d'une tablette à l'autre. Le libellé accompagne toujours la
     * couleur (daltonisme), elle ne porte pas seule l'information.
     */
    private val BROUILLON = 75.0 to 48.0    // ambre, « en cours »
    private val CLOTUREE = 260.0 to 40.0    // bleu, « terminé, à envoyer »
    private val EXPORTEE = 230.0 to 12.0    // ardoise (bleu-gris peu saturé), « parti en CSV » : un repli, pas l'arrivée
    private val SYNCHRONISEE = 145.0 to 40.0 // vert, « arrivé dans Nirgescom » : le seul état vert, le but
    private val ERREUR = 25.0 to 60.0       // rouge
    private val ABANDONNEE = 60.0 to 4.0    // gris neutre à peine chaud, « abandonné, gardé pour trace » : ni ambre, ni ardoise

    /**
     * Tons choisis pour un contraste ≥ 4,5:1 entre fond et texte, en clair comme en sombre (vérifié
     * par `SchemaCouleursTest`) : en HCT, un écart de 50 tons garantit déjà 4,5:1 quelle que soit
     * la teinte, on en prend 65 pour les conteneurs.
     */
    fun paletteStatut(sombre: Boolean): PaletteStatut {
        fun teinte(hueChroma: Pair<Double, Double>): TeinteStatut {
            val palette = TonalPalette.fromHueAndChroma(hueChroma.first, hueChroma.second)
            return if (sombre) {
                TeinteStatut(palette.tone(30), palette.tone(90), palette.tone(80), palette.tone(20))
            } else {
                TeinteStatut(palette.tone(90), palette.tone(25), palette.tone(40), palette.tone(100))
            }
        }
        return PaletteStatut(
            brouillon = teinte(BROUILLON),
            cloturee = teinte(CLOTUREE),
            exportee = teinte(EXPORTEE),
            synchronisee = teinte(SYNCHRONISEE),
            erreur = teinte(ERREUR),
            abandonnee = teinte(ABANDONNEE),
        )
    }
}
