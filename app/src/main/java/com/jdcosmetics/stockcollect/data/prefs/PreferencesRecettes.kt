package com.jdcosmetics.stockcollect.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.FiltresRecettes
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Les dernières caisses choisies sur l'écran Recettes (TASK-27), au plus
 * [FiltresRecettes.MAX_RECENTES] : un confort propre à la tablette, rien de plus. Un fichier
 * absent, vide ou illisible donne simplement une liste vide.
 */
@Singleton
class PreferencesRecettes @Inject constructor(@ApplicationContext context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)

    /** Les caisses récentes, la dernière choisie en tête. */
    fun caissesRecentes(): List<CaisseRecettes> {
        val texte = prefs.getString(CLE_RECENTES, null) ?: return emptyList()
        return try {
            val tableau = JSONArray(texte)
            (0 until tableau.length()).mapNotNull { i ->
                val objet = tableau.optJSONObject(i) ?: return@mapNotNull null
                if (!objet.has(CODE)) return@mapNotNull null
                CaisseRecettes(objet.getString(CODE), if (objet.isNull(NOM)) null else objet.optString(NOM))
            }.take(FiltresRecettes.MAX_RECENTES)
        } catch (e: JSONException) {
            emptyList()
        }
    }

    /** Retient [caisse] en tête des récentes ; renvoie la nouvelle liste. */
    fun retenir(caisse: CaisseRecettes): List<CaisseRecettes> {
        val recentes = FiltresRecettes.ajouterRecente(caissesRecentes(), caisse)
        val tableau = JSONArray()
        recentes.forEach { c -> tableau.put(JSONObject().put(CODE, c.code).put(NOM, c.nom ?: JSONObject.NULL)) }
        prefs.edit().putString(CLE_RECENTES, tableau.toString()).apply()
        return recentes
    }

    private companion object {
        const val FICHIER = "preferences_recettes"
        const val CLE_RECENTES = "caisses_recentes"
        const val CODE = "code"
        const val NOM = "nom"
    }
}
