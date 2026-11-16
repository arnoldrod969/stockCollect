package com.jdcosmetics.stockcollect.data.remote

import java.net.HttpURLConnection

/** Le compte Odoo du magasinier, tel que `POST /connexion` d'odoo-api le rend (TASK-33.2). */
data class UtilisateurOdooDistant(val id: Long, val login: String, val nom: String)

/**
 * Une connexion ouverte : le jeton à envoyer en `Authorization: Bearer`, sa date d'expiration
 * (ISO, heure du serveur, `null` si absente) et le compte.
 */
data class ConnexionDistante(
    val jeton: String,
    val expireLe: String?,
    val utilisateur: UtilisateurOdooDistant,
)

/** Un emplacement interne Odoo (`stock.location`) : `nom` est son nom complet (`WH/STOCK`). */
data class EmplacementDistant(val id: Long, val nom: String)

/**
 * Un entrepôt autorisé pour le compte, avec ses emplacements internes (`GET /entrepots`).
 * [emplacementPrincipalId] : l'emplacement de stock de l'entrepôt, proposé en premier.
 */
data class EntrepotDistant(
    val id: Long,
    val code: String,
    val nom: String,
    val emplacementPrincipalId: Long?,
    val emplacements: List<EmplacementDistant>,
)

/**
 * Résultat de `POST /connexion`. Les refus sont distingués parce qu'ils appellent des gestes
 * différents : retaper son mot de passe, attendre, ou demander à l'informatique de cocher ses
 * entrepôts dans Odoo.
 */
sealed class ResultatConnexion {
    data class Ok(val connexion: ConnexionDistante) : ResultatConnexion()

    /** `401` : identifiant ou mot de passe Odoo incorrect. */
    data class Refusee(val detail: String) : ResultatConnexion()

    /**
     * `403` : le compte est reconnu mais ne peut pas inventorier — aucun entrepôt coché, compte
     * portail, ou champ des entrepôts absent dans Odoo. Le texte du serveur dit lequel.
     */
    data class NonAutorisee(val detail: String) : ResultatConnexion()

    /** `429` : trop d'essais ratés depuis cette tablette, il faut attendre. */
    data class TropDEssais(val detail: String) : ResultatConnexion()

    /** `400`, `422` : la requête elle-même est refusée (champ manquant). */
    data class Invalide(val detail: String) : ResultatConnexion()

    /** `503` : odoo-api ne joint pas Odoo. Se réessaie. */
    data class Indisponible(val detail: String) : ResultatConnexion()

    data class Injoignable(val detail: String) : ResultatConnexion()
    data class UrlInvalide(val detail: String) : ResultatConnexion()
    data class ReponseInattendue(val code: Int, val detail: String) : ResultatConnexion()
}

/** Correspondance code HTTP → résultat de `POST /connexion`, pure et testée en JVM. */
object ReponsesConnexion {

    private const val HTTP_UNPROCESSABLE = 422
    private const val HTTP_TROP_DE_REQUETES = 429

    const val MESSAGE_REFUSEE = "Identifiant ou mot de passe Odoo incorrect."
    const val MESSAGE_TROP_D_ESSAIS =
        "Trop d'essais de connexion depuis cette tablette. Patientez 15 minutes avant de réessayer."

    /**
     * [connexion] est `null` quand un `200` n'a pas pu être lu : sans jeton, rien ne marcherait
     * ensuite, ce n'est donc pas un succès.
     */
    fun connexion(code: Int, detail: DetailApi?, connexion: ConnexionDistante?): ResultatConnexion {
        val texte = ReponsesNirgescom.message(detail)
        return when (code) {
            HttpURLConnection.HTTP_OK ->
                if (connexion != null) ResultatConnexion.Ok(connexion)
                else ResultatConnexion.ReponseInattendue(code, "Réponse illisible.")
            HttpURLConnection.HTTP_UNAUTHORIZED -> ResultatConnexion.Refusee(MESSAGE_REFUSEE)
            HttpURLConnection.HTTP_FORBIDDEN ->
                ResultatConnexion.NonAutorisee(texte ?: "Ce compte Odoo ne peut pas inventorier.")
            HTTP_TROP_DE_REQUETES -> ResultatConnexion.TropDEssais(MESSAGE_TROP_D_ESSAIS)
            HttpURLConnection.HTTP_BAD_REQUEST, HTTP_UNPROCESSABLE ->
                ResultatConnexion.Invalide(texte ?: "Requête de connexion refusée.")
            HttpURLConnection.HTTP_UNAVAILABLE ->
                ResultatConnexion.Indisponible(texte ?: "Odoo injoignable.")
            else -> ResultatConnexion.ReponseInattendue(code, texte.orEmpty())
        }
    }

    /**
     * Chemin de `GET /catalog` pour le catalogue Odoo : avec `?emplacement=<id>` quand un
     * emplacement est choisi, pour recevoir ses lots ; sans, le serveur prend celui du magasin
     * de la clé d'API (ou aucun, avec un jeton).
     */
    fun cheminCatalogue(emplacementId: Long?): String =
        if (emplacementId != null) "/api/catalog?emplacement=$emplacementId" else "/api/catalog"
}
