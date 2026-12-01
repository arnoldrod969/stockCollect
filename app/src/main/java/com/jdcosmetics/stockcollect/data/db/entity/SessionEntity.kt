package com.jdcosmetics.stockcollect.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Table : sessions
 * Enregistrement des sessions de collecte de stock.
 */
@Entity(
    tableName = "sessions",
    indices = [Index(value = ["statut"]), Index(value = ["date_heure_debut"])]
)
data class SessionEntity(

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_session")
    val idSession: Long = 0,

    // INVENTAIRE | ENTREE | SORTIE
    @ColumnInfo(name = "type_operation")
    val typeOperation: String,

    @ColumnInfo(name = "date_heure_debut")
    val dateHeureDebut: String,

    // Null si brouillon, renseigné à la clôture — ou à l'abandon (date affichée « Abandonnée le »)
    @ColumnInfo(name = "date_heure_cloture")
    val dateHeureCloture: String? = null,

    // BROUILLON | CLOTUREE | EXPORTEE | ABANDONNEE
    @ColumnInfo(name = "statut")
    val statut: String = StatutSession.BROUILLON,

    @ColumnInfo(name = "lieu")
    val lieu: String? = null,

    @ColumnInfo(name = "observations")
    val observations: String? = null,

    // Compteur dénormalisé mis à jour à chaque ajout/suppression de ligne
    @ColumnInfo(name = "nb_lignes")
    val nbLignes: Int = 0,

    // ---- Synchronisation WiFi (ajouté en version 2) ----

    /**
     * Identifiant transmis à l'API Nirgescom, qui exige un UUID v4 (contrat §4.2).
     *
     * Nullable, et c'est délibéré : SQLite ne sait pas générer d'UUID, il n'existe donc aucun
     * moyen de renseigner les sessions déjà présentes au moment de la migration. Elles le
     * reçoivent à leur première synchronisation.
     *
     * Une fois écrit, il ne change plus : l'idempotence de `hash_ligne` côté API en dépend,
     * un renvoi après coupure réseau doit produire exactement les mêmes hash.
     */
    @ColumnInfo(name = "uuid_session")
    val uuidSession: String? = null,

    /**
     * Statut de synchronisation, **volontairement distinct de `statut`** : l'export CSV reste un
     * repli disponible à tout moment (contrat §5), donc une session peut être EXPORTEE *et*
     * synchronisée. Fondre les deux dans une seule colonne rendrait l'un des deux invisible.
     */
    @ColumnInfo(name = "statut_sync", defaultValue = "'NON_SYNCHRONISEE'")
    val statutSync: String = StatutSync.NON_SYNCHRONISEE,

    @ColumnInfo(name = "date_derniere_tentative")
    val dateDerniereTentative: String? = null,

    @ColumnInfo(name = "nb_tentatives", defaultValue = "0")
    val nbTentatives: Int = 0,

    @ColumnInfo(name = "message_erreur_sync")
    val messageErreurSync: String? = null,

    // ---- Pré-commande (ajouté en version 4) ----

    /** Client de la pré-commande (`COMMANDE`), obligatoire pour elle ; null pour un inventaire. */
    @ColumnInfo(name = "nom_client")
    val nomClient: String? = null,

    /**
     * Numéro de pré-commande `CMD-<magasin>-<tablette>-<yyyyMMdd>-<nnnn>` (SPEC §2.1), posé à la
     * création comme `uuid_session` et figé ensuite : c'est la référence que le client donne en
     * caisse. Null pour un inventaire.
     */
    @ColumnInfo(name = "num_document")
    val numDocument: String? = null,

    // ---- Catalogue Odoo (ajouté en version 5, TASK-32) ----

    /**
     * Le catalogue dont viennent les lignes ([Catalogue]), pris du serveur réglé à la création et
     * figé ensuite, comme `lieu` : une session Odoo ne s'envoie qu'à odoo-api, une session
     * Nirgescom qu'à nirgescom-api. Les sessions d'avant la version 5 sont Nirgescom.
     */
    @ColumnInfo(name = "catalogue", defaultValue = "'NIRGESCOM'")
    val catalogue: String = Catalogue.NIRGESCOM,

    // ---- Connexion par compte Odoo (ajouté en version 6, TASK-33.2) ----

    /**
     * L'emplacement Odoo (`stock.location`) choisi quand la session a été créée, figé comme
     * `lieu` (qui en garde le nom) : la session s'envoie à cet emplacement même si la tablette
     * en a changé depuis. Null pour une session Nirgescom, et pour une session Odoo d'avant la
     * connexion par compte.
     */
    @ColumnInfo(name = "emplacement_id")
    val emplacementId: Long? = null,

    /**
     * Inventaire Odoo partiel ou complet ([ModeInventaire], TASK-33.4), choisi et figé à la
     * création, envoyé dans `mode`. Null pour toute session Nirgescom et pour une session Odoo
     * d'avant ce choix : odoo-api la traite alors en partiel, son défaut.
     */
    @ColumnInfo(name = "mode_inventaire")
    val modeInventaire: String? = null,

    // ---- Inventaire Odoo partagé (ajouté en version 8, TASK-34.2) ----

    /**
     * L'id du document Odoo (`stock.inventory`) que la session alimente, avec les autres tablettes
     * de l'emplacement : posé quand la session crée ou rejoint l'inventaire en cours, figé ensuite.
     * Null pour une session Nirgescom, une session Odoo d'avant le partage, ou un inventaire
     * partagé pas encore rattaché.
     */
    @ColumnInfo(name = "inventaire_odoo_id")
    val inventaireOdooId: Long? = null,

    /**
     * L'état du document Odoo tel que lu la dernière fois ([EtatOdoo]) : c'est lui, et non la
     * tablette, qui dit si l'inventaire est fini. Null tant qu'il n'a jamais été lu.
     */
    @ColumnInfo(name = "etat_odoo")
    val etatOdoo: String? = null,

    /** Quand [etatOdoo] a été lu (heure de la tablette) : dit l'âge de ce qu'on affiche. */
    @ColumnInfo(name = "etat_odoo_lu_le")
    val etatOdooLuLe: String? = null,

    /**
     * Ce que vaut Compté, dans le document Odoo, sur une ligne que personne n'a comptée
     * ([PreremplissageOdoo], version 11, TASK-35) : le stock, ou 0 pour un document ouvert dans
     * Odoo web « à zéro ». Figé à la création comme le mode. Null : pas un inventaire partagé, ou
     * créé par StockCollect (pré-rempli avec le stock depuis TASK-34.7).
     */
    @ColumnInfo(name = "preremplissage_odoo")
    val preremplissageOdoo: String? = null
)

