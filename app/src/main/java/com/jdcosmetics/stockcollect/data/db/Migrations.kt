package com.jdcosmetics.stockcollect.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migrations de la base StockCollect.
 *
 * Jusqu'ici la base vivait avec `fallbackToDestructiveMigration()` : toute évolution d'entité
 * effaçait les sessions collectées sur la tablette. Ce fallback est retiré — une migration
 * manquante fait désormais échouer l'ouverture de la base, ce qui est très préférable à une
 * perte de données silencieuse au retour d'un magasinier.
 *
 * Règle : toute modification d'entité s'accompagne d'une migration ici et du schéma JSON
 * correspondant dans `app/schemas/`, committé.
 */

/**
 * 1 → 2 : colonnes de synchronisation WiFi sur `sessions` (contrat API §5).
 *
 * Les cinq colonnes sont ajoutées en une seule migration plutôt qu'au fil de l'eau : le parc de
 * tablettes se met à jour rarement, autant ne le faire migrer qu'une fois.
 *
 * Les colonnes NOT NULL portent un DEFAULT parce que SQLite l'exige pour un ALTER TABLE ADD
 * COLUMN sur une table qui contient déjà des lignes. Ces DEFAULT doivent correspondre au caractère
 * près aux `@ColumnInfo(defaultValue = ...)` de SessionEntity, sinon Room rejette la base au
 * démarrage en signalant un schéma divergent.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Nullable : SQLite ne sait pas générer d'UUID, les sessions déjà en base le recevront
        // à leur première synchronisation.
        db.execSQL("ALTER TABLE sessions ADD COLUMN uuid_session TEXT")

        db.execSQL(
            "ALTER TABLE sessions ADD COLUMN statut_sync TEXT NOT NULL DEFAULT 'NON_SYNCHRONISEE'"
        )
        db.execSQL("ALTER TABLE sessions ADD COLUMN date_derniere_tentative TEXT")
        db.execSQL("ALTER TABLE sessions ADD COLUMN nb_tentatives INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE sessions ADD COLUMN message_erreur_sync TEXT")
    }
}

/**
 * 2 → 3 : table `magasins`, cache local de `GET /magasins`.
 *
 * Rien à convertir — la table est simplement créée vide, et l'écran Paramètres reste bloqué tant
 * qu'elle l'est. C'est voulu : aucun magasin non vérifié contre le serveur ne doit pouvoir exister.
 *
 * Le `CREATE TABLE` doit correspondre au caractère près à celui que Room génère dans
 * `app/schemas/3.json`, backticks et ordre des colonnes compris. `MigrationTest` le vérifie.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `magasins` (" +
                "`code_magasin` TEXT NOT NULL, " +
                "`nom_magasin` TEXT, " +
                "`date_import` TEXT NOT NULL, " +
                "PRIMARY KEY(`code_magasin`))"
        )
    }
}

/**
 * 3 → 4 : pré-commande (SPEC §2.1, §8) et stock Nirgescom (SPEC §9), en une seule migration pour
 * ne faire migrer le parc qu'une fois.
 *
 * - `sessions.nom_client`, `sessions.num_document` : nullables, un inventaire n'en a pas ;
 * - `lignes_collecte.prix_vente_snap` : prix rayon figé à l'ajout, null pour un inventaire ;
 * - table `stock`, créée vide : le premier téléchargement la remplit.
 *
 * Le `CREATE TABLE` doit correspondre au caractère près à `app/schemas/4.json`.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN nom_client TEXT")
        db.execSQL("ALTER TABLE sessions ADD COLUMN num_document TEXT")
        db.execSQL("ALTER TABLE lignes_collecte ADD COLUMN prix_vente_snap REAL")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `stock` (" +
                "`code_produit` TEXT NOT NULL, " +
                "`quantite` REAL NOT NULL, " +
                "PRIMARY KEY(`code_produit`))"
        )
    }
}

/**
 * 4 → 5 : catalogue Odoo (TASK-32).
 *
 * - tables `articles_odoo` et `lots_odoo`, créées vides : le premier import Odoo les remplit ;
 * - `sessions.catalogue`, `'NIRGESCOM'` pour toutes les sessions existantes ;
 * - `lignes_collecte` **reconstruite**, pour retirer sa clé étrangère vers `articles` (une ligne
 *   peut désormais venir d'`articles_odoo`) et ajouter `id_produit_odoo` et `lot`. SQLite ne sait
 *   pas retirer une contrainte : nouvelle table, recopie de **toutes** les lignes avec leur
 *   `id_ligne`, puis échange. Les sessions non envoyées gardent leurs lignes à l'identique, et
 *   l'`AUTOINCREMENT` repart après le plus grand id recopié.
 *
 * Les `CREATE` doivent correspondre au caractère près à `app/schemas/5.json`.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `articles_odoo` (" +
                "`id_produit_odoo` INTEGER NOT NULL, " +
                "`code_produit` TEXT NOT NULL, " +
                "`code_barre` TEXT, " +
                "`nom_produit` TEXT NOT NULL, " +
                "`unite` TEXT, " +
                "`suivi_lot` INTEGER NOT NULL, " +
                "`prix` REAL NOT NULL, " +
                "`date_import` TEXT NOT NULL, " +
                "PRIMARY KEY(`id_produit_odoo`))"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_articles_odoo_code_produit` " +
                "ON `articles_odoo` (`code_produit`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_articles_odoo_code_barre` " +
                "ON `articles_odoo` (`code_barre`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_articles_odoo_nom_produit` " +
                "ON `articles_odoo` (`nom_produit`)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `lots_odoo` (" +
                "`id_produit_odoo` INTEGER NOT NULL, " +
                "`nom_lot` TEXT NOT NULL, " +
                "PRIMARY KEY(`id_produit_odoo`, `nom_lot`))"
        )

        db.execSQL("ALTER TABLE sessions ADD COLUMN catalogue TEXT NOT NULL DEFAULT 'NIRGESCOM'")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `lignes_collecte_v5` (" +
                "`id_ligne` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`id_session` INTEGER NOT NULL, " +
                "`code_produit` TEXT NOT NULL, " +
                "`code_barre_scanne` TEXT, " +
                "`nom_produit_snap` TEXT NOT NULL, " +
                "`quantite` REAL NOT NULL, " +
                "`date_saisie` TEXT NOT NULL, " +
                "`prix_vente_snap` REAL, " +
                "`id_produit_odoo` INTEGER, " +
                "`lot` TEXT, " +
                "FOREIGN KEY(`id_session`) REFERENCES `sessions`(`id_session`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        db.execSQL(
            "INSERT INTO `lignes_collecte_v5` (`id_ligne`, `id_session`, `code_produit`, " +
                "`code_barre_scanne`, `nom_produit_snap`, `quantite`, `date_saisie`, " +
                "`prix_vente_snap`) " +
                "SELECT `id_ligne`, `id_session`, `code_produit`, `code_barre_scanne`, " +
                "`nom_produit_snap`, `quantite`, `date_saisie`, `prix_vente_snap` " +
                "FROM `lignes_collecte`"
        )
        db.execSQL("DROP TABLE `lignes_collecte`")
        db.execSQL("ALTER TABLE `lignes_collecte_v5` RENAME TO `lignes_collecte`")
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_lignes_collecte_id_session` " +
                "ON `lignes_collecte` (`id_session`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_lignes_collecte_code_produit` " +
                "ON `lignes_collecte` (`code_produit`)"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_lignes_collecte_id_produit_odoo` " +
                "ON `lignes_collecte` (`id_produit_odoo`)"
        )
    }
}

/**
 * 5 → 6 : connexion par compte Odoo (TASK-33.2). `sessions.emplacement_id`, nullable : les
 * sessions existantes n'en ont pas (Nirgescom, ou Odoo d'avant la connexion par compte).
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN emplacement_id INTEGER")
    }
}

/**
 * 6 → 7 : inventaire Odoo partiel ou complet, stock dans l'emplacement (TASK-33.4).
 * `sessions.mode_inventaire` et `articles_odoo.stock`, nullables : rien d'existant n'a de mode
 * (odoo-api traite l'absence en partiel), ni de stock connu avant le prochain téléchargement.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN mode_inventaire TEXT")
        db.execSQL("ALTER TABLE articles_odoo ADD COLUMN stock REAL")
    }
}

/**
 * 7 → 8 : inventaire Odoo partagé (TASK-34.2). Le document Odoo rattaché, son état et quand il a
 * été lu ; par ligne, la quantité reçue au dernier envoi. Tout nullable : aucune session existante
 * n'est rattachée, aucune ligne n'a été envoyée par cette voie — rien n'est inventé.
 */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN inventaire_odoo_id INTEGER")
        db.execSQL("ALTER TABLE sessions ADD COLUMN etat_odoo TEXT")
        db.execSQL("ALTER TABLE sessions ADD COLUMN etat_odoo_lu_le TEXT")
        db.execSQL("ALTER TABLE lignes_collecte ADD COLUMN quantite_envoyee REAL")
    }
}

