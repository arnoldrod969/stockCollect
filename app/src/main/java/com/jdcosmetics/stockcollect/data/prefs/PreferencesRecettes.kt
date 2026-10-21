package com.jdcosmetics.stockcollect.data.prefs

import android.content.Context
import android.content.SharedPreferences
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.DureeMaxRecettes
import com.jdcosmetics.stockcollect.domain.service.FiltresRecettes
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Réglages de l'écran Recettes propres à la tablette : les dernières caisses choisies (TASK-27),
 * au plus [FiltresRecettes.MAX_RECENTES], et la durée maximale d'une consultation (TASK-28). Un
 * fichier absent, vide ou illisible donne une liste vide et aucune limite.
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

    /**
     * La durée maximale d'une consultation (TASK-28), réglée dans Réglages › Recettes. Absente ou
     * illisible (valeur inconnue, autre type) : [DureeMaxRecettes.SANS_LIMITE].
     */
    fun dureeMax(): DureeMaxRecettes {
        val cle = try {
            prefs.getString(CLE_DUREE_MAX, null)
        } catch (e: ClassCastException) {
            null
        }
        return DureeMaxRecettes.depuisCle(cle)
    }

    fun definirDureeMax(duree: DureeMaxRecettes) {
        prefs.edit().putString(CLE_DUREE_MAX, duree.name).apply()
    }

    private companion object {
        const val FICHIER = "preferences_recettes"
        const val CLE_RECENTES = "caisses_recentes"
        const val CLE_DUREE_MAX = "duree_max"
        const val CODE = "code"
        const val NOM = "nom"
    }
}