/**
 * Le pré-remplissage de Compté dans un document d'inventaire Odoo (TASK-35), tel qu'odoo-api le
 * rend : `STOCK` (l'On Hand, un article non compté garde son stock) ou `ZERO` (un article non
 * compté passe à 0 à la validation).
 */
object PreremplissageOdoo {
    const val STOCK = "STOCK"
    const val ZERO = "ZERO"

    /** À la validation dans Odoo, ce qui n'a pas été compté passe à 0. */
    fun aZero(session: SessionEntity?): Boolean = session?.preremplissageOdoo == ZERO

    /** La phrase qui dit ce que devient un article non compté. */
    fun nonCompte(preremplissage: String?): String =
        if (preremplissage == ZERO) "Un article non compté passe à 0 à la validation."
        else "Un article non compté garde son stock à la validation."
}

/**
 * État d'un document d'inventaire Odoo, tel qu'odoo-api le rend (TASK-34) : `EN_COURS` (brouillon
 * ou démarré dans Odoo), `VALIDE` (validé : le stock a bougé), `ANNULE` (annulé ou supprimé).
 */
object EtatOdoo {
    const val EN_COURS = "EN_COURS"
    const val VALIDE = "VALIDE"
    const val ANNULE = "ANNULE"

    fun label(etat: String?): String? = when (etat) {
        EN_COURS -> "En cours dans Odoo"
        VALIDE -> "Validé dans Odoo"
        ANNULE -> "Annulé dans Odoo"
        else -> null
    }

    /** Un document validé ou annulé ne reçoit plus de comptage. */
    fun estClos(etat: String?): Boolean = etat == VALIDE || etat == ANNULE
}

