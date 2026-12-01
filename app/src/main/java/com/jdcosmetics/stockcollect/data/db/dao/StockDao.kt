package com.jdcosmetics.stockcollect.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.jdcosmetics.stockcollect.data.db.entity.StockEntity
import kotlinx.coroutines.flow.Flow

/**
 * Un article du catalogue et son stock Nirgescom, pour l'écran Stock (TASK-20). [quantite] est
 * `null` quand la copie locale n'a pas de ligne pour cet article : stock **inconnu**, à ne pas
 * confondre avec zéro (SPEC §9 : un article à zéro a bien sa ligne).
 */
data class ArticleStock(
    @ColumnInfo(name = "code_produit") val codeProduit: String,
    @ColumnInfo(name = "nom_produit") val nomProduit: String,
    @ColumnInfo(name = "quantite") val quantite: Double?
)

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

    /**
     * Les articles **du catalogue** avec leur stock (jointure gauche sur `code_produit`, égalité
     * exacte : les codes sont les mêmes jetons des deux côtés, SPEC §9). Filtre texte comme la
     * recherche d'article : nom, code produit ou code-barres principal ; `''` rend tout.
     *
     * Une ligne de stock dont l'article manque au catalogue n'apparaît pas : sans nom, elle ne
     * dirait rien au magasinier.
     */
    @Query("""
        SELECT a.code_produit, a.nom_produit, s.quantite
        FROM articles a
        LEFT JOIN stock s ON s.code_produit = a.code_produit
        WHERE :filtre = ''
           OR a.nom_produit LIKE '%' || :filtre || '%'
           OR a.code_produit LIKE '%' || :filtre || '%'
           OR a.code_barre_principal LIKE '%' || :filtre || '%'
        ORDER BY a.nom_produit ASC
    """)
    fun observerArticlesAvecStock(filtre: String): Flow<List<ArticleStock>>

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
