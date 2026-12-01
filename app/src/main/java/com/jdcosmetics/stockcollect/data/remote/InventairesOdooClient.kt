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

    /**
     * `POST /inventaires` : crée l'inventaire de l'emplacement, ou rend celui déjà en cours (409).
     * Avec [documentId] (TASK-35), rejoint ce document ouvert dans Odoo web, dans son mode à lui.
     */
    suspend fun creerOuRejoindre(emplacementId: Long, mode: String, documentId: Long? = null): ResultatInventaire {
        val corps = JSONObject().apply {
            put("emplacement_id", emplacementId)
            if (documentId != null) put("document_id", documentId) else put("mode", mode)
        }
        return appeler("POST", ReponsesInventaires.CHEMIN, corps, DELAI_ECRITURE_MS)
    }

    /** `PUT /inventaires/<id>/sessions/<uuid>` : les totaux de la session, qui remplacent sa part. */
    suspend fun envoyerComptages(inventaireId: Long, sessionId: String, corps: JSONObject): ResultatInventaire =
        appeler("PUT", ReponsesInventaires.cheminSession(inventaireId, sessionId), corps, DELAI_ECRITURE_MS)

    /**
     * `POST /inventaires/<id>/conflits` (TASK-34.4) : le choix explicite de l'utilisateur sur une
     * ligne en conflit avec Odoo web — garder la valeur d'Odoo, ou y écrire le total des tablettes.
     */
    suspend fun resoudreConflit(
        inventaireId: Long,
        sessionId: String?,
        idProduitOdoo: Long,
        lot: String?,
        choix: String,
        /** Un sous-emplacement de l'inventaire (TASK-34.8) ; null : celui de l'inventaire. */
        emplacementId: Long? = null,
    ): ResultatInventaire {
        val corps = JSONObject().apply {
            put("id_produit_odoo", idProduitOdoo)
            put("lot", lot ?: JSONObject.NULL)
            put("choix", choix)
            if (sessionId != null) put("session_id", sessionId)
            if (emplacementId != null) put("emplacement_id", emplacementId)
        }
        return appeler("POST", ReponsesInventaires.cheminConflits(inventaireId), corps, DELAI_ECRITURE_MS)
    }

    /** `GET /inventaires/<id>?session_id=` : l'état du document et ses lignes. */
    suspend fun consulter(inventaireId: Long, sessionId: String?): ResultatInventaire =
        appeler("GET", ReponsesInventaires.cheminInventaire(inventaireId, sessionId), null, DELAI_LECTURE_MS)

    /**
     * `GET /inventaires?emplacement=` (TASK-34.3) : l'inventaire StockCollect en cours sur
     * l'emplacement, ou aucun, et les autres documents Odoo ouverts dessus.
     */
    suspend fun consulterEmplacement(emplacementId: Long): ConsultationEmplacement =
        when (val r = echanger("GET", ReponsesInventaires.cheminEmplacement(emplacementId), null, DELAI_LECTURE_MS)) {
            is Echange.Echoue -> ConsultationEmplacement.Echec(r.resultat)
            is Echange.Recu -> ReponsesInventaires.emplacement(
                code = r.code,
                detail = lireDetailApi(r.texte),
                inventaire = r.objet?.optJSONObject("inventaire")?.let(::lireInventaire),
                autres = lireDocuments(r.objet).orEmpty(),
            )
        }

    private suspend fun appeler(
        methode: String,
        chemin: String,
        corps: JSONObject?,
        delai: Int,
    ): ResultatInventaire = when (val r = echanger(methode, chemin, corps, delai)) {
        is Echange.Echoue -> r.resultat
        is Echange.Recu -> ReponsesInventaires.resultat(
            code = r.code,
            detail = lireDetailApi(r.texte),
            inventaire = r.objet?.optJSONObject("inventaire")?.let(::lireInventaire),
            etatRefus = r.objet?.optString("etat")?.takeIf { it.isNotBlank() },
            erreurs = r.objet?.optJSONArray("erreurs")?.let { tableau ->
                (0 until tableau.length()).mapNotNull { i -> tableau.optJSONObject(i)?.let(::lireErreur) }
            }.orEmpty(),
            lignes = r.objet?.optJSONArray("lignes")?.let { tableau ->
                (0 until tableau.length()).mapNotNull { i -> tableau.optJSONObject(i)?.let(::lireLigne) }
            },
            documents = lireDocuments(r.objet),
        )
    }

    /** `autres_documents` : les documents ouverts dans Odoo sur l'emplacement ; null s'il n'y est pas. */
    private fun lireDocuments(objet: JSONObject?): List<DocumentOdooOuvert>? =
        objet?.optJSONArray("autres_documents")?.let { tableau ->
            (0 until tableau.length()).mapNotNull { i ->
                tableau.optJSONObject(i)?.takeIf { it.has("id") }?.let { d ->
                    DocumentOdooOuvert(
                        id = d.optLong("id"),
                        nom = texte(d, "nom") ?: "Document ${d.optLong("id")}",
                        etat = texte(d, "etat"),
                        creePar = texte(d, "cree_par"),
                        creeLe = texte(d, "cree_le"),
                        mode = texte(d, "mode"),
                        preremplissage = texte(d, "preremplissage"),
                        rejoignable = d.optBoolean("rejoignable", false),
                        raison = texte(d, "raison"),
                        connu = d.has("rejoignable"),
                    )
                }
            }
        }

    /** Une réponse HTTP lue (code, corps, objet JSON s'il se lit), ou l'échec avant toute réponse. */
    private sealed class Echange {
        class Recu(val code: Int, val texte: String, val objet: JSONObject?) : Echange()
        class Echoue(val resultat: ResultatInventaire) : Echange()
    }

    private suspend fun echanger(
        methode: String,
        chemin: String,
        corps: JSONObject?,
        delai: Int,
    ): Echange = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(parametres.urlApi, chemin))
        } catch (e: MalformedURLException) {
            return@withContext Echange.Echoue(
                ResultatInventaire.UrlInvalide("Adresse du serveur illisible. Vérifiez les Paramètres.")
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
            Echange.Recu(code, texte, runCatching { JSONObject(texte) }.getOrNull())
        } catch (e: SocketTimeoutException) {
            Echange.Echoue(ResultatInventaire.Injoignable("Pas de réponse après ${delai / 1000} s."))
        } catch (e: IOException) {
            Echange.Echoue(ResultatInventaire.Injoignable(e.message ?: "Serveur injoignable."))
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
            participants = objet.optJSONArray("participants")?.let { tableau ->
                (0 until tableau.length()).mapNotNull { i ->
                    tableau.optJSONObject(i)?.let { texte(it, "utilisateur") ?: texte(it, "tablette") }
                }.distinct()
            }.orEmpty(),
            preparation = objet.optJSONObject("preparation")?.let { p ->
                PreparationDocument(
                    lignesAttendues = if (p.isNull("lignes_attendues")) null else p.optInt("lignes_attendues"),
                    lignesPosees = p.optInt("lignes_posees", 0),
                    finie = p.optBoolean("finie", true),
                )
            },
            rejoint = objet.optBoolean("rejoint", false),
            preremplissage = texte(objet, "preremplissage"),
        )
    } catch (e: JSONException) {
        null
    }

    private fun lireLigne(objet: JSONObject): LigneDocument? {
        if (objet.isNull("id_produit_odoo")) return null
        return LigneDocument(
            idProduitOdoo = objet.optLong("id_produit_odoo"),
            produit = texte(objet, "produit"),
            codeProduit = texte(objet, "code_produit"),
            lot = texte(objet, "lot"),
            emplacementId = if (objet.isNull("emplacement_id")) null else objet.optLong("emplacement_id"),
            emplacement = texte(objet, "emplacement"),
            theorique = nombre(objet, "theorique"),
            compte = nombre(objet, "compte"),
            ecart = nombre(objet, "ecart"),
            compteTablettes = nombre(objet, "compte_tablettes"),
            part = nombre(objet, "part"),
            prefill = objet.optBoolean("prefill", false),
            conflit = objet.optJSONObject("conflit")?.let { c ->
                texte(c, "nature")?.let { nature ->
                    ConflitLigne(
                        nature = nature,
                        valeurOdoo = nombre(c, "valeur_odoo"),
                        valeurTablettes = nombre(c, "valeur_tablettes"),
                        modifiePar = texte(c, "modifie_par"),
                        modifieLe = texte(c, "modifie_le"),
                    )
                }
            },
            baseOdoo = nombre(objet, "base_odoo"),
        )
    }

    /** Un nombre JSON, ou un nombre écrit en texte (odoo-api sérialise des Decimal) ; null sinon. */
    private fun nombre(objet: JSONObject, cle: String): Double? {
        if (!objet.has(cle) || objet.isNull(cle)) return null
        return when (val v = objet.opt(cle)) {
            is Number -> v.toDouble()
            is String -> v.toDoubleOrNull()
            else -> null
        }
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
