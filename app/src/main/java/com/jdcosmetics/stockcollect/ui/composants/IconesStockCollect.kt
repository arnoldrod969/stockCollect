package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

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
}
