package com.jdcosmetics.stockcollect.domain.scanner

import android.app.Activity
import android.view.KeyEvent
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scanners matériels en mode clavier (TASK-24) : convertit les `KeyEvent` de l'activité en codes
 * publiés sur [codes]. Modèle de scanner inconnu par décision utilisateur — seule hypothèse : il
 * tape le code puis Entrée (ou Tab). La reconnaissance elle-même est dans [DetecteurScanClavier].
 *
 * **Branché** (TASK-25) dans `MainActivity.dispatchKeyEvent` :
 *
 * ```
 * override fun dispatchKeyEvent(event: KeyEvent): Boolean =
 *     scannerMateriel.intercepter(event, saisieTexteActive()) || super.dispatchKeyEvent(event)
 * ```
 *
 * Un écran Compose qui accepte un scan appelle `CollecterScansMateriels { code -> … }`
 * (`ui/composants/ScansMateriels.kt`), qui collecte [codes] tant que sa destination est
 * `RESUMED`, et passe chaque code au même chemin que la caméra. `codes` est un flux chaud **sans rejeu** : un
 * scan fait alors qu'aucun écran n'écoute est perdu, ce qui est voulu (pas de code fantôme
 * appliqué plus tard à la mauvaise session).
 *
 * **Règle : ne jamais avaler une touche quand un champ de texte a le focus.** Le code arrive alors
 * dans le champ, comme sur un vrai clavier, et c'est l'action IME du champ (Entrée) qui le traite —
 * c'est déjà ce que fait le champ code-barres de l'écran Scan. [intercepter] ne consomme d'ailleurs
 * que la touche de **validation** d'une rafale (et son relâchement) : les caractères ne sont
 * jamais retenus, et Entrée/Tab n'est pris que s'il termine une rafale. Il l'est alors **toujours**,
 * code valide ou non : une rafale ratée (terminateur tardif, code trop court) est publiée sur
 * [illisibles] au lieu de laisser Entrée « cliquer » le bouton qui a le focus — un scan raté
 * faisait ainsi quitter la Saisie par la flèche Retour. Hors rafale, Entrée/Tab passe normalement.
 */
@Singleton
class ScannerMateriel @Inject constructor() {

    private val detecteur = DetecteurScanClavier()

    private val _codes = MutableSharedFlow<String>(
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Codes reconnus, dans l'ordre. Émis sur le thread des `KeyEvent` (principal). */
    val codes: SharedFlow<String> = _codes.asSharedFlow()

    private val _illisibles = MutableSharedFlow<Unit>(
        extraBufferCapacity = 4,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * Une rafale de douchette s'est terminée sans code lisible ; sa touche de validation a été
     * consommée. Même absence de rejeu que [codes].
     */
    val illisibles: SharedFlow<Unit> = _illisibles.asSharedFlow()

    /** Touche de validation consommée à l'appui, dont il faut aussi consommer le relâchement. */
    private var validationConsommee: Int? = null

    /**
     * À appeler depuis `Activity.dispatchKeyEvent`, **avant** `super`. Renvoie `true` si l'événement
     * est consommé (l'activité ne doit alors plus le distribuer).
     *
     * @param saisieTexteActive vrai quand un champ de texte a le focus — voir [saisieTexteActive].
     */
    fun intercepter(event: KeyEvent, saisieTexteActive: Boolean): Boolean {
        if (event.action == KeyEvent.ACTION_UP) {
            if (event.keyCode == validationConsommee) {
                validationConsommee = null
                return true
            }
            return false
        }
        if (event.action != KeyEvent.ACTION_DOWN) return false

        if (saisieTexteActive || event.repeatCount > 0) {
            detecteur.reinitialiser()
            return false
        }

        val keyCode = event.keyCode
        if (keyCode in TOUCHES_VALIDATION) {
            return when (val decision = detecteur.surValidation(event.eventTime)) {
                is DetecteurScanClavier.Decision.Code -> {
                    _codes.tryEmit(decision.valeur)
                    validationConsommee = keyCode
                    true
                }
                DetecteurScanClavier.Decision.Illisible -> {
                    _illisibles.tryEmit(Unit)
                    validationConsommee = keyCode
                    true
                }
                else -> false
            }
        }
        // Les scanneurs envoient Maj autour des majuscules : ni caractère ni interruption.
        if (KeyEvent.isModifierKey(keyCode)) return false

        val unicode = event.unicodeChar
        if (unicode > 0 && !Character.isISOControl(unicode) && Character.isBmpCodePoint(unicode)) {
            detecteur.surCaractere(unicode.toChar(), event.eventTime)
        } else {
            detecteur.reinitialiser()
        }
        return false
    }

    private companion object {
        val TOUCHES_VALIDATION = setOf(
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_TAB,
        )
    }
}

/**
 * Vrai quand la vue qui a le focus est un éditeur de texte : `EditText`, ou un champ Compose (la
 * vue hôte de Compose répond `true` à `onCheckIsTextEditor()` pendant une session de saisie).
 */
fun Activity.saisieTexteActive(): Boolean = currentFocus?.onCheckIsTextEditor() == true
