package com.jdcosmetics.stockcollect.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.jdcosmetics.stockcollect.data.db.entity.StockEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StockDao {

    // ---- Lecture ----

    @Query("SELECT * FROM stock WHERE code_produit = :codeProduit")
    suspend fun findByCodeProduit(codeProduit: String): StockEntity?

    @Query("SELECT * FROM stock WHERE code_produit IN (:codesProduit)")
    suspend fun findByCodesProduit(codesProduit: List<String>): List<StockEntity>

    @Query("SELECT * FROM stock")
    fun observerTout(): Flow<List<StockEntity>>

    @Query("SELECT COUNT(*) FROM stock")
    suspend fun count(): Int

    // ---- Écriture ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrReplace(stock: List<StockEntity>)

    @Query("DELETE FROM stock")
    suspend fun deleteAll()

    /**
     * Remplace toute la copie locale, en une transaction : un article sorti du stock du dépôt doit
     * disparaître, et l'écran ne doit jamais voir une table à moitié vidée.
     */
    @Transaction
    suspend fun remplacerTout(stock: List<StockEntity>) {
        deleteAll()
        if (stock.isNotEmpty()) insertOrReplace(stock)
    }
}