/**
 * Version 8 → 9 (TASK-34.4) : `lignes_odoo`, la copie des lignes du document Odoo de chaque session
 * partagée (On Hand, compté, écart, part, conflit), remplacée à chaque lecture. Table neuve, vide :
 * rien n'est inventé, elle se remplit au prochain envoi ou « Rafraîchir ». SQL identique au
 * `createSql` de Room (schéma 9.json).
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `lignes_odoo` (`id_session` INTEGER NOT NULL, " +
                "`id_produit_odoo` INTEGER NOT NULL, `lot` TEXT NOT NULL, `emplacement_id` INTEGER NOT NULL, " +
                "`produit` TEXT, `code_produit` TEXT, `theorique` REAL, `compte` REAL, `ecart` REAL, " +
                "`compte_tablettes` REAL, `part` REAL, `prefill` INTEGER NOT NULL, `conflit_nature` TEXT, " +
                "`conflit_valeur_odoo` REAL, `conflit_valeur_tablettes` REAL, `conflit_modifie_par` TEXT, " +
                "`conflit_modifie_le` TEXT, PRIMARY KEY(`id_session`, `id_produit_odoo`, `lot`, `emplacement_id`))"
        )
    }
}

/**
 * Version 10 (TASK-34.8) : une ligne d'inventaire Odoo complet peut être comptée dans un
 * sous-emplacement (`lignes_collecte.emplacement_id`, null = celui de la session), et la copie
 * du document garde le nom de l'emplacement de chaque ligne (`lignes_odoo.emplacement`). Deux
 * colonnes nullables : rien n'est inventé pour les lignes existantes.
 */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `lignes_collecte` ADD COLUMN `emplacement_id` INTEGER")
        db.execSQL("ALTER TABLE `lignes_odoo` ADD COLUMN `emplacement` TEXT")
    }
}

/**
 * Version 11 (TASK-35) : rejoindre un document ouvert dans Odoo web. La session garde le
 * pré-remplissage de Compté de son document (`sessions.preremplissage_odoo`), et la copie du
 * document la base gardée par le choix « additionner » (`lignes_odoo.base_odoo`). Deux colonnes
 * nullables : rien n'est inventé pour l'existant.
 */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `sessions` ADD COLUMN `preremplissage_odoo` TEXT")
        db.execSQL("ALTER TABLE `lignes_odoo` ADD COLUMN `base_odoo` REAL")
    }
}

/** Toutes les migrations, dans l'ordre. À passer à `Room.databaseBuilder().addMigrations(...)`. */
val MIGRATIONS = arrayOf(
    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7,
    MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
)
