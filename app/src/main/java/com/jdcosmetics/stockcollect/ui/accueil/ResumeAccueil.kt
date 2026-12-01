package com.jdcosmetics.stockcollect.ui.accueil

import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import com.jdcosmetics.stockcollect.util.DateUtils
import java.util.Locale

/**
 * Décisions et textes de l'Accueil (TASK-25). Fonctions pures, testées en JVM (`ResumeAccueilTest`) :
 * le ViewModel lit la base et appelle `SyncService`, ce fichier décide quoi montrer et quoi dire.
 */
object ResumeAccueil {

    /**
     * Une session « à envoyer » : clôturée ou exportée (l'export CSV n'est qu'un repli), pas encore
     * reçue par Nirgescom, **et envoyable** — un type accepté par le contrat et un dépôt connu.
     *
     * Les anciennes sessions `ENTREE` / `SORTIE` et celles collectées avant le réglage d'un dépôt ne
     * pourront jamais partir (`SyncService` les refuse sans rien tenter) : les compter ici laisserait
     * un « à envoyer » que rien ne peut vider. Elles restent dans Sessions, exportables en CSV.
     */
    fun estAEnvoyer(session: SessionEntity, partagesNonEnvoyes: Set<Long> = emptySet()): Boolean =
        if (InventairePartage.concerne(session)) {
            // Inventaire Odoo partagé (TASK-34.2) : ouvert, avec des comptages pas encore transmis.
            session.statut == StatutSession.BROUILLON && session.idSession in partagesNonEnvoyes
        } else {
            (session.statut == StatutSession.CLOTUREE || session.statut == StatutSession.EXPORTEE) &&
                session.statutSync != StatutSync.SYNCHRONISEE &&
                session.typeOperation in ValidationEnvoi.TYPES_ENVOYABLES &&
                !session.lieu.isNullOrBlank()
        }

    /** Les sessions à envoyer, dans l'ordre reçu (la requête trie de la plus ancienne à la plus récente). */
    fun sessionsAEnvoyer(
        sessions: List<SessionEntity>,
        partagesNonEnvoyes: Set<Long> = emptySet(),
    ): List<SessionEntity> = sessions.filter { estAEnvoyer(it, partagesNonEnvoyes) }

    /** Libellé du chiffre clé du bandeau : « session à envoyer » (0 ou 1), « sessions à envoyer ». */
    fun libelleChiffreCle(nombre: Int): String = if (nombre < 2) "session à envoyer" else "sessions à envoyer"

    /**
     * Sous-titre du bandeau : le dépôt (ou l'emplacement Odoo) et, connecté avec un compte Odoo,
     * le nom du magasinier (TASK-33.2) — « WH/MAGASIN CENTRAL PF · Awa Diallo ».
     */
    fun sousTitre(magasinLibelle: String, utilisateur: String): String =
        listOf(magasinLibelle.ifBlank { "Aucun dépôt réglé" }, utilisateur)
            .filter { it.isNotBlank() }
            .joinToString(" · ")

    /** « Inventaire · 18/10/2026 », « Pré-commande · Mme A. Diallo ». */
    fun titreSession(session: SessionEntity): String {
        val type = libelleSession(session)
        val client = session.nomClient?.takeIf { it.isNotBlank() }
        return if (session.typeOperation == TypeOperation.COMMANDE && client != null) {
            "$type · $client"
        } else {
            "$type · ${DateUtils.toDisplayDate(session.dateHeureDebut)}"
        }
    }

    /**
     * Ligne secondaire : le numéro de pré-commande (la référence que le client donne en caisse),
     * sinon le statut et le nombre de lignes.
     */
    fun detailSession(session: SessionEntity): String {
        val numero = session.numDocument?.takeIf { it.isNotBlank() }
        if (numero != null) return numero
        val statut = when {
            InventairePartage.concerne(session) -> InventairePartage.libelleEtat(session)
            session.statut == StatutSession.EXPORTEE -> "Exportée"
            else -> "Clôturée"
        }
        return "$statut · ${pluriel(session.nbLignes, "ligne", "lignes")}"
    }

    /** « 47 articles · 312 unités » (session en cours). */
    fun resumeComptage(nbArticles: Int, unites: Double): String =
        "${pluriel(nbArticles, "article", "articles")} · " +
            "${StockNirgescom.formatQuantite(unites)} ${if (Math.abs(unites) < 2.0) "unité" else "unités"}"

