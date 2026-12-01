package com.jdcosmetics.stockcollect.data.remote

import android.util.JsonReader
import android.util.JsonToken

/**
 * Une ligne de `GET /recettes` (SPEC §4.7) : la recette d'une caisse pour une journée.
 *
 * Tout est nullable, comme pour le stock : ce que l'on fait d'un montant absent (zéro) ou d'une
 * journée illisible se décide dans `RecettesEnLigne`, testé en JVM, pas au décodage.
 *
 * @property journee `AAAA-MM-JJ` ; l'API transmet telle quelle une journée qu'elle n'a pas su lire.
 */
data class LigneRecetteDistante(
    val codeCaisse: String?,
    val caisse: String?,
    val journee: String?,
    val especes: Double?,
    val momo: Double?,
    val orangeMoney: Double?,
    val cheque: Double?,
    val montantTotal: Double?,
)

/** Corps d'un `200` de `GET /recettes` : les lignes (les `totaux` du serveur sont recalculés). */
data class RecettesDistantes(val lignes: List<LigneRecetteDistante>)

/**
 * Décodage **en flux** du corps de `GET /recettes` :
 * `{"recettes": [...], "total": n, "totaux": {...}}`.
 *
 * `totaux` est ignoré : la tablette additionne elle-même la sélection affichée (une caisse, ou
 * toutes), pour que le total montré soit toujours celui des lignes montrées.
 *
 * Séparé de `NirgescomClient` pour être éprouvé sur un [JsonReader] fabriqué (test instrumenté :
 * `android.util.JsonReader` n'est qu'un bouchon en JVM). Les exceptions de forme remontent : le
 * client les traite en réponse illisible.
 */
internal object DecodageRecettes {

    /** `null` si le tableau `recettes` manque : une réponse sans lui n'est pas une période vide. */
    fun lire(lecteur: JsonReader): RecettesDistantes? {
        var lignes: List<LigneRecetteDistante>? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            if (lecteur.nextName() == "recettes" && lecteur.peek() == JsonToken.BEGIN_ARRAY) {
                val liste = ArrayList<LigneRecetteDistante>()
                lecteur.beginArray()
                while (lecteur.hasNext()) liste.add(lireLigne(lecteur))
                lecteur.endArray()
                lignes = liste
            } else {
                lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return lignes?.let { RecettesDistantes(it) }
    }

    private fun lireLigne(lecteur: JsonReader): LigneRecetteDistante {
        var codeCaisse: String? = null
        var caisse: String? = null
        var journee: String? = null
        var especes: Double? = null
        var momo: Double? = null
        var orangeMoney: Double? = null
        var cheque: Double? = null
        var montantTotal: Double? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "code_caisse" -> codeCaisse = lireTexte(lecteur)
                "caisse" -> caisse = lireTexte(lecteur)
                "journee" -> journee = lireTexte(lecteur)
                "especes" -> especes = lireNombre(lecteur)
                "momo" -> momo = lireNombre(lecteur)
                "orange_money" -> orangeMoney = lireNombre(lecteur)
                "cheque" -> cheque = lireNombre(lecteur)
                "montant_total" -> montantTotal = lireNombre(lecteur)
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return LigneRecetteDistante(codeCaisse, caisse, journee, especes, momo, orangeMoney, cheque, montantTotal)
    }

    /** Un nombre est rendu sous sa forme textuelle : un code purement numérique reste lisible. */
    private fun lireTexte(lecteur: JsonReader): String? =
        if (lecteur.peek() == JsonToken.NULL) {
            lecteur.nextNull(); null
        } else {
            lecteur.nextString()
        }

    private fun lireNombre(lecteur: JsonReader): Double? =
        if (lecteur.peek() == JsonToken.NULL) {
            lecteur.nextNull(); null
        } else {
            lecteur.nextDouble()
        }
}
