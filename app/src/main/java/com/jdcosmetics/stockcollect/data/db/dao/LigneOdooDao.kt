package com.jdcosmetics.stockcollect.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import kotlinx.coroutines.flow.Flow

/**
 * La copie des lignes du document Odoo d'une session partagée (`lignes_odoo`, TASK-34.4) : écrite
 * seulement par [remplacer], à chaque lecture du document.
 */
@Dao
interface LigneOdooDao {

    @Query("SELECT * FROM lignes_odoo WHERE id_session = :idSession")
    fun observerPourSession(idSession: Long): Flow<List<LigneOdooEntity>>

    @Query("SELECT * FROM lignes_odoo WHERE id_session = :idSession")
    suspend fun getPourSession(idSession: Long): List<LigneOdooEntity>

    @Query("DELETE FROM lignes_odoo WHERE id_session = :idSession")
    suspend fun viderSession(idSession: Long)

    @Insert
    suspend fun inserer(lignes: List<LigneOdooEntity>)

    /**
     * Tout le document d'un coup : une ligne retirée du document dans Odoo web disparaît aussi de
     * la copie. Les doublons de clé (même produit, lot et emplacement) gardent le dernier.
     */
    @Transaction
    suspend fun remplacer(idSession: Long, lignes: List<LigneOdooEntity>) {
        viderSession(idSession)
        inserer(
            lignes.map { it.copy(idSession = idSession) }
                .associateBy { listOf(it.idProduitOdoo, it.lot, it.emplacementId) }
                .values.toList()
        )
    }
}
