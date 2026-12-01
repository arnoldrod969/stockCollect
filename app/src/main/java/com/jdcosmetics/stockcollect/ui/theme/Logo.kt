package com.jdcosmetics.stockcollect.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.R
import com.jdcosmetics.stockcollect.ui.composants.BandeauDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Logo de l'app : celui que l'utilisateur a importé (Paramètres → Apparence), sinon la marque de
 * l'app. Lu dans [LocalApparence], donc à placer sous [StockCollectTheme].
 *
 * Toujours sur une tuile claire (texte du bandeau, blanc en clair) : posé sur le bandeau
 * `primary`, un logo bleu fixe disparaissait sur le bleu par défaut et jurait sur une couleur
 * personnalisée. La marque par défaut prend la couleur du bandeau ([BandeauDefaults.conteneur]) ;
 * une image importée est montrée telle quelle sur la tuile. Seule l'icône du lanceur garde le
 * bleu JD fixe (ressource `ic_launcher`).
 *
 * Le fichier est décodé hors du thread principal ; pendant ce bref instant, et s'il est devenu
 * illisible, c'est le logo par défaut qui s'affiche — jamais un trou.
 */
@Composable
fun LogoApp(
    modifier: Modifier = Modifier,
    taille: Dp = 48.dp,
    description: String? = "Logo",
) {
    val chemin = LocalApparence.current.cheminLogo
    val image by produceState<ImageBitmap?>(initialValue = null, chemin) {
        value = chemin?.let {
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(it)?.asImageBitmap() }
        }
    }
    val bitmap = image
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(taille)
            .clip(RoundedCornerShape(percent = 22))
            .background(BandeauDefaults.contenu),
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(taille * 0.08f),
            )
        } else {
            // Premier plan de l'icône adaptative (marque blanche), teinté de la couleur du bandeau.
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = description,
                colorFilter = ColorFilter.tint(BandeauDefaults.conteneur),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
