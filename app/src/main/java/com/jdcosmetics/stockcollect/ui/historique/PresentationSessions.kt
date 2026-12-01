package com.jdcosmetics.stockcollect.ui.historique

import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import com.jdcosmetics.stockcollect.ui.navigation.Routes

/**
 * Décisions de l'écran Sessions, en fonctions pures (testées en JVM, `PresentationSessionsTest`).
 */
object PresentationSessions {

    /** Types toujours proposés en puce : les seuls créables. */
    val TYPES_COURANTS: List<String> = listOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE)

    /**
     * Types d'avant la V2, plus créables mais lisibles et exportables : leur puce n'apparaît que
     * si la tablette en porte encore au moins une session — inutile d'encombrer les autres.
     */
    val TYPES_ANCIENS: List<String> = listOf(TypeOperation.ENTREE, TypeOperation.SORTIE)

    /**
     * Une session « à envoyer » : clôturée (ou exportée en CSV, l'export n'est qu'un repli),
     * pas encore arrivée chez Nirgescom, et **envoyable** — un type que le contrat accepte et un
     * dépôt connu. Une session d'avant le réglage du dépôt, ou une ENTREE / SORTIE, resterait
     * sinon « à envoyer » pour toujours sans qu'aucun envoi puisse aboutir (SyncService les
     * refuse et renvoie vers l'export CSV). Un brouillon abandonné n'est jamais à envoyer.
     */
    fun estAEnvoyer(session: SessionEntity, partagesNonEnvoyes: Set<Long> = emptySet()): Boolean =
        if (InventairePartage.concerne(session)) {
            // Inventaire Odoo partagé (TASK-34.2) : ouvert, avec des comptages pas encore transmis.
            // Fermé dans Odoo, il n'a plus rien à envoyer.
            session.statut == StatutSession.BROUILLON && session.idSession in partagesNonEnvoyes
        } else {
            (session.statut == StatutSession.CLOTUREE || session.statut == StatutSession.EXPORTEE) &&
                session.statutSync != StatutSync.SYNCHRONISEE &&
                estEnvoyable(session)
        }

    /** Le type et le dépôt permettent l'envoi à Nirgescom (indépendamment du statut). */
    fun estEnvoyable(session: SessionEntity): Boolean =
        session.typeOperation in ValidationEnvoi.TYPES_ENVOYABLES && !session.lieu.isNullOrBlank()

    /**
     * Puces de type à proposer : les deux types courants, plus les anciens présents. En mode Odoo
     * (TASK-33.3), la pré-commande n'est pas créable : sa puce suit la règle des anciens types,
     * montrée seulement si la tablette en porte encore une.
     */
    fun typesFiltrables(sessions: List<SessionEntity>, modeOdoo: Boolean = false): List<String> {
        val presents = sessions.mapTo(HashSet()) { it.typeOperation }
        val courants = if (modeOdoo) {
            TYPES_COURANTS.filter { it != TypeOperation.COMMANDE || it in presents }
        } else {
            TYPES_COURANTS
        }
        return courants + TYPES_ANCIENS.filter { it in presents }
    }

    /** Brouillon abandonné (TASK-31) : gardé pour trace, en lecture seule. */
    fun estAbandonnee(session: SessionEntity): Boolean = session.statut == StatutSession.ABANDONNEE

    /**
     * La puce « Abandonnées » n'apparaît que si la tablette en porte au moins une, comme les
     * puces Entrée / Sortie.
     */
    fun proposerAbandonnees(sessions: List<SessionEntity>): Boolean = sessions.any(::estAbandonnee)

    /**
     * [type] `null` = tous les types. Garde l'ordre reçu (les plus récentes d'abord).
     * [abandonneesSeulement] ne garde que les brouillons abandonnés ; « Tous » les montre aussi.
     */
    fun filtrer(
        sessions: List<SessionEntity>,
        type: String?,
        aEnvoyerSeulement: Boolean,
        abandonneesSeulement: Boolean = false,
        partagesNonEnvoyes: Set<Long> = emptySet(),
    ): List<SessionEntity> =
        sessions.filter { s ->
            (type == null || s.typeOperation == type) &&
                (!aEnvoyerSeulement || estAEnvoyer(s, partagesNonEnvoyes)) &&
                (!abandonneesSeulement || estAbandonnee(s))
        }

    /**
     * Où mène une session touchée dans la liste : un brouillon se **reprend** (Saisie), le reste
     * se consulte (Détail). Un brouillon n'atteint jamais le Détail ; un brouillon abandonné, lui,
     * ne se reprend pas : il se consulte au Détail, en lecture seule.
     */
    fun routeOuverture(session: SessionEntity): String =
        if (session.statut == StatutSession.BROUILLON) Routes.saisie(session.idSession)
        else Routes.detail(session.idSession)

    /** Libellé court d'une puce de type. */
    fun libellePuce(type: String): String = when (type) {
        TypeOperation.ENTREE -> "Entrée"
        TypeOperation.SORTIE -> "Sortie"
        else -> TypeOperation.label(type)
    }

    /** « 1 ligne », « 12 lignes ». */
    fun pluriel(nombre: Int, mot: String): String = "$nombre $mot${if (nombre > 1) "s" else ""}"

    /**
     * Ce que dit la liste quand le filtre ne retient rien : titre, message, et s'il y a lieu de
     * proposer de revenir à toutes les sessions.
     */
    fun etatVide(
        type: String?,
        aEnvoyerSeulement: Boolean,
        aucuneSession: Boolean,
        abandonneesSeulement: Boolean = false,
    ): MessageVide = when {
        aucuneSession -> MessageVide(
            titre = "Aucune session",
            message = "Vos sessions apparaîtront ici dès la première collecte.",
            proposerTout = false,
        )
        abandonneesSeulement -> MessageVide(
            titre = "Aucun brouillon abandonné",
            message = if (type == null) "Aucun brouillon n'a été abandonné sur cette tablette."
            else "Aucune session « ${TypeOperation.label(type)} » abandonnée.",
            proposerTout = true,
        )
        aEnvoyerSeulement && type == null -> MessageVide(
            titre = "Rien à envoyer",
            message = "Toutes les sessions clôturées ont été reçues par le serveur.",
            proposerTout = true,
        )
        aEnvoyerSeulement -> MessageVide(
            titre = "Rien à envoyer",
            message = "Aucune session « ${TypeOperation.label(type!!)} » n'attend d'envoi.",
            proposerTout = true,
        )
        else -> MessageVide(
            titre = when (type) {
                TypeOperation.INVENTAIRE -> "Aucun inventaire"
                TypeOperation.COMMANDE -> "Aucune pré-commande"
                else -> "Aucune session de ce type"
            },
            message = "La tablette ne porte aucune session « ${TypeOperation.label(type.orEmpty())} ».",
            proposerTout = true,
        )
    }

    data class MessageVide(val titre: String, val message: String, val proposerTout: Boolean)
}
