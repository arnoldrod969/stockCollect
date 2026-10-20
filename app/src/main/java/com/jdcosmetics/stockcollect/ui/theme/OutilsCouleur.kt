package com.jdcosmetics.stockcollect.ui.theme

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Calculs de couleur purs (aucune classe Android), testés en JVM (`OutilsCouleurTest`).
 *
 * Les couleurs circulent en `Int` ARGB, comme `android.graphics.Color` et les utilitaires
 * Material : la conversion en `androidx.compose.ui.graphics.Color` n'a lieu qu'au dernier moment,
 * dans le thème.
 */
object OutilsCouleur {

    /** Bleu JD Cosmetics, couleur source par défaut (la même que `@color/blue_primary`). */
    const val BLEU_JD: Int = 0xFF185FA5.toInt()

    /** Une couleur proposée telle quelle dans le choix de l'apparence. */
    data class CouleurPredefinie(val nom: String, val argb: Int)

    /**
     * Couleurs proposées en un geste ; le bleu JD en tête parce que c'est le défaut. Des teintes
     * franchement distinctes les unes des autres, assez soutenues pour qu'un schéma généré à partir
     * d'elles ne tourne pas au gris. N'importe quelle autre couleur reste saisissable en hexadécimal.
     */
    val PALETTE_PREDEFINIE: List<CouleurPredefinie> = listOf(
        CouleurPredefinie("Bleu JD", BLEU_JD),
        CouleurPredefinie("Émeraude", 0xFF0F6E56.toInt()),
        CouleurPredefinie("Bordeaux", 0xFF8E2443.toInt()),
        CouleurPredefinie("Améthyste", 0xFF6A4BA8.toInt()),
        CouleurPredefinie("Cuivre", 0xFFA65316.toInt()),
        CouleurPredefinie("Ardoise", 0xFF4A5D6E.toInt()),
    )

    private val MOTIF_HEX = Regex("^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$")

    /**
     * Couleur opaque lue depuis une saisie hexadécimale : `#185FA5`, `185fa5`, ou la forme courte
     * `#18A` (chaque chiffre doublé). Espaces autour tolérés. `null` pour tout le reste — y compris
     * les 8 chiffres `#AARRGGBB` : une couleur source transparente n'a pas de sens, et accepter la
     * forme en silence en ignorant l'alpha surprendrait.
     */
    fun couleurDepuisHex(saisie: String): Int? {
        val chiffres = MOTIF_HEX.find(saisie.trim())?.groupValues?.get(1) ?: return null
        val rgb = if (chiffres.length == 3) {
            chiffres.map { "$it$it" }.joinToString("")
        } else {
            chiffres
        }
        return (0xFF000000 or rgb.toLong(16)).toInt()
    }

    /** `#RRGGBB` en majuscules, l'alpha ignoré : la forme que [couleurDepuisHex] relit. */
    fun versHex(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    /** Force l'alpha à 255 : une couleur source est toujours opaque. */
    fun opaque(argb: Int): Int = argb or 0xFF000000.toInt()

    /** Luminance relative WCAG 2.x, de 0 (noir) à 1 (blanc). L'alpha est ignoré. */
    fun luminanceRelative(argb: Int): Double {
        fun canal(decalage: Int): Double {
            val c = ((argb shr decalage) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * canal(16) + 0.7152 * canal(8) + 0.0722 * canal(0)
    }

    /**
     * Rapport de contraste WCAG entre deux couleurs opaques, de 1 à 21, symétrique. 4,5 est le
     * minimum pour du texte courant, 3 pour un grand texte ou un contour de composant.
     */
    fun ratioContraste(a: Int, b: Int): Double {
        val la = luminanceRelative(a)
        val lb = luminanceRelative(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }
}
