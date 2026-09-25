package com.jdcosmetics.stockcollect.data.remote

import android.util.JsonReader
import android.util.JsonToken

/**
 * Une ligne de `GET /stock` (SPEC §9), réduite à ce que la tablette garde. `code_magasin` est
 * ignoré : la requête est déjà filtrée sur le dépôt réglé.
 *
 * Tout est nullable, comme pour le catalogue : `quantite` vaut `null` côté API quand `stReel` est
 * `NULL` dans la vue. Ce qu'on fait d'une ligne incomplète se décide plus loin
 * (`StockNirgescom`), pas au décodage.
 */
data class LigneStockDistante(val codeProduit: String?, val quantite: Double?)

/**
 * Corps d'un `200` de `GET /stock` : les lignes et `arrete_le`, la date de lecture côté serveur
 * (`2026-09-09T14:20:00`, heure locale du serveur, sans fuseau) qui donne l'âge de la copie.
 */
data class StockDistant(val lignes: List<LigneStockDistante>, val arreteLe: String?)

/**
 * Décodage **en flux** du corps de `GET /stock` : `{"articles": [...], "total": n, "arrete_le": "..."}`.
 *
 * Séparé de `NirgescomClient` pour être éprouvé sur un [JsonReader] fabriqué (test instrumenté :
 * `android.util.JsonReader` n'est qu'un bouchon en JVM). Les exceptions de forme
 * ([IllegalStateException], `MalformedJsonException`, [NumberFormatException]) remontent : le
 * client les traite en réponse illisible, comme pour le catalogue.
 */
internal object DecodageStock {

    /** `null` si le tableau `articles` manque : une réponse sans lui n'est pas un stock vide. */
    fun lire(lecteur: JsonReader): StockDistant? {
        var lignes: List<LigneStockDistante>? = null
        var arreteLe: String? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "articles" ->
                    if (lecteur.peek() == JsonToken.BEGIN_ARRAY) {
                        val liste = ArrayList<LigneStockDistante>()
                        lecteur.beginArray()
                        while (lecteur.hasNext()) liste.add(lireLigne(lecteur))
                        lecteur.endArray()
                        lignes = liste
                    } else {
                        lecteur.skipValue()
                    }
                "arrete_le" -> arreteLe = lireTexte(lecteur)
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return lignes?.let { StockDistant(it, arreteLe) }
    }

    private fun lireLigne(lecteur: JsonReader): LigneStockDistante {
        var codeProduit: String? = null
        var quantite: Double? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "code_produit" -> codeProduit = lireTexte(lecteur)
                // Négative possible : Nirgescom l'accepte, la tablette l'affiche telle quelle.
                "quantite" -> quantite = lireNombre(lecteur)
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return LigneStockDistante(codeProduit, quantite)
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
