package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes

/**
 * Les rares icônes Material absentes de `material-icons-core` (pas de `material-icons-extended`,
 * plusieurs Mo). Tracés **identiques** aux icônes Material officielles (même grille 24 dp, même
 * graisse), construits avec les outils de `material-icons-core` : la famille d'icônes reste une.
 * N'ajouter ici qu'une icône Material recopiée, jamais un dessin maison ni un caractère Unicode.
 */
object IconesStockCollect {

    /** Material « Remove » : le « − » d'un stepper. */
    val Retirer: ImageVector by lazy {
        materialIcon(name = "Filled.Remove") {
            materialPath {
                moveTo(19.0f, 13.0f)
                horizontalLineTo(5.0f)
                verticalLineToRelative(-2.0f)
                horizontalLineToRelative(14.0f)
                verticalLineToRelative(2.0f)
                close()
            }
        }
    }

    /** Material « FlashOn » : lampe de la caméra allumée. */
    val LampeAllumee: ImageVector by lazy {
        materialIcon(name = "Filled.FlashOn") {
            materialPath {
                moveTo(7.0f, 2.0f)
                verticalLineToRelative(11.0f)
                horizontalLineToRelative(3.0f)
                verticalLineToRelative(9.0f)
                lineToRelative(7.0f, -12.0f)
                horizontalLineToRelative(-4.0f)
                lineToRelative(4.0f, -8.0f)
                close()
            }
        }
    }

    /** Material « FlashOff » : lampe de la caméra éteinte. */
    val LampeEteinte: ImageVector by lazy {
        materialIcon(name = "Filled.FlashOff") {
            materialPath {
                moveTo(3.27f, 3.0f)
                lineTo(2.0f, 4.27f)
                lineToRelative(5.0f, 5.0f)
                verticalLineTo(13.0f)
                horizontalLineToRelative(3.0f)
                verticalLineToRelative(9.0f)
                lineToRelative(3.58f, -6.14f)
                lineTo(17.73f, 20.0f)
                lineTo(19.0f, 18.73f)
                lineTo(3.27f, 3.0f)
                close()
                moveTo(17.0f, 10.0f)
                horizontalLineToRelative(-4.0f)
                lineToRelative(4.0f, -8.0f)
                horizontalLineTo(7.0f)
                verticalLineToRelative(2.18f)
                lineToRelative(8.46f, 8.46f)
                lineTo(17.0f, 10.0f)
                close()
            }
        }
    }

    /** Material « Visibility » : afficher la clé d'API. */
    val Afficher: ImageVector by lazy {
        depuisTrace(
            "Filled.Visibility",
            "M12 4.5C7 4.5 2.73 7.61 1 12c1.73 4.39 6 7.5 11 7.5s9.27-3.11 11-7.5c-1.73-4.39-6-7.5-11-7.5z" +
                "M12 17c-2.76 0-5-2.24-5-5s2.24-5 5-5 5 2.24 5 5-2.24 5-5 5zm0-8c-1.66 0-3 1.34-3 3s1.34 3 3 3 " +
                "3-1.34 3-3-1.34-3-3-3z",
        )
    }

    /** Material « VisibilityOff » : masquer la clé d'API. */
    val Masquer: ImageVector by lazy {
        depuisTrace(
            "Filled.VisibilityOff",
            "M12 7c2.76 0 5 2.24 5 5 0 .65-.13 1.26-.36 1.83l2.92 2.92c1.51-1.26 2.7-2.89 3.43-4.75-1.73-4.39" +
                "-6-7.5-11-7.5-1.4 0-2.74.25-3.98.7l2.16 2.16C10.74 7.13 11.35 7 12 7zM2 4.27l2.28 2.28.46.46" +
                "C3.08 8.3 1.78 10.02 1 12c1.73 4.39 6 7.5 11 7.5 1.55 0 3.03-.3 4.38-.84l.42.42L19.73 22 21 " +
                "20.73 3.27 3 2 4.27zM7.53 9.8l1.55 1.55c-.05.21-.08.43-.08.65 0 1.66 1.34 3 3 3 .22 0 " +
                ".44-.03.65-.08l1.55 1.55c-.67.33-1.41.53-2.2.53-2.76 0-5-2.24-5-5 0-.79.2-1.53.53-2.2z" +
                "m4.31-.78l3.15 3.15.02-.16c0-1.66-1.34-3-3-3l-.17.01z",
        )
    }

    /** Material « Palette » : section Apparence des réglages. */
    val Palette: ImageVector by lazy {
        depuisTrace(
            "Filled.Palette",
            "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01-.23-.26-.38-.61" +
                "-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8zm-5.5 9c-.83 0-1.5-.67" +
                "-1.5-1.5S5.67 9 6.5 9 8 9.67 8 10.5 7.33 12 6.5 12zm3-4C8.67 8 8 7.33 8 6.5S8.67 5 9.5 5" +
                "s1.5.67 1.5 1.5S10.33 8 9.5 8zm5 0c-.83 0-1.5-.67-1.5-1.5S13.67 5 14.5 5s1.5.67 1.5 1.5" +
                "S15.33 8 14.5 8zm3 4c-.83 0-1.5-.67-1.5-1.5S16.67 9 17.5 9s1.5.67 1.5 1.5-.67 1.5-1.5 1.5z",
        )
    }

    /** Icône Material depuis son tracé SVG officiel (attribut `d`), recopié tel quel. */
    private fun depuisTrace(nom: String, trace: String): ImageVector = materialIcon(name = nom) {
        addPath(pathData = addPathNodes(trace), fill = SolidColor(Color.Black))
    }
}
