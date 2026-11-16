package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.remote.EmplacementDistant
import com.jdcosmetics.stockcollect.data.remote.EntrepotDistant
import com.jdcosmetics.stockcollect.data.remote.ResultatConnexion
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.data.remote.ResultatSante
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

/**
 * Où en est la tablette avec son compte Odoo (TASK-33.2) :
 * - [CONNEXION] : se connecter (premier lancement, jeton absent ou expiré) ;
 * - [EMPLACEMENT] : choisir l'entrepôt et l'emplacement à inventorier ;
 * - [PRETE] : l'app s'ouvre normalement.
 */
enum class EtapeConnexion { CONNEXION, EMPLACEMENT, PRETE }

/**
 * Décisions pures de la connexion par compte Odoo, testées en JVM (`ConnexionOdooTest`).
 *
 * Une tablette déjà réglée sur Nirgescom (clé d'API) n'est pas concernée : elle reste [PRETE],
 * son fonctionnement ne change pas. Seules une tablette neuve et une tablette réglée sur
 * odoo-api passent par la connexion.
 */
object ConnexionOdoo {

    fun etape(
        urlApi: String,
        systeme: String,
        jeton: String,
        expireLe: String,
        emplacementId: Long?,
        changementDemande: Boolean,
        maintenant: LocalDateTime,
    ): EtapeConnexion = when {
        urlApi.isBlank() -> EtapeConnexion.CONNEXION
        systeme != Catalogue.ODOO -> EtapeConnexion.PRETE
        !jetonValide(jeton, expireLe, maintenant) -> EtapeConnexion.CONNEXION
        emplacementId == null || changementDemande -> EtapeConnexion.EMPLACEMENT
        else -> EtapeConnexion.PRETE
    }

    /**
     * Un jeton présent et pas encore expiré à l'horloge de la tablette. Une date illisible ne
     * l'invalide pas : le serveur, lui, répondra `401` s'il n'en veut plus.
     */
    fun jetonValide(jeton: String, expireLe: String, maintenant: LocalDateTime): Boolean {
        if (jeton.isBlank()) return false
        if (expireLe.isBlank()) return true
        return try {
            LocalDateTime.parse(expireLe).isAfter(maintenant)
        } catch (e: DateTimeParseException) {
            true
        }
    }

    /**
     * Les emplacements d'un entrepôt dans l'ordre de la liste : l'emplacement principal
     * (celui du stock de l'entrepôt) d'abord, les autres par nom ; filtrés par [recherche]
     * (sans tenir compte de la casse) quand elle n'est pas vide.
     */
    fun emplacementsAffiches(entrepot: EntrepotDistant, recherche: String): List<EmplacementDistant> {
        val filtre = recherche.trim()
        val tries = entrepot.emplacements.sortedWith(
            compareBy<EmplacementDistant> { it.id != entrepot.emplacementPrincipalId }.thenBy { it.nom }
        )
        return if (filtre.isEmpty()) tries else tries.filter { it.nom.contains(filtre, ignoreCase = true) }
    }

    /** Le nom court d'un emplacement : sans le préfixe de l'entrepôt (`WH/STOCK` → `STOCK`). */
    fun nomCourt(emplacement: EmplacementDistant, entrepot: EntrepotDistant): String =
        emplacement.nom.removePrefix(entrepot.code + "/").ifBlank { emplacement.nom }

    const val MESSAGE_SERVEUR_NIRGESCOM =
        "Ce serveur est Nirgescom. Pour le moment, StockCollect se connecte uniquement à Odoo : " +
            "vérifiez l'adresse (celle d'odoo-api, par exemple http://192.168.1.10:8000)."

    const val MESSAGE_LOGIN_VIDE = "Renseignez votre identifiant Odoo."
    const val MESSAGE_MOT_DE_PASSE_VIDE = "Renseignez votre mot de passe Odoo."

    const val MESSAGE_SANS_ENTREPOT =
        "Aucun entrepôt n'est autorisé pour votre compte. Demandez au service informatique de " +
            "cocher vos entrepôts dans « Entrepôts d'inventaire », sur votre fiche utilisateur Odoo."

    /** Pourquoi le test de l'adresse empêche la connexion, `null` si c'est bien odoo-api. */
    fun problemeSante(sante: ResultatSante): String? = when (sante) {
        is ResultatSante.Ok ->
            if (sante.systeme == Catalogue.ODOO) null else MESSAGE_SERVEUR_NIRGESCOM
        is ResultatSante.UrlInvalide -> sante.detail
        is ResultatSante.Injoignable ->
            "Serveur injoignable. Vérifiez l'adresse et que la tablette est sur le WiFi du " +
                "magasin.\n\n${sante.detail}"
        is ResultatSante.ApiSansBase ->
            "Le serveur répond mais ne joint pas sa base. Réessayez plus tard ; si cela dure, " +
                "prévenez le service informatique."
        is ResultatSante.ReponseInattendue ->
            "Réponse inattendue du serveur (HTTP ${sante.code}). Vérifiez l'adresse."
    }

    /** Le message d'un refus de connexion ; `null` pour un succès. */
    fun messageConnexion(resultat: ResultatConnexion): String? = when (resultat) {
        is ResultatConnexion.Ok -> null
        is ResultatConnexion.Refusee -> resultat.detail
        is ResultatConnexion.NonAutorisee -> resultat.detail
        is ResultatConnexion.TropDEssais -> resultat.detail
        is ResultatConnexion.Invalide -> resultat.detail
        is ResultatConnexion.Indisponible ->
            "Le serveur ne joint pas Odoo pour le moment. Réessayez dans un instant.\n\n${resultat.detail}"
        is ResultatConnexion.Injoignable ->
            "Serveur injoignable. Vérifiez le WiFi et réessayez.\n\n${resultat.detail}"
        is ResultatConnexion.UrlInvalide -> resultat.detail
        is ResultatConnexion.ReponseInattendue ->
            "Réponse inattendue du serveur (HTTP ${resultat.code}). ${resultat.detail}".trim()
    }

    /** Le message d'un échec de `GET /entrepots`. */
    fun messageEntrepots(resultat: ResultatReferentiel<*>): String = when (resultat) {
        is ResultatReferentiel.Ok, ResultatReferentiel.Inchange -> ""
        is ResultatReferentiel.CleRefusee ->
            "Votre connexion a expiré. Reconnectez-vous avec votre compte Odoo."
        is ResultatReferentiel.NonAutorise -> resultat.detail
        is ResultatReferentiel.Indisponible ->
            "Le serveur ne joint pas Odoo pour le moment. Réessayez dans un instant."
        is ResultatReferentiel.Injoignable ->
            "Serveur injoignable. Vérifiez le WiFi et réessayez.\n\n${resultat.detail}"
        is ResultatReferentiel.UrlInvalide -> resultat.detail
        is ResultatReferentiel.ParametreRefuse -> resultat.detail
        is ResultatReferentiel.ConfigurationServeur ->
            "Erreur du serveur : prévenez le service informatique.\n\n${resultat.detail}"
        is ResultatReferentiel.ReponseInattendue ->
            "Réponse inattendue du serveur (HTTP ${resultat.code}). ${resultat.detail}".trim()
    }
}
