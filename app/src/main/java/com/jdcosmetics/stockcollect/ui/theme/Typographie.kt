package com.jdcosmetics.stockcollect.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Échelle typographique de l'app, sur la police sans-serif du système (Roboto sur les tablettes du
 * magasin) : pas de fichier de police à embarquer, et des chiffres déjà tabulaires pour les
 * quantités.
 *
 * Calquée sur l'échelle Material 3, un cran plus grande pour le corps de texte et les libellés : on
 * lit ces écrans à bout de bras, debout dans un entrepôt, souvent un gant à la main.
 */
private val Police = FontFamily.SansSerif

private fun style(taille: Int, interligne: Int, graisse: FontWeight, espacement: Double = 0.0) =
    TextStyle(
        fontFamily = Police,
        fontWeight = graisse,
        fontSize = taille.sp,
        lineHeight = interligne.sp,
        letterSpacing = espacement.sp,
    )

val TypographieStockCollect = Typography(
    displayLarge = style(57, 64, FontWeight.Normal, -0.25),
    displayMedium = style(45, 52, FontWeight.Normal),
    displaySmall = style(36, 44, FontWeight.Normal),
    headlineLarge = style(32, 40, FontWeight.SemiBold),
    headlineMedium = style(28, 36, FontWeight.SemiBold),
    headlineSmall = style(24, 32, FontWeight.SemiBold),
    titleLarge = style(22, 28, FontWeight.SemiBold),
    titleMedium = style(18, 24, FontWeight.Medium, 0.1),
    titleSmall = style(16, 22, FontWeight.Medium, 0.1),
    bodyLarge = style(17, 24, FontWeight.Normal, 0.2),
    bodyMedium = style(15, 21, FontWeight.Normal, 0.2),
    bodySmall = style(13, 18, FontWeight.Normal, 0.3),
    labelLarge = style(15, 20, FontWeight.Medium, 0.1),
    labelMedium = style(13, 18, FontWeight.Medium, 0.4),
    labelSmall = style(12, 16, FontWeight.Medium, 0.4),
)

/** Arrondis : discrets sur les petits éléments, plus marqués sur les feuilles et dialogues. */
val FormesStockCollect = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)
