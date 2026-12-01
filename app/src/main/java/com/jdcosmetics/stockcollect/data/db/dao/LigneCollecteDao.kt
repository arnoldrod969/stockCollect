package com.jdcosmetics.stockcollect.data.db.dao

import androidx.room.*
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LigneCollecteDao {

    @Query("SELECT * FROM lignes_collecte WHERE id_session = :idSession ORDER BY date_saisie ASC")
    fun getLignesBySession(idSession: Long): Flow<List<LigneCollecteEntity>>

    @Query("SELECT * FROM lignes_collecte WHERE id_session = :idSession ORDER BY date_saisie ASC")
    suspend fun getLignesBySessionSync(idSession: Long): List<LigneCollecteEntity>

    @Query("SELECT * FROM lignes_collecte WHERE id_session = :idSession AND code_produit = :codeProduit LIMIT 1")
    suspend fun getLigneBySessionAndProduit(idSession: Long, codeProduit: String): LigneCollecteEntity?

    /**
     * La ligne d'un article Odoo dans la session, pour ce lot et cet emplacement : une ligne par
     * (article, lot, sous-emplacement). `IS` et non `=` : il compare aussi deux null (article sans
     * suivi, emplacement de la session).
     */
    @Query(
        "SELECT * FROM lignes_collecte WHERE id_session = :idSession " +
            "AND id_produit_odoo = :idProduitOdoo AND lot IS :lot AND emplacement_id IS :emplacementId LIMIT 1"
    )
    suspend fun getLigneOdoo(
        idSession: Long,
        idProduitOdoo: Long,
        lot: String?,
        emplacementId: Long? = null,
    ): LigneCollecteEntity?

    @Query("SELECT COUNT(*) FROM lignes_collecte WHERE id_session = :idSession")
    suspend fun countBySession(idSession: Long): Int

    @Insert
    suspend fun insert(ligne: LigneCollecteEntity): Long

    @Update
    suspend fun update(ligne: LigneCollecteEntity)

    @Delete
    suspend fun delete(ligne: LigneCollecteEntity)

    @Query("DELETE FROM lignes_collecte WHERE id_ligne = :idLigne")
    suspend fun deleteById(idLigne: Long)

    // ---- Inventaire Odoo partagé (TASK-34.2) ----

    /**
     * Change la quantité **seule**. Un `@Update` d'une copie lue plus tôt réécrirait aussi
     * `quantite_envoyee` avec sa valeur d'alors, et un envoi terminé entre-temps serait oublié :
     * la ligne redeviendrait retirable alors qu'odoo-api l'a reçue.
     */
    @Query("UPDATE lignes_collecte SET quantite = :quantite WHERE id_ligne = :idLigne")
    suspend fun changerQuantite(idLigne: Long, quantite: Double)

    /**
     * Retire une ligne **jamais envoyée** ; 0 si elle l'a été (elle reste, décision utilisateur :
     * un article envoyé ne disparaît plus de la session, sa quantité se corrige jusqu'à 0).
     */
    @Query("DELETE FROM lignes_collecte WHERE id_ligne = :idLigne AND quantite_envoyee IS NULL")
    suspend fun supprimerSiJamaisEnvoyee(idLigne: Long): Int

    /** La quantité qu'odoo-api a reçue pour cette ligne à l'envoi qui vient de réussir. */
    @Query("UPDATE lignes_collecte SET quantite_envoyee = :quantite WHERE id_ligne = :idLigne")
    suspend fun marquerEnvoyee(idLigne: Long, quantite: Double)

    /**
     * Les sessions dont au moins une ligne n'a pas été transmise telle quelle (jamais envoyée, ou
     * changée depuis) : ce qui reste « à envoyer » d'un inventaire partagé.
     */
    @Query(
        "SELECT DISTINCT id_session FROM lignes_collecte " +
            "WHERE quantite_envoyee IS NULL OR quantite_envoyee != quantite"
    )
    fun observerSessionsAvecComptagesNonEnvoyes(): Flow<List<Long>>

    @Query("DELETE FROM lignes_collecte WHERE id_session = :idSession")
    suspend fun deleteBySession(idSession: Long)

    // ---- Accueil (TASK-25) ----

    /** Somme des quantités d'une session (« 312 unités » de l'accueil) ; 0 si elle est vide. */
    @Query("SELECT COALESCE(SUM(quantite), 0) FROM lignes_collecte WHERE id_session = :idSession")
    suspend fun sommeQuantitesSession(idSession: Long): Double

    /** Nombre total de lignes, toutes sessions confondues (garde-fou des tests de l'accueil). */
    @Query("SELECT COUNT(*) FROM lignes_collecte")
    suspend fun countToutes(): Int
}
