package com.jdcosmetics.stockcollect.data.db

import com.jdcosmetics.stockcollect.data.db.dao.LigneOdooDao
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import androidx.room.Database
import androidx.room.RoomDatabase
import com.jdcosmetics.stockcollect.data.db.dao.*
import com.jdcosmetics.stockcollect.data.db.entity.*

/**
 * Base de données Room — StockCollect Mobile
 *
 * Version 1 : schéma initial avec 5 tables.
 * Version 2 : colonnes de synchronisation WiFi sur `sessions` (cf. [MIGRATION_1_2]).
 * Version 3 : table `magasins`, cache local de `GET /magasins` (cf. [MIGRATION_2_3]).
 * Version 4 : pré-commande (client, numéro, prix figé) et table `stock` (cf. [MIGRATION_3_4]).
 * Version 5 : catalogue Odoo séparé, catalogue de session, id Odoo et lot des lignes (cf. [MIGRATION_4_5]).
 * Version 6 : emplacement Odoo de la session, connexion par compte Odoo (cf. [MIGRATION_5_6]).
 * Version 7 : inventaire Odoo partiel ou complet, stock dans l'emplacement (cf. [MIGRATION_6_7]).
 * Version 8 : inventaire Odoo partagé, état du document, quantité envoyée (cf. [MIGRATION_7_8]).
 * Version 9 : copie des lignes du document Odoo d'une session partagée (cf. [MIGRATION_8_9]).
 * Version 10 : sous-emplacement d'une ligne comptée, nom d'emplacement des lignes Odoo (cf. [MIGRATION_9_10]).
 *
 * Incrémenter la version + ajouter une migration dans Migrations.kt à chaque changement de
 * schéma, et committer le JSON généré dans app/schemas/.
 */
@Database(
    entities = [
        ArticleEntity::class,
        ArtCodebarreEntity::class,
        SessionEntity::class,
        LigneCollecteEntity::class,
        ExportEntity::class,
        MagasinEntity::class,
        StockEntity::class,
        ArticleOdooEntity::class,
        LotOdooEntity::class,
        LigneOdooEntity::class
    ],
    version = 10,
    exportSchema = true   // Exporte le schéma JSON pour audit (dans app/schemas/)
)
abstract class StockCollectDatabase : RoomDatabase() {

    abstract fun articleDao(): ArticleDao
    abstract fun artCodebarreDao(): ArtCodebarreDao
    abstract fun sessionDao(): SessionDao
    abstract fun ligneCollecteDao(): LigneCollecteDao
    abstract fun exportDao(): ExportDao
    abstract fun magasinDao(): MagasinDao
    abstract fun stockDao(): StockDao
    abstract fun articleOdooDao(): ArticleOdooDao
    abstract fun ligneOdooDao(): LigneOdooDao
}
