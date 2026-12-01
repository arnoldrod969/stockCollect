package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.remote.InventaireDistant
import com.jdcosmetics.stockcollect.data.remote.ResultatInventaire
import com.jdcosmetics.stockcollect.util.DateUtils

/**
 * Ce que décide la tablette au démarrage d'un inventaire Odoo (TASK-34.3) : une session naît
 * rattachée à l'inventaire de son emplacement — celui en cours, que l'on rejoint dans son mode, ou
 * un nouveau, partiel ou complet. Sans réseau, pas de création (décision utilisateur) : la session
 * doit compter dans le même document que les autres tablettes dès le départ.
 *
 * Fonctions pures, testées en JVM (`OuvertureInventaireTest`).
 */
object OuvertureInventaire {

    /** Ce qu'il faut faire de la réponse de `POST /inventaires`. */
    sealed class Decision {
        /** Créer la session locale, rattachée à [inventaire] et dans son mode. */
        data class Rattacher(val inventaire: InventaireDistant) : Decision()

        /**
         * Le serveur a rendu un autre inventaire que celui que l'utilisateur a accepté : quelqu'un
         * vient d'en ouvrir un, peut-être dans l'autre mode. Ne rien créer, montrer celui-là.
         */
        data class Changement(val inventaire: InventaireDistant, val message: String) : Decision()

        data class Refus(val message: String) : Decision()
    }

    /**
     * @param attendu l'id de l'inventaire en cours que l'utilisateur a choisi de rejoindre, ou
     * `null` s'il en crée un (aucun n'était en cours à la consultation).
     */
    fun decision(resultat: ResultatInventaire, attendu: Long?): Decision = when (resultat) {
        is ResultatInventaire.Ok -> {
            val inventaire = resultat.inventaire
            when {
                // Créé (201) : aucun n'était en cours. Si l'utilisateur voulait rejoindre, celui
                // qu'il visait vient d'être fermé ; le nouveau est dans le mode qu'il a accepté.
                !resultat.rejoint -> Decision.Rattacher(inventaire)
                inventaire.id == attendu -> Decision.Rattacher(inventaire)
                else -> Decision.Changement(inventaire, messageChangement(inventaire))
            }
        }
        else -> Decision.Refus(messageRefus(resultat))
    }

    /** Un inventaire vient d'être ouvert sur l'emplacement pendant que l'utilisateur choisissait. */
    fun messageChangement(inventaire: InventaireDistant): String =
        "Un inventaire vient d'être ouvert sur cet emplacement${parQui(inventaire)} : " +
            "${libelleMode(inventaire).lowercase()}. Vous pouvez le rejoindre ; la session n'a pas " +
            "été créée."

    /** Pourquoi la session ne peut pas naître : la consultation ou l'ouverture ont échoué. */
    fun messageRefus(resultat: ResultatInventaire): String = when (resultat) {
        is ResultatInventaire.Injoignable, is ResultatInventaire.UrlInvalide ->
            "Pas de connexion au serveur. Un inventaire Odoo se démarre en ligne, pour que vos " +
                "comptages rejoignent dès le départ ceux des autres tablettes. Vérifiez que la " +
                "tablette est sur le WiFi de l'entrepôt, puis réessayez." + detail(resultat)
        is ResultatInventaire.Indisponible ->
            "Odoo ne répond pas au serveur pour le moment. Réessayez dans quelques minutes." +
                detail(resultat)
        is ResultatInventaire.NonAutorise ->
            "Votre compte Odoo n'a pas accès à cet emplacement. Faites-le ajouter dans Odoo, ou " +
                "choisissez un autre emplacement dans Réglages." + detail(resultat)
        is ResultatInventaire.CleRefusee ->
            "Votre connexion Odoo a expiré. Reconnectez-vous avec votre compte Odoo, puis " +
                "réessayez." + detail(resultat)
        is ResultatInventaire.ConfigurationServeur ->
            "Le serveur Odoo est mal configuré. Ni le WiFi ni la tablette ne sont en cause : " +
                "prévenez le service informatique." + detail(resultat)
        is ResultatInventaire.Clos ->
            "L'inventaire en cours vient d'être fermé dans Odoo. Réessayez : un nouvel inventaire " +
                "pourra être ouvert."
        else ->
            "Le serveur a refusé d'ouvrir l'inventaire. Réessayez ; si cela se reproduit, " +
                "prévenez le service informatique." + detail(resultat)
    }

    /** « Inventaire partiel », « Inventaire complet » ; partiel quand le serveur ne le dit pas. */
    fun libelleMode(inventaire: InventaireDistant): String =
        ModeInventaire.label(modeDe(inventaire)) ?: "Inventaire partiel"

    /** Le mode d'un inventaire rejoint : le sien, jamais un choix de la tablette. */
    fun modeDe(inventaire: InventaireDistant): String =
        if (inventaire.mode == ModeInventaire.COMPLET) ModeInventaire.COMPLET else ModeInventaire.PARTIEL

    /**
     * La carte « Rejoindre » : qui l'a ouvert et quand, qui y compte déjà.
     * « Ouvert par Awa le 01/12/2026 09:00. Y comptent déjà : Awa, Paul. »
     */
    fun description(inventaire: InventaireDistant): String = buildString {
        append("Ouvert")
        inventaire.ouvertPar?.takeIf { it.isNotBlank() }?.let { append(" par $it") }
        inventaire.ouvertLe?.takeIf { it.isNotBlank() }?.let { append(" le ${DateUtils.toDisplay(it)}") }
        append(".")
        if (inventaire.participants.isNotEmpty()) {
            append(" Y comptent déjà : ${inventaire.participants.joinToString(", ")}.")
        }
        append(" Vos comptages s'ajoutent aux leurs dans le même document Odoo.")
    }

    /** Les autres documents Odoo ouverts sur l'emplacement : signalés, jamais touchés. */
    fun messageAutresDocuments(autres: List<String>): String? = when (autres.size) {
        0 -> null
        1 -> "Un autre document d'inventaire est ouvert dans Odoo sur cet emplacement " +
            "(« ${autres[0]} ») : StockCollect n'y touche pas."
        else -> "${autres.size} autres documents d'inventaire sont ouverts dans Odoo sur cet " +
            "emplacement : StockCollect n'y touche pas."
    }

    private fun parQui(inventaire: InventaireDistant): String =
        inventaire.ouvertPar?.takeIf { it.isNotBlank() }?.let { " par $it" }.orEmpty()

    private fun detail(resultat: ResultatInventaire): String {
        val texte = when (resultat) {
            is ResultatInventaire.Injoignable -> resultat.detail
            is ResultatInventaire.UrlInvalide -> resultat.detail
            is ResultatInventaire.Indisponible -> resultat.detail
            is ResultatInventaire.NonAutorise -> resultat.detail
            is ResultatInventaire.CleRefusee -> resultat.detail
            is ResultatInventaire.ConfigurationServeur -> resultat.detail
            is ResultatInventaire.Conflit -> resultat.detail
            is ResultatInventaire.Inconnu -> resultat.detail
            is ResultatInventaire.Invalide -> resultat.detail
            is ResultatInventaire.ReponseInattendue -> resultat.detail
            else -> ""
        }
        return if (texte.isBlank()) "" else "\n\n$texte"
    }
}
