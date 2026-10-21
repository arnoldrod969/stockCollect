package com.jdcosmetics.stockcollect.ui.detail

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import com.jdcosmetics.stockcollect.domain.service.estExportable
import java.math.BigDecimal

/**
 * Décisions de l'écran Détail, en fonctions pures (testées en JVM, `PresentationDetailTest`).
 */
object PresentationDetail {

    /**
     * Somme des quantités, en décimal exact : additionner des `Double` ferait dériver le total
     * affiché (1.1 + 2.2 = 3.3000000000000003) alors que chaque ligne est propre.
     */
    fun totalUnites(lignes: List<LigneCollecteEntity>): Double =
        lignes.fold(BigDecimal.ZERO) { total, ligne -> total + BigDecimal(ligne.quantite.toString()) }.toDouble()

    /** Total d'une ligne de pré-commande, `null` sans prix. */
    fun totalLigne(ligne: LigneCollecteEntity): Double? =
        ligne.prixVenteSnap?.let { (BigDecimal(ligne.quantite.toString()) * BigDecimal(it.toString())).toDouble() }

    /**
     * Ce que le bloc d'actions offre pour l'envoi :
     * - [ActionEnvoi.Envoyer] / [ActionEnvoi.Renvoyer] (un renvoi est idempotent côté API, utile
     *   quand on doute que l'envoi soit passé) ;
     * - [ActionEnvoi.TypeNonAccepte] : ENTREE / SORTIE d'avant la V2, que le contrat refuse ;
     * - [ActionEnvoi.SansDepot] : session d'avant le réglage du dépôt, que Nirgescom ne saurait
     *   où ranger. Dans ces deux cas, l'écran dit pourquoi et renvoie vers l'export CSV plutôt
     *   que d'offrir un bouton qui échouerait à coup sûr.
     */
    fun actionEnvoi(session: SessionEntity): ActionEnvoi = when {
        session.typeOperation !in ValidationEnvoi.TYPES_ENVOYABLES -> ActionEnvoi.TypeNonAccepte
        session.lieu.isNullOrBlank() -> ActionEnvoi.SansDepot
        session.statutSync == StatutSync.SYNCHRONISEE -> ActionEnvoi.Renvoyer
        else -> ActionEnvoi.Envoyer
    }

    /** « État côté Nirgescom » n'a de sens qu'une fois la session arrivée. */
    fun peutConsulterEtat(session: SessionEntity): Boolean =
        session.statutSync == StatutSync.SYNCHRONISEE && !session.uuidSession.isNullOrBlank()

    /** L'export CSV : toute session clôturée ou exportée, y compris ENTREE / SORTIE. */
    fun peutExporter(session: SessionEntity): Boolean = estExportable(session.statut)

    /**
     * L'erreur de la dernière tentative, réaffichée à l'ouverture : sans elle, un magasinier
     * revenant le lendemain ne verrait qu'« Envoi échoué » sans savoir pourquoi.
     */
    fun erreurStockee(session: SessionEntity): String? =
        session.messageErreurSync?.takeIf { session.statutSync == StatutSync.ECHEC_SYNC && it.isNotBlank() }

    fun estCommande(session: SessionEntity): Boolean = session.typeOperation == TypeOperation.COMMANDE

    /**
     * Brouillon abandonné (TASK-31) : lu en lecture seule, **sans** bloc d'actions — ni envoi, ni
     * export, ni reprise.
     */
    fun estAbandonnee(session: SessionEntity): Boolean = session.statut == StatutSession.ABANDONNEE

    /** `date_heure_cloture` porte la date de clôture, ou celle de l'abandon. */
    fun libelleDateFin(session: SessionEntity): String =
        if (estAbandonnee(session)) "Abandonnée le" else "Clôturée le"

    /** Ce que dit la liste vide : une session clôturée sans article, ou un brouillon abandonné vide. */
    fun messageAucunArticle(session: SessionEntity): String =
        if (estAbandonnee(session)) "Ce brouillon a été abandonné sans article."
        else "Cette session a été clôturée sans article : il n'y a rien à envoyer ni à exporter."

    const val MESSAGE_ABANDON =
        "Brouillon abandonné, gardé pour trace : il ne peut plus être modifié, envoyé ni exporté."

    enum class ActionEnvoi { Envoyer, Renvoyer, TypeNonAccepte, SansDepot }
}