/**
 * Inventaire Odoo partiel ou complet (TASK-33.4), tel qu'odoo-api l'attend dans `mode`.
 *
 * - [PARTIEL] : seuls les articles comptés entrent dans le document ; rien d'autre ne bouge à la
 *   validation.
 * - [COMPLET] : le document porte une ligne par article, lot et emplacement déjà passé par
 *   l'emplacement, comme Odoo (TASK-34.7), Compté pré-rempli avec l'On Hand : un article non
 *   compté garde son stock. (L'ancien envoi `POST /documents` pose, lui, des lignes à 0.)
 */
/**
 * Le nom d'une session à l'écran : « Inventaire partiel » / « Inventaire complet » pour un
 * inventaire Odoo qui a un mode (TASK-33.4), sinon le libellé du type (« Inventaire »,
 * « Pré-commande »…).
 */
fun libelleSession(session: SessionEntity): String =
    ModeInventaire.label(session.modeInventaire) ?: TypeOperation.label(session.typeOperation)

object ModeInventaire {
    const val PARTIEL = "PARTIEL"
    const val COMPLET = "COMPLET"

    /** « Inventaire partiel », « Inventaire complet » ; `null` pour une session sans mode. */
    fun label(mode: String?): String? = when (mode) {
        PARTIEL -> "Inventaire partiel"
        COMPLET -> "Inventaire complet"
        else -> null
    }
}

/**
 * Le système dont une session tient son catalogue, et auquel elle s'envoie. Constantes chaîne,
 * comme les autres valeurs persistées.
 */
object Catalogue {
    const val NIRGESCOM = "NIRGESCOM"
    const val ODOO = "ODOO"

    fun label(catalogue: String): String = when (catalogue) {
        ODOO -> "Odoo"
        else -> "Nirgescom"
    }
}

/**
 * Cycle de vie d'une session, à sens unique : `BROUILLON → CLOTUREE → EXPORTEE`, ou
 * `BROUILLON → ABANDONNEE` (TASK-31). Aucun retour au brouillon.
 */
object StatutSession {
    const val BROUILLON = "BROUILLON"
    const val CLOTUREE = "CLOTUREE"
    const val EXPORTEE = "EXPORTEE"

    /**
     * Brouillon abandonné par l'utilisateur, **gardé** comme trace avec ses lignes : ni modifiable,
     * ni clôturable, ni exportable, ni envoyable. Une pré-commande abandonnée garde son
     * `num_document`, qui n'est donc jamais réattribué (le compteur du jour prend le maximum).
     * Colonne `statut` en TEXT sans contrainte : pas de changement de schéma.
     */
    const val ABANDONNEE = "ABANDONNEE"

    /** Libellé court (pastille, bandeau). Un statut inconnu s'affiche tel quel. */
    fun label(statut: String): String = when (statut) {
        BROUILLON -> "Brouillon"
        CLOTUREE -> "Clôturée"
        EXPORTEE -> "Exportée"
        ABANDONNEE -> "Abandonnée"
        else -> statut
    }
}

/**
 * Suit l'envoi vers Nirgescom, indépendamment de [StatutSession].
 *
 * Constantes chaîne et non enum, comme les autres valeurs persistées en base.
 */
object StatutSync {
    const val NON_SYNCHRONISEE = "NON_SYNCHRONISEE"
    const val SYNCHRONISEE = "SYNCHRONISEE"
    const val ECHEC_SYNC = "ECHEC_SYNC"

    /**
     * Le vocabulaire est celui de l'envoi, comme les boutons : « synchroniser » suggérerait un
     * accord dans les deux sens, alors que rien ne redescend de Nirgescom vers la tablette.
     */
    fun label(statut: String, catalogue: String = Catalogue.NIRGESCOM): String = when (statut) {
        NON_SYNCHRONISEE -> "Pas encore envoyée"
        SYNCHRONISEE -> "Envoyée à ${Catalogue.label(catalogue)}"
        ECHEC_SYNC -> "Envoi échoué"
        else -> statut
    }
}

object TypeOperation {
    const val INVENTAIRE = "INVENTAIRE"
    const val COMMANDE = "COMMANDE"
    const val ENTREE = "ENTREE"
    const val SORTIE = "SORTIE"

    fun label(type: String): String = when (type) {
        INVENTAIRE -> "Inventaire"
        COMMANDE -> "Pré-commande"
        ENTREE -> "Entrée de stock"
        SORTIE -> "Sortie de stock"
        else -> type
    }
}
