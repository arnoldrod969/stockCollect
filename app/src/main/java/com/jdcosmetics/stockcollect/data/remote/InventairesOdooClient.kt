package com.jdcosmetics.stockcollect.data.remote

import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Les routes de l'inventaire partagé d'odoo-api (TASK-34.1), en `HttpURLConnection` comme
 * [NirgescomClient] : créer ou rejoindre l'inventaire d'un emplacement, envoyer les totaux d'une
 * session (qui remplacent sa part), relire l'état du document.
 *
 * Ce que veut dire chaque code HTTP est décidé dans [ReponsesInventaires] ; ici, seulement les E/S
 * et le décodage `org.json`.
 */
@Singleton
class InventairesOdooClient @Inject constructor(private val parametres: ParametresSync) {

    /** `POST /inventaires` : crée l'inventaire de l'emplacement, ou rend celui déjà en cours (409). */
    suspend fun creerOuRejoindre(emplacementId: Long, mode: String): ResultatInventaire {
        val corps = JSONObject().apply {
            put("emplacement_id", emplacementId)
            put("mode", mode)
        }
        return appeler("POST", ReponsesInventaires.CHEMIN, corps, DELAI_ECRITURE_MS)
    }

    /** `PUT /inventaires/<id>/sessions/<uuid>` : les totaux de la session, qui remplacent sa part. */
    suspend fun envoyerComptages(inventaireId: Long, sessionId: String, corps: JSONObject): ResultatInventaire =
        appeler("PUT", ReponsesInventaires.cheminSession(inventaireId, sessionId), corps, DELAI_ECRITURE_MS)

    /** `GET /inventaires/<id>?session_id=` : l'état du document (et ses lignes, lues en 34.4). */
    suspend fun consulter(inventaireId: Long, sessionId: String?): ResultatInventaire =
        appeler("GET", ReponsesInventaires.cheminInventaire(inventaireId, sessionId), null, DELAI_LECTURE_MS)

    private suspend fun appeler(
        methode: String,
        chemin: String,
        corps: JSONObject?,
        delai: Int,
    ): ResultatInventaire = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(parametres.urlApi, chemin))
        } catch (e: MalformedURLException) {
            return@withContext ResultatInventaire.UrlInvalide(
                "Adresse du serveur illisible. Vérifiez les Paramètres."
            )
        }
        var connexion: HttpURLConnection? = null
        try {
            connexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = methode
                connectTimeout = DELAI_CONNEXION_MS
                readTimeout = delai
                authentifierAupres(parametres)
                if (corps != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            if (corps != null) {
                connexion.outputStream.bufferedWriter().use { it.write(corps.toString()) }
            }
            val code = connexion.responseCode
            signalerRefusJeton(parametres, code)
            val texte = lireCorpsApi(connexion, code)
            val objet = runCatching { JSONObject(texte) }.getOrNull()
            ReponsesInventaires.resultat(
                code = code,
                detail = lireDetailApi(texte),
                inventaire = objet?.optJSONObject("inventaire")?.let(::lireInventaire),
                etatRefus = objet?.optString("etat")?.takeIf { it.isNotBlank() },
                erreurs = objet?.optJSONArray("erreurs")?.let { tableau ->
                    (0 until tableau.length()).mapNotNull { i -> tableau.optJSONObject(i)?.let(::lireErreur) }
                }.orEmpty(),
            )
        } catch (e: SocketTimeoutException) {
            ResultatInventaire.Injoignable("Pas de réponse après ${delai / 1000} s.")
        } catch (e: IOException) {
            ResultatInventaire.Injoignable(e.message ?: "Serveur injoignable.")
        } finally {
            connexion?.disconnect()
        }
    }

    private fun lireInventaire(objet: JSONObject): InventaireDistant? = try {
        InventaireDistant(
            id = objet.getLong("id"),
            nom = texte(objet, "nom"),
            mode = texte(objet, "mode"),
            etat = objet.getString("etat"),
            emplacementId = if (objet.isNull("emplacement_id")) null else objet.optLong("emplacement_id"),
            emplacement = texte(objet, "emplacement"),
            ouvertPar = texte(objet, "ouvert_par"),
            ouvertLe = texte(objet, "ouvert_le"),
        )
    } catch (e: JSONException) {
        null
    }

    private fun lireErreur(objet: JSONObject) = ErreurComptage(
        idProduitOdoo = if (objet.isNull("id_produit_odoo")) null else objet.optLong("id_produit_odoo"),
        codeProduit = texte(objet, "code_produit"),
        lot = texte(objet, "lot"),
        message = objet.optString("message"),
    )

    private fun texte(objet: JSONObject, cle: String): String? =
        if (objet.isNull(cle)) null else objet.optString(cle).takeIf { it.isNotBlank() }

    private companion object {
        const val DELAI_CONNEXION_MS = 5_000

        /** odoo-api lit puis écrit les lignes du document dans Odoo, une à une. */
        const val DELAI_ECRITURE_MS = 120_000

        /** Lecture du document et de ses lignes. */
        const val DELAI_LECTURE_MS = 60_000
    }
}
