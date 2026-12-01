package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.PreremplissageOdoo
import com.jdcosmetics.stockcollect.data.remote.DocumentOdooOuvert
import com.jdcosmetics.stockcollect.data.remote.InventaireDistant
import com.jdcosmetics.stockcollect.data.remote.ResultatInventaire
import com.jdcosmetics.stockcollect.util.DateUtils

/**
 * Ce que décide la tablette au démarrage d'un inventaire Odoo (TASK-34.3) : une session naît
 * rattachée à l'inventaire de son emplacement — celui en cours, que l'on rejoint dans son mode, ou
 * un nouveau, partiel ou complet. Sans réseau, pas de création (décision utilisateur) : la session
 * doit compter dans le même document que les autres tablettes dès le départ.
 *
 * TASK-35 : un document ouvert dans Odoo web sur l'emplacement se rejoint aussi ; tant qu'il y en
 * a un, aucun inventaire ne se crée (décision utilisateur) — seulement le rejoindre.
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

        /** Un document est ouvert dans Odoo (TASK-35) : rien n'est créé, [documents] se rejoignent. */
        data class DocumentsOuverts(val documents: List<DocumentOdooOuvert>, val message: String) : Decision()
    }

    /**
     * @param attendu l'id de l'inventaire en cours (ou du document Odoo web, TASK-35) que
     * l'utilisateur a choisi de rejoindre, ou `null` s'il en crée un (aucun n'était en cours à la
     * consultation).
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
        is ResultatInventaire.DocumentsOuverts ->
            if (resultat.documents.isEmpty()) Decision.Refus(messageRefus(resultat))
            else Decision.DocumentsOuverts(resultat.documents, messageDocumentsOuverts(resultat.documents))
        else -> Decision.Refus(messageRefus(resultat))
    }

    /** Il faut rejoindre (TASK-35) : le serveur le sait et au moins un document est ouvert. */
    fun doitRejoindre(documents: List<DocumentOdooOuvert>): Boolean = documents.any { it.connu }

    /** Le refus de créer quand un document est ouvert dans Odoo : le rejoindre. */
    fun messageDocumentsOuverts(documents: List<DocumentOdooOuvert>): String {
        val premier = documents.first()
        val nom = if (documents.size == 1) "« ${premier.nom} »" else "${documents.size} documents"
        return if (documents.any { it.rejoignable }) {
            "Un inventaire est ouvert dans Odoo sur cet emplacement ($nom) : on ne peut que le " +
                "rejoindre. Choisissez-le dans la liste ; la session n'a pas été créée."
        } else {
            "Un inventaire est ouvert dans Odoo sur cet emplacement ($nom), mais il ne peut pas " +
                "être rejoint depuis la tablette${premier.raison?.let { " : ${it.trimEnd('.')}" }.orEmpty()}. " +
                "Voyez avec la personne qui l'a ouvert ; la session n'a pas été créée."
        }
    }

    /** « Rejoindre « Inventaire décembre » ». */
    fun titreDocument(document: DocumentOdooOuvert): String = "Rejoindre « ${document.nom} »"

    /** Le mode du document Odoo web : le sien, jamais un choix de la tablette. */
    fun modeDocument(document: DocumentOdooOuvert): String =
        if (document.mode == ModeInventaire.COMPLET) ModeInventaire.COMPLET else ModeInventaire.PARTIEL

    /**
     * « Ouvert dans Odoo par Awa le 01/12/2026 07:00. Inventaire complet : une ligne par article
     * de l'emplacement, Compté pré-rempli avec le stock. Vos comptages… »
     */
    fun descriptionDocument(document: DocumentOdooOuvert): String = buildString {
        append("Ouvert dans Odoo")
        document.creePar?.takeIf { it.isNotBlank() }?.let { append(" par $it") }
        document.creeLe?.takeIf { it.isNotBlank() }?.let { append(" le ${DateUtils.toDisplay(it)}") }
        append(". ")
        append(
            when {
                modeDocument(document) == ModeInventaire.PARTIEL ->
                    "Inventaire partiel : seuls les articles comptés y entrent."
                document.preremplissage == PreremplissageOdoo.ZERO ->
                    "Inventaire complet : une ligne par article de l'emplacement, Compté pré-rempli à 0."
                else -> "Inventaire complet : une ligne par article de l'emplacement, Compté pré-rempli avec le stock."
            }
        )
        if (document.rejoignable) {
            append(" Ce qui y est déjà saisi reste ; un article compté des deux côtés vous sera soumis.")
        }
    }

    /** Sous la carte : pourquoi on ne peut pas le rejoindre, ou ce que devient un article non compté. */
    fun avertissementDocument(document: DocumentOdooOuvert): String? = when {
        !document.rejoignable -> document.raison ?: "Ce document ne peut pas être rejoint depuis la tablette."
        modeDocument(document) == ModeInventaire.COMPLET -> PreremplissageOdoo.nonCompte(document.preremplissage)
        else -> null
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
        is ResultatInventaire.DocumentsOuverts ->
            "Un inventaire est ouvert dans Odoo sur cet emplacement : rejoignez-le." + detail(resultat)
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
        append(if (inventaire.rejoint) "Ouvert dans Odoo" else "Ouvert")
        inventaire.ouvertPar?.takeIf { it.isNotBlank() }?.let { append(" par $it") }
        inventaire.ouvertLe?.takeIf { it.isNotBlank() }?.let { append(" le ${DateUtils.toDisplay(it)}") }
        append(".")
        if (inventaire.participants.isNotEmpty()) {
            append(" Y comptent déjà : ${inventaire.participants.joinToString(", ")}.")
        }
        append(" Vos comptages s'ajoutent aux leurs dans le même document Odoo.")
    }

    /** Sous la carte « Rejoindre » d'un inventaire complet : ce que devient un article non compté. */
    fun avertissementInventaire(inventaire: InventaireDistant): String =
        "Inventaire complet : toute la liste de l'emplacement, comme Odoo. " +
            PreremplissageOdoo.nonCompte(inventaire.preremplissage)

    /** Les autres documents Odoo ouverts sur l'emplacement : signalés, jamais touchés. */
    fun messageAutresDocuments(autres: List<DocumentOdooOuvert>): String? = when (autres.size) {
        0 -> null
        1 -> "Un autre document d'inventaire est ouvert dans Odoo sur cet emplacement " +
            "(« ${autres[0].nom} ») : StockCollect n'y touche pas."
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
            is ResultatInventaire.DocumentsOuverts -> resultat.detail
            is ResultatInventaire.Inconnu -> resultat.detail
            is ResultatInventaire.Invalide -> resultat.detail
            is ResultatInventaire.ReponseInattendue -> resultat.detail
            else -> ""
        }
        return if (texte.isBlank()) "" else "\n\n$texte"
    }
}
