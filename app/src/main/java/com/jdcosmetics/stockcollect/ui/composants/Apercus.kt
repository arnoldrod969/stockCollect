package com.jdcosmetics.stockcollect.ui.composants

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview

/**
 * Multi-aperçu clair + sombre, à poser sur tout `@Composable private fun Apercu…()` :
 * `StockCollectTheme { }` y suit le mode nuit de l'aperçu (apparence par défaut, pas de Hilt).
 */
@Preview(name = "Clair", widthDp = 380, showBackground = true)
@Preview(name = "Sombre", widthDp = 380, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class ApercusClairSombre
