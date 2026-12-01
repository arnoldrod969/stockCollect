package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.remote.ErreurComptage

/**
 * Règles de l'inventaire Odoo partagé côté tablette (TASK-34.2) : fonctions pures, testées en JVM.
 *
 * Décision utilisateur : le statut d'un inventaire Odoo est **celui du document Odoo**. La
 * session ne se clôture plus sur la tablette ; elle reste modifiable et se renvoie autant que
 * voulu tant que le document est en cours, et ne passe en lecture seule qu'une fois le document
 * validé (ou annulé) dans Odoo. Chaque envoi remplace la part de la session dans le document.
 */
object InventairePartage {

    /**
     * La session suit-elle ces règles ? Un inventaire Odoo d'un emplacement, encore brouillon ou
     * déjà rattaché à un document partagé. Une session Odoo d'avant le partage, déjà clôturée et
     * jamais rattachée, garde son chemin d'origine (clôture puis `POST /documents`) ; une session
     * sans emplacement (d'avant la connexion par compte) aussi — elle ne saurait où aller.
     */
    fun concerne(session: SessionEntity): Boolean =
        session.catalogue == Catalogue.ODOO &&
            session.typeOperation == TypeOperation.INVENTAIRE &&
            session.emplacementId != null &&
            (session.statut == StatutSession.BROUILLON || session.inventaireOdooId != null)

    /** Comptage pas encore transmis : jamais envoyé, ou changé depuis le dernier envoi. */
    fun nonTransmise(ligne: LigneCollecteEntity): Boolean =
        ligne.quantiteEnvoyee == null || ligne.quantiteEnvoyee != ligne.quantite

    fun nombreNonTransmises(lignes: List<LigneCollecteEntity>): Int = lignes.count(::nonTransmise)

    /**
     * Une ligne déjà reçue par odoo-api ne se retire plus (décision utilisateur : on perdrait la
     * trace de ce qui a été compté) ; sa quantité reste corrigeable, jusqu'à 0.
     */
    fun retirable(ligne: LigneCollecteEntity): Boolean = ligne.quantiteEnvoyee == null

    /**
     * Abandonner n'a de sens qu'avant tout envoi : après, la part de la session est dans le
     * document Odoo et l'abandon sur la tablette ne l'en retirerait pas.
     */
    fun abandonnable(session: SessionEntity, lignes: List<LigneCollecteEntity>): Boolean =
        // Rattachée dès sa création (TASK-34.3), la session n'a pourtant aucune part dans le
        // document tant que rien n'est parti : l'abandonner n'y laisse rien.
        !concerne(session) || lignes.none { it.quantiteEnvoyee != null }

    /** Corps de `PUT /inventaires/<id>/sessions/<uuid>` : tous les totaux de la session. */
    fun corps(lignes: List<LigneCollecteEntity>, utilisateur: String?): Map<String, Any?> =
        linkedMapOf(
            "lignes" to lignes.map { CorpsEnvoi.ligne(it) },
            "utilisateur" to utilisateur?.takeIf { it.isNotBlank() },
        )

    /**
     * Les lignes qu'odoo-api a prises dans la part de la session : toutes, sauf celles qu'il n'a
     * pas su rattacher à un produit d'Odoo ([erreurs], reconnues par id produit et lot). Celles-ci
     * ne sont pas marquées envoyées : elles restent retirables et « non transmises ».
     */
    fun lignesRecues(lignes: List<LigneCollecteEntity>, erreurs: List<ErreurComptage>): List<LigneCollecteEntity> {
        if (erreurs.isEmpty()) return lignes
        val refusees = erreurs.map { it.idProduitOdoo to it.lot }.toSet()
        return lignes.filterNot { (it.idProduitOdoo to it.lot) in refusees }
    }

    /** Ce qu'un envoi réussi dit au magasinier ; les articles refusés sont nommés. */
    fun messageEnvoi(recues: Int, erreurs: List<ErreurComptage>, etat: String?): String {
        val base = "Comptages envoyés à Odoo : $recues article${if (recues > 1) "s" else ""}. " +
            "L'inventaire reste ${if (etat == EtatOdoo.EN_COURS || etat == null) "en cours" else EtatOdoo.label(etat)} : " +
            "vous pouvez continuer à compter et renvoyer."
        if (erreurs.isEmpty()) return base
        val liste = erreurs.take(5).joinToString("\n") { e ->
            "• ${e.codeProduit ?: "Article"}${e.lot?.let { " lot $it" } ?: ""} : ${e.message}"
        }
        val reste = erreurs.size - 5
        return "$base\n\n${erreurs.size} article${if (erreurs.size > 1) "s n'ont" else " n'a"} pas été " +
            "reconnu${if (erreurs.size > 1) "s" else ""} par Odoo et n'${if (erreurs.size > 1) "y sont" else "y est"} pas :\n" +
            liste + (if (reste > 0) "\n… et $reste autre${if (reste > 1) "s" else ""}." else "")
    }

    /**
     * Le document est validé ou annulé dans Odoo : la session passe en lecture seule. Les
     * comptages faits après le dernier envoi ne sont pas dans Odoo, et il faut le dire.
     */
    fun messageClos(etat: String, nonTransmises: Int): String {
        val quoi = if (etat == EtatOdoo.VALIDE) {
            "L'inventaire a été validé dans Odoo"
        } else {
            "L'inventaire a été annulé (ou supprimé) dans Odoo"
        }
        val base = "$quoi : il ne reçoit plus de comptage, la session passe en lecture seule."
        if (nonTransmises == 0) return base
        return "$base\n\n$nonTransmises comptage${if (nonTransmises > 1) "s" else ""} fait" +
            "${if (nonTransmises > 1) "s" else ""} après le dernier envoi " +
            "${if (nonTransmises > 1) "n'ont" else "n'a"} pas été transmis : " +
            "${if (nonTransmises > 1) "ils ne sont" else "il n'est"} pas dans Odoo. L'export CSV en garde la trace."
    }

    /**
     * Le libellé d'état d'une session partagée, pour les pastilles et bandeaux : l'état du
     * document Odoo, ou « Pas encore envoyé » tant qu'aucun envoi ne l'a rattachée.
     */
    fun libelleEtat(session: SessionEntity): String =
        EtatOdoo.label(session.etatOdoo)
            ?: if (session.inventaireOdooId == null) "Pas encore envoyé" else "En cours dans Odoo"
}
