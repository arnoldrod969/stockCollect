package com.jdcosmetics.stockcollect.ui.composants

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

/**
 * Retour physique d'un scan : vibration courte **et** bip, déclenchés dans le même appel, donc
 * dans la même image que la mise en évidence de la ligne (signature « scan +1 » du contrat).
 *
 * - [succes] : un bip bref et une vibration de 40 ms ;
 * - [inconnu] : un code introuvable, motif distinct — double vibration et tonalité grave plus
 *   longue, reconnaissable sans regarder l'écran.
 *
 * Le bip passe par le flux **notification** : il respecte le mode silencieux de la tablette (la
 * vibration reste). Tout échec matériel (pas de vibreur, `ToneGenerator` refusé par le système)
 * est silencieux : un retour manqué ne doit jamais faire échouer un scan.
 *
 * Obtenir par [rememberRetourScan], qui libère le générateur de tonalité en quittant l'écran.
 */
class RetourScan internal constructor(context: Context) {

    private val vibreur: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            context.getSystemService(Vibrator::class.java)
        }
    }.getOrNull()?.takeIf { it.hasVibrator() }

    private var tonalite: ToneGenerator? = null
    private var tonaliteIndisponible = false

    /** Article reconnu et compté. */
    fun succes() {
        bip(ToneGenerator.TONE_PROP_BEEP, DUREE_BIP_MS)
        vibrer(VibrationEffect.createOneShot(DUREE_VIBRATION_MS, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    /** Code-barres inconnu du catalogue (ou refusé) : rien n'a été compté. */
    fun inconnu() {
        bip(ToneGenerator.TONE_SUP_ERROR, DUREE_ERREUR_MS)
        vibrer(VibrationEffect.createWaveform(MOTIF_ERREUR, -1))
    }

    /** Libère le générateur de tonalité ; l'objet reste utilisable (il sera recréé). */
    fun liberer() {
        tonalite?.release()
        tonalite = null
    }

    private fun bip(ton: Int, dureeMs: Int) {
        if (tonaliteIndisponible) return
        val generateur = tonalite ?: runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, VOLUME) }
            .getOrNull()
            .also { tonalite = it; if (it == null) tonaliteIndisponible = true }
            ?: return
        runCatching { generateur.startTone(ton, dureeMs) }
    }

    private fun vibrer(effet: VibrationEffect) {
        runCatching { vibreur?.vibrate(effet) }
    }

    private companion object {
        const val VOLUME = 80
        const val DUREE_BIP_MS = 90
        const val DUREE_ERREUR_MS = 280
        const val DUREE_VIBRATION_MS = 40L
        val MOTIF_ERREUR = longArrayOf(0, 70, 80, 70)
    }
}

/**
 * [RetourScan] lié à l'écran courant (libéré à la sortie). En aperçu Android Studio, une instance
 * inerte (aucun service système n'y répond).
 */
@Composable
fun rememberRetourScan(): RetourScan {
    val contexte = LocalContext.current.applicationContext
    val apercu = LocalInspectionMode.current
    val retour = remember(contexte) { RetourScan(contexte) }
    if (!apercu) {
        DisposableEffect(retour) { onDispose { retour.liberer() } }
    }
    return retour
}
