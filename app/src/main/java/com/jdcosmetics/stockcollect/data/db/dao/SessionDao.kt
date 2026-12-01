package com.jdcosmetics.stockcollect.data.db.dao

import androidx.room.*
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    // ---- Lecture ----

    @Query("SELECT * FROM sessions ORDER BY date_heure_debut DESC")
    fun getAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE statut = :statut ORDER BY date_heure_debut DESC")
    fun getSessionsByStatut(statut: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE id_session = :id LIMIT 1")
    suspend fun getById(id: Long): SessionEntity?

    @Query("SELECT * FROM sessions WHERE statut = 'BROUILLON' ORDER BY date_heure_debut DESC LIMIT 1")
    suspend fun getLastBrouillon(): SessionEntity?

    /**
     * Le brouillon le plus récent **du type demandé**. [getLastBrouillon] seul ne suffit pas à la
     * création : un brouillon plus récent d'un autre type masquerait celui qu'on veut reprendre.
     */
    @Query("""
        SELECT * FROM sessions
        WHERE statut = 'BROUILLON' AND type_operation = :typeOperation
        ORDER BY date_heure_debut DESC, id_session DESC LIMIT 1
    """)
    suspend fun getLastBrouillonDuType(typeOperation: String): SessionEntity?

    @Query("SELECT * FROM sessions WHERE statut = 'CLOTUREE' ORDER BY date_heure_debut DESC LIMIT 1")
    suspend fun getMostRecentCloturee(): SessionEntity?

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int

    /**
     * Le plus grand compteur déjà attribué sous ce préfixe de pré-commande
     * (`CMD-<magasin>-<tablette>-<yyyyMMdd>-`, SPEC §2.1), `null` s'il n'y en a aucun ce jour-là.
     *
     * `substr(...) = :prefixe` et non `LIKE` : `LIKE` ignore la casse et fait de `_` un joker.
     * Le maximum et non un comptage : aucune session n'est supprimée aujourd'hui, mais un comptage
     * redonnerait un numéro déjà attribué le jour où l'une le serait. Une pré-commande abandonnée
     * reste en base avec son numéro : il compte, et n'est jamais réattribué.
     */
    @Query("""
        SELECT MAX(CAST(substr(num_document, length(:prefixe) + 1) AS INTEGER))
        FROM sessions
        WHERE num_document IS NOT NULL
          AND substr(num_document, 1, length(:prefixe)) = :prefixe
    """)
    suspend fun plusGrandCompteurNumDocument(prefixe: String): Int?

    // ---- Écriture ----

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Update
    suspend fun update(session: SessionEntity)

    /**
     * Clôture une session : met à jour statut + date de clôture.
     * La clôture est irréversible par design — pas de retour à BROUILLON possible.
     */
    @Query("""
        UPDATE sessions 
        SET statut = 'CLOTUREE', date_heure_cloture = :dateCloture
        WHERE id_session = :id AND statut = 'BROUILLON'
    """)
    suspend fun cloturer(id: Long, dateCloture: String): Int

    /**
     * Abandonne un brouillon (TASK-31) : il devient `ABANDONNEE`, daté dans `date_heure_cloture`,
     * et **garde** ses lignes comme trace. Gardé par le statut comme [cloturer] : 0 ligne touchée
     * veut dire que la session n'était plus un brouillon (clôturée, exportée, déjà abandonnée).
     * Irréversible, comme la clôture.
     */
    @Query("""
        UPDATE sessions
        SET statut = 'ABANDONNEE', date_heure_cloture = :date
        WHERE id_session = :id AND statut = 'BROUILLON'
    """)
    suspend fun abandonner(id: Long, date: String): Int

    /** Marque une session comme exportée */
    @Query("UPDATE sessions SET statut = 'EXPORTEE' WHERE id_session = :id AND statut = 'CLOTUREE'")
    suspend fun marquerExportee(id: Long): Int

    /** Met à jour le compteur de lignes */
    @Query("UPDATE sessions SET nb_lignes = :nbLignes WHERE id_session = :id")
    suspend fun updateNbLignes(id: Long, nbLignes: Int)

    // ---- Synchronisation ----

    /**
     * Pose un UUID sur une session qui n'en a pas.
     *
     * `WHERE uuid_session IS NULL` : une fois écrit, l'identifiant ne doit plus bouger, l'API
     * calcule `hash_ligne` à partir de lui. Ne concerne que les sessions créées avant la
     * migration 1→2, SQLite n'ayant pas pu leur en générer un.
     */
    @Query("UPDATE sessions SET uuid_session = :uuid WHERE id_session = :id AND uuid_session IS NULL")
    suspend fun poserUuidSiAbsent(id: Long, uuid: String): Int

    /**
     * Le message d'erreur est effacé : le garder ferait lire un échec révolu sous une session
     * désormais synchronisée. `nb_tentatives` est en revanche conservé, il documente l'effort.
     */
    @Query("""
        UPDATE sessions
        SET statut_sync = 'SYNCHRONISEE', date_derniere_tentative = :date,
            nb_tentatives = nb_tentatives + 1, message_erreur_sync = NULL
        WHERE id_session = :id
    """)
    suspend fun marquerSynchronisee(id: Long, date: String): Int

    /**
     * Gardé : un renvoi raté (hors WiFi, clé changée) d'une session déjà reçue ne la fait pas
     * repasser en échec — ses lignes sont chez Nirgescom, un 201 l'a établi. Le message reste
     * montré à l'utilisateur, seul l'état n'est pas dégradé.
     */
    @Query("""
        UPDATE sessions
        SET statut_sync = 'ECHEC_SYNC', date_derniere_tentative = :date,
            nb_tentatives = nb_tentatives + 1, message_erreur_sync = :message
        WHERE id_session = :id AND statut_sync != 'SYNCHRONISEE'
    """)
    suspend fun marquerEchecSync(id: Long, date: String, message: String): Int

    // ---- Inventaire Odoo partagé (TASK-34.2) ----

    /**
     * Rattache la session au document Odoo qu'elle a créé ou rejoint. Gardé : une fois posé, l'id
     * ne bouge plus — la part de la session vit dans ce document-là. Le mode devient celui du
     * document : un inventaire rejoint garde le sien, quel que soit celui choisi sur la tablette.
     */
    @Query(
        "UPDATE sessions SET inventaire_odoo_id = :inventaireId, " +
            "mode_inventaire = COALESCE(:mode, mode_inventaire) " +
            "WHERE id_session = :id AND inventaire_odoo_id IS NULL"
    )
    suspend fun rattacherInventaireOdoo(id: Long, inventaireId: Long, mode: String?): Int

    /** L'état du document Odoo lu à l'instant ([date], heure de la tablette). */
    @Query("UPDATE sessions SET etat_odoo = :etat, etat_odoo_lu_le = :date WHERE id_session = :id")
    suspend fun noterEtatOdoo(id: Long, etat: String, date: String)

    /**
     * Le document Odoo est validé ou annulé : la session suit, en lecture seule (`CLOTUREE`), datée
     * du moment où la tablette l'apprend. Gardé sur `BROUILLON` comme [cloturer].
     */
    @Query(
        """
        UPDATE sessions
        SET statut = 'CLOTUREE', date_heure_cloture = :date, etat_odoo = :etat, etat_odoo_lu_le = :date
        WHERE id_session = :id AND statut = 'BROUILLON'
        """
    )
    suspend fun fermerDepuisOdoo(id: Long, etat: String, date: String): Int

    /**
     * Inventaires Odoo partagés encore ouverts sur la tablette : brouillons Odoo d'un emplacement
     * (rattachés ou pas encore). Le tri entre ce qui a des comptages non envoyés ou non est fait
     * avec les lignes ([LigneCollecteDao.observerSessionsAvecComptagesNonEnvoyes]).
     */
    @Query(
        """
        SELECT * FROM sessions
        WHERE statut = 'BROUILLON' AND catalogue = 'ODOO' AND type_operation = 'INVENTAIRE'
          AND emplacement_id IS NOT NULL
        ORDER BY date_heure_debut ASC, id_session ASC
        """
    )
    fun observerInventairesPartagesOuverts(): Flow<List<SessionEntity>>

    // ---- Accueil (TASK-25) ----

    /**
     * Sessions clôturées (ou exportées) que Nirgescom n'a pas encore reçues, de la plus ancienne
     * à la plus récente. Le tri entre envoyables et non envoyables (anciens types, sans dépôt) est
     * fait par `ResumeAccueil.sessionsAEnvoyer`, testé en JVM.
     */
    @Query("""
        SELECT * FROM sessions
        WHERE statut IN ('CLOTUREE', 'EXPORTEE') AND statut_sync != 'SYNCHRONISEE'
        ORDER BY date_heure_debut ASC, id_session ASC
    """)
    fun observerSessionsNonEnvoyees(): Flow<List<SessionEntity>>
}