    /**
     * « 11 042 articles au catalogue · importé le 17/10/2026 » ; en mode Odoo (TASK-33.3),
     * « 6 325 articles au catalogue Odoo · lu le 16/11/2026 », la date étant celle de la lecture
     * dans Odoo.
     */
    fun resumeCatalogue(nbArticles: Int, dernierImport: String?, modeOdoo: Boolean = false): String = buildString {
        append(String.format(Locale.FRANCE, "%,d", nbArticles))
        append(if (nbArticles < 2) " article au catalogue" else " articles au catalogue")
        if (modeOdoo) append(" Odoo")
        if (!dernierImport.isNullOrBlank()) {
            append(if (modeOdoo) " · lu le " else " · importé le ")
            append(DateUtils.toDisplayDate(dernierImport))
        }
    }

    /** Titre de la carte des sessions à envoyer : « À envoyer à Nirgescom », « À envoyer à Odoo ». */
    fun titreAEnvoyer(systeme: String): String = "À envoyer à $systeme"

    /**
     * Après un envoi raté parce que Nirgescom est injoignable (`503`, réseau), inutile de tenter les
     * suivantes : elles échoueraient de même, chacune après son délai d'attente. Un refus (`4xx`,
     * `500`) ou un envoi impossible ne concerne en revanche que sa session : on continue.
     */
    fun continuerApres(resultat: ResultatSync): Boolean = resultat !is ResultatSync.Reessayable

    /**
     * Message de fin de « Tout envoyer ».
     *
     * Un `201` est toujours un succès, même quand toutes les lignes ont été ignorées (renvoi après
     * coupure : la session était déjà arrivée) — compté « déjà reçue », jamais en échec.
     *
     * @param resultats un résultat par session tentée, dans l'ordre.
     * @param nonTentees sessions laissées de côté après une interruption ([continuerApres]).
     * @param systeme le serveur réglé, « Nirgescom » ou « Odoo » (TASK-33.3).
     */
    fun bilanEnvoi(resultats: List<ResultatSync>, nonTentees: Int, systeme: String = "Nirgescom"): String {
        val ok = resultats.filterIsInstance<ResultatSync.Ok>()
        val dejaRecues = ok.count { it.inserees == 0 && it.ignorees > 0 }
        val echecs = resultats.filterNot { it is ResultatSync.Ok }
        val interruption = resultats.lastOrNull() as? ResultatSync.Reessayable

        val parties = mutableListOf<String>()
        if (ok.isNotEmpty()) {
            parties += pluriel(ok.size, "session envoyée", "sessions envoyées") +
                if (dejaRecues > 0) " (dont $dejaRecues déjà reçue${if (dejaRecues > 1) "s" else ""})" else ""
        }
        if (echecs.isNotEmpty()) {
            parties += if (echecs.size == 1 && ok.isEmpty() && nonTentees == 0) {
                messageDe(echecs.single(), systeme)
            } else {
                "${echecs.size} en échec"
            }
        }
        val texte = parties.joinToString(", ").replaceFirstChar { it.uppercase() }.ifEmpty { "Rien à envoyer" }
        return buildString {
            append(texte)
            if (!texte.endsWith('.')) append('.')
            if (interruption != null && nonTentees > 0) {
                append(" Envoi interrompu : $systeme est injoignable, ")
                append(pluriel(nonTentees, "session n'a pas été tentée", "sessions n'ont pas été tentées"))
                append(". Réessayez une fois le WiFi revenu.")
            } else if (echecs.isNotEmpty() && !(echecs.size == 1 && ok.isEmpty())) {
                append(" Le motif est indiqué sous chaque session.")
            }
        }
    }

    /** Le message d'un résultat d'envoi, pour l'afficher sous la session concernée. */
    fun messageDe(resultat: ResultatSync, systeme: String = "Nirgescom"): String = when (resultat) {
        is ResultatSync.Ok -> "Envoyée à $systeme."
        is ResultatSync.Refuse -> resultat.message
        is ResultatSync.Reessayable -> resultat.message
        is ResultatSync.Impossible -> resultat.message
    }

    /** « 1 article », « 2 articles » ; 0 prend le singulier, comme en français. */
    fun pluriel(nombre: Int, singulier: String, plurielTexte: String): String =
        "$nombre ${if (nombre < 2) singulier else plurielTexte}"
}
