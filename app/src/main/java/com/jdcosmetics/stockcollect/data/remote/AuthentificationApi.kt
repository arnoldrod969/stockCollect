package com.jdcosmetics.stockcollect.data.remote

import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import org.json.JSONObject
import java.net.HttpURLConnection

/*
 * Ce que tous les clients de l'API (NirgescomClient, InventairesOdooClient) font de la même façon :
 * s'authentifier, réagir à un jeton refusé, lire un corps d'erreur. Un seul endroit, pour qu'un
 * `401` ne fasse pas oublier le jeton sur une route et pas sur l'autre.
 */

internal const val EN_TETE_CLE = "X-Api-Key"
internal const val EN_TETE_JETON = "Authorization"
internal const val PREFIXE_JETON = "Bearer "

/**
 * L'en-tête d'authentification : le jeton du compte Odoo connecté (`Authorization: Bearer`),
 * sinon la clé d'API, comme avant la connexion par compte.
 */
internal fun HttpURLConnection.authentifierAupres(parametres: ParametresSync) {
    val jeton = parametres.jetonActif
    if (jeton != null) {
        setRequestProperty(EN_TETE_JETON, PREFIXE_JETON + jeton)
    } else {
        setRequestProperty(EN_TETE_CLE, parametres.cleApi)
    }
}

/**
 * Un `401` sur une requête faite avec le jeton veut dire qu'il a expiré ou été révoqué : la
 * tablette l'oublie, et la racine de l'interface redemande la connexion. Les sessions, elles,
 * restent sur la tablette.
 */
internal fun signalerRefusJeton(parametres: ParametresSync, code: Int) {
    if (code == HttpURLConnection.HTTP_UNAUTHORIZED && parametres.jetonActif != null) {
        parametres.oublierJeton(expiree = true)
    }
}

/** Les erreurs (≥ 400) arrivent par `errorStream`, pas par `inputStream`. */
internal fun lireCorpsApi(connexion: HttpURLConnection, code: Int): String =
    if (code < HttpURLConnection.HTTP_BAD_REQUEST) {
        connexion.inputStream?.bufferedReader()?.use { it.readText() }.orEmpty()
    } else {
        connexion.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
    }

/**
 * Décode `{"detail": ...}` (SPEC §4) : chaîne, ou liste de `{champ, message}` en `422`.
 * `null` pour un corps vide, non JSON ou sans `detail` exploitable ; `message` et `erreur`
 * sont gardés en repli pour un intermédiaire (proxy) qui répondrait autrement.
 */
internal fun lireDetailApi(corps: String): DetailApi? = runCatching {
    val objet = JSONObject(corps)
    objet.optJSONArray("detail")?.let { tableau ->
        return@runCatching DetailApi.Champs(
            (0 until tableau.length()).map { i ->
                val e = tableau.optJSONObject(i)
                ErreurChamp(e?.optString("champ").orEmpty(), e?.optString("message").orEmpty())
            }
        )
    }
    listOf("detail", "message", "erreur")
        .firstNotNullOfOrNull { cle -> objet.optString(cle).takeIf { it.isNotBlank() } }
        ?.let { DetailApi.Texte(it) }
}.getOrNull()
