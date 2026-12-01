package com.jdcosmetics.stockcollect.ui.scan

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

/**
 * Analyse des images CameraX par ML Kit, avec **un seul** client `BarcodeScanner` créé à la
 * construction et libéré par [fermer] — l'ancien écran de scan à fragment en créait un par image, soit
 * des dizaines par seconde, jamais fermés.
 *
 * Formats limités aux codes produits et logistiques (`FORMATS`) : moins de travail par image et
 * moins de faux positifs que « tous formats » (PDF417, Data Matrix, Aztec… n'ont rien à faire sur
 * une étiquette de rayon).
 *
 * [surCode] reçoit la valeur brute du premier code lu, sur le thread principal (exécuteur par
 * défaut des tâches ML Kit). La limitation des lectures répétées reste du ressort de l'appelant
 * (`ApercuCamera`, via `AntiRebondScan`).
 */
class AnalyseurCodeBarres(
    private val surCode: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val scanner: BarcodeScanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(FORMATS[0], *FORMATS.drop(1).toIntArray())
            .build()
    )

    @Volatile
    private var ferme = false

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (ferme || mediaImage == null) {
            imageProxy.close()
            return
        }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        // L'image est rendue à CameraX une fois l'analyse finie, réussie ou non : avec
        // STRATEGY_KEEP_ONLY_LATEST, la suivante n'arrive qu'à ce moment-là.
        scanner.process(image)
            .addOnSuccessListener { codes ->
                if (ferme) return@addOnSuccessListener
                codes.firstNotNullOfOrNull { it.rawValue?.takeIf(String::isNotBlank) }
                    ?.let(surCode)
            }
            .addOnCompleteListener { imageProxy.close() }
    }

    /**
     * Libère le client ML Kit. À appeler quand la caméra est relâchée (`onDestroyView`) ; une
     * image encore en cours est alors ignorée, et l'analyseur ne doit plus être réutilisé.
     */
    fun fermer() {
        ferme = true
        scanner.close()
    }

    companion object {
        /**
         * - EAN-13 / EAN-8 / UPC-A / UPC-E : codes produits du commerce, ceux du catalogue.
         * - Code 128 : étiquettes logistiques (GS1-128) et codes internes imprimés en magasin.
         * - Code 39 : anciennes étiquettes internes, encore fréquentes sur les étagères.
         * - ITF : ITF-14 des cartons de livraison.
         *
         * Pas de QR : aucun code du catalogue ni des correspondances n'en est un, et un QR
         * publicitaire sur un emballage produirait une URL prise pour un code-barres inconnu.
         */
        val FORMATS: List<Int> = listOf(
            Barcode.FORMAT_EAN_13,
            Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A,
            Barcode.FORMAT_UPC_E,
            Barcode.FORMAT_CODE_128,
            Barcode.FORMAT_CODE_39,
            Barcode.FORMAT_ITF,
        )
    }
}
