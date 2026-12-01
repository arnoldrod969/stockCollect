package com.jdcosmetics.stockcollect.data.prefs

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Confort de saisie propre à la tablette, dans le fichier `preferences_saisie` que la bande
 * caméra utilise déjà (`PreferenceCamera`). Rien ici ne touche ni une session ni un envoi.
 */
@Singleton
class PreferencesSaisie @Inject constructor(@ApplicationContext context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)

    /**
     * Filtre « En stock ici » de la recherche Odoo (TASK-33.4), actif par défaut : on compte
     * d'abord ce qui est en rayon. Le scan, lui, n'est jamais filtré.
     */
    var filtreEnStock: Boolean
        get() = prefs.getBoolean(CLE_FILTRE_EN_STOCK, true)
        set(valeur) = prefs.edit().putBoolean(CLE_FILTRE_EN_STOCK, valeur).apply()

    private companion object {
        const val FICHIER = "preferences_saisie"
        const val CLE_FILTRE_EN_STOCK = "filtre_en_stock"
    }
}
