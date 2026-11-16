package com.jdcosmetics.stockcollect.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.LotOdooEntity

/**
 * Le catalogue Odoo (`articles_odoo`, `lots_odoo`, TASK-32). Lecture par id, code-barres et
 * recherche ; écriture uniquement par [remplacerTout], l'import en bloc de `GET /catalog`.
 */
@Dao
interface ArticleOdooDao {

    @Query("SELECT * FROM articles_odoo WHERE id_produit_odoo = :id")
    suspend fun parId(id: Long): ArticleOdooEntity?

    /**
     * Le code-barres est unique dans Odoo ; si deux articles le portaient malgré tout, le plus
     * petit id est pris, toujours le même.
     */
    @Query("SELECT * FROM articles_odoo WHERE code_barre = :codeBarre ORDER BY id_produit_odoo LIMIT 1")
    suspend fun parCodeBarre(codeBarre: String): ArticleOdooEntity?

    /**
     * Recherche du magasinier, par code, nom ou code-barres. Le code qu'il tape est celui qu'Odoo
     * affiche entre crochets : les codes **exacts** passent devant (les deux produits d'un code en
     * double y sont côte à côte), puis ceux qui **commencent** par la saisie, puis tout ce qui la
     * contient. Sans cet ordre, « 00005 » noyait l'article sous 000050, 100005… triés par nom.
     */
    @Query(
        "SELECT * FROM articles_odoo " +
            "WHERE code_produit LIKE '%' || :saisie || '%' " +
            "OR nom_produit LIKE '%' || :saisie || '%' " +
            "OR code_barre LIKE '%' || :saisie || '%' " +
            "ORDER BY CASE " +
            "WHEN code_produit = :saisie OR code_barre = :saisie THEN 0 " +
            "WHEN code_produit LIKE :saisie || '%' THEN 1 " +
            "ELSE 2 END, code_produit, nom_produit, id_produit_odoo " +
            "LIMIT 50"
    )
    suspend fun rechercher(saisie: String): List<ArticleOdooEntity>

    @Query("SELECT nom_lot FROM lots_odoo WHERE id_produit_odoo = :id ORDER BY nom_lot")
    suspend fun lots(id: Long): List<String>

    @Query("SELECT COUNT(*) FROM articles_odoo")
    suspend fun count(): Int

    @Query("DELETE FROM articles_odoo")
    suspend fun viderArticles()

    @Query("DELETE FROM lots_odoo")
    suspend fun viderLots()

    @Insert
    suspend fun insererArticles(articles: List<ArticleOdooEntity>)

    @Insert
    suspend fun insererLots(lots: List<LotOdooEntity>)

    /**
     * Remplace tout le catalogue Odoo en une transaction : un article retiré d'Odoo cesse d'être
     * proposé. Sans risque pour les sessions : leurs lignes gardent leur instantané.
     */
    @Transaction
    suspend fun remplacerTout(articles: List<ArticleOdooEntity>, lots: List<LotOdooEntity>) {
        viderLots()
        viderArticles()
        insererArticles(articles)
        insererLots(lots)
    }
}
