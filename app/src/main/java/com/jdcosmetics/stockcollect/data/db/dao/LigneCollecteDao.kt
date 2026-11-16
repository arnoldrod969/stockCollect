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
     * La ligne d'un article Odoo dans la session, pour ce lot : une ligne par (article, lot).
     * `IS` et non `=` : il compare aussi deux lots null (article sans suivi).
     */
    @Query(
        "SELECT * FROM lignes_collecte WHERE id_session = :idSession " +
            "AND id_produit_odoo = :idProduitOdoo AND lot IS :lot LIMIT 1"
    )
    suspend fun getLigneOdoo(idSession: Long, idProduitOdoo: Long, lot: String?): LigneCollecteEntity?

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
