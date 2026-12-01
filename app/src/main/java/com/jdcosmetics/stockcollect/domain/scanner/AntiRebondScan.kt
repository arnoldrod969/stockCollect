package com.jdcosmetics.stockcollect.domain.scanner

import com.jdcosmetics.stockcollect.util.Constants

/**
 * Anti-rebond des lectures caméra : la caméra relit le même code à chaque image tant qu'il reste
 * dans le champ, soit des dizaines de fois par seconde. Un code **identique** au précédent est
 * ignoré pendant [delaiMs] ; un code **différent** passe tout de suite (deux articles scannés à la
 * suite ne doivent pas attendre). Le délai repart de chaque lecture acceptée, pas des lectures
 * ignorées : garder l'article sous la caméra ne le recompte qu'une fois toutes les [delaiMs].
 *
 * Pas pour les douchettes : chaque appui y est une intention, déjà dédoublonnée par le matériel.
 *
 * Pur et non thread-safe : appelé depuis le thread principal (résultats ML Kit).
 */
class AntiRebondScan(private val delaiMs: Long = Constants.SCAN_DEBOUNCE_MS) {

    private var dernierCode: String? = null
    private var dernierMs: Long = 0L

    /** Vrai si [code], lu à [horodatageMs], doit être traité. */
    fun accepter(code: String, horodatageMs: Long): Boolean {
        if (code == dernierCode && horodatageMs - dernierMs in 0 until delaiMs) return false
        dernierCode = code
        dernierMs = horodatageMs
        return true
    }

    /** Oublie le dernier code : le prochain, même identique, passe (après une annulation). */
    fun reinitialiser() {
        dernierCode = null
        dernierMs = 0L
    }
}
