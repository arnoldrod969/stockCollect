package com.jdcosmetics.stockcollect.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Rejoue la migration sur une vraie base SQLite.
 *
 * `runMigrationsAndValidate` compare le schéma obtenu à `app/schemas/2.json` : c'est ce qui
 * attrape un `DEFAULT` de migration qui ne correspondrait pas au `@ColumnInfo(defaultValue = ...)`
 * de l'entité. Sans ce test, la divergence ne se manifesterait qu'au premier lancement sur une
 * tablette déjà en version 1 — c'est-à-dire chez le magasinier, en pleine collecte.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val nomBase = "migration-test.db"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        StockCollectDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migration1vers2_conserveLesSessionsExistantes() {
        // Une base en version 1, avec une session déjà collectée.
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, date_heure_cloture,
                     statut, lieu, observations, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-09-17T10:00:00', NULL,
                        'BROUILLON', 'NGOYA I', 'collecte du matin', 3)
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 2, true, MIGRATION_1_2)

        db.query("SELECT * FROM sessions WHERE id_session = 1").use { curseur ->
            assertTrue("La session de la v1 doit survivre à la migration", curseur.moveToFirst())

            // Les données collectées avant la migration sont intactes.
            assertEquals("INVENTAIRE", curseur.getString(curseur.getColumnIndexOrThrow("type_operation")))
            assertEquals("NGOYA I", curseur.getString(curseur.getColumnIndexOrThrow("lieu")))
            assertEquals("collecte du matin", curseur.getString(curseur.getColumnIndexOrThrow("observations")))
            assertEquals(3, curseur.getInt(curseur.getColumnIndexOrThrow("nb_lignes")))

            // Les colonnes de synchro prennent leurs valeurs par défaut.
            assertEquals(
                "NON_SYNCHRONISEE",
                curseur.getString(curseur.getColumnIndexOrThrow("statut_sync"))
            )
            assertEquals(0, curseur.getInt(curseur.getColumnIndexOrThrow("nb_tentatives")))

            // SQLite ne sait pas générer d'UUID : les sessions d'avant la migration n'en ont pas
            // encore, il sera posé à la première synchronisation.
            assertTrue(curseur.isNull(curseur.getColumnIndexOrThrow("uuid_session")))
            assertTrue(curseur.isNull(curseur.getColumnIndexOrThrow("date_derniere_tentative")))
            assertTrue(curseur.isNull(curseur.getColumnIndexOrThrow("message_erreur_sync")))
        }
    }

    @Test
    fun migration1vers2_baseVide() {
        helper.createDatabase(nomBase, 1).close()
        // Valide le schéma seul : aucune ligne à convertir, mais la structure doit correspondre.
        helper.runMigrationsAndValidate(nomBase, 2, true, MIGRATION_1_2)
    }

    @Test
    fun migration2vers3_creeLaTableMagasinsVide() {
        helper.createDatabase(nomBase, 2).close()

        val db = helper.runMigrationsAndValidate(nomBase, 3, true, MIGRATION_2_3)

        // Vide et non pré-remplie : l'écran Paramètres reste bloqué tant que la liste n'a pas été
        // récupérée auprès du serveur, c'est tout l'intérêt de la sélection obligatoire.
        db.query("SELECT COUNT(*) FROM magasins").use { curseur ->
            assertTrue(curseur.moveToFirst())
            assertEquals(0, curseur.getInt(0))
        }
    }

    @Test
    fun migration1vers3_enchaineeConserveLesSessions() {
        // Le vrai cas du parc : une tablette restée en v1 saute directement en v3.
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, date_heure_cloture,
                     statut, lieu, observations, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-09-17T10:00:00', NULL,
                        'BROUILLON', 'NGOYA I', NULL, 3)
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 3, true, *MIGRATIONS)

        db.query("SELECT lieu FROM sessions WHERE id_session = 1").use { curseur ->
            assertTrue(curseur.moveToFirst())
            // `lieu` devient un instantané du magasin, mais les anciennes valeurs libres restent.
            assertEquals("NGOYA I", curseur.getString(0))
        }
    }

    @Test
    fun migration3vers4_inventairesIntacts_colonnesCommandeNulles_stockVide() {
        helper.createDatabase(nomBase, 3).use { db ->
            db.execSQL(
                """
                INSERT INTO articles (code_produit, code_barre_principal, nom_produit,
                                      quantite_ref, prix, date_import)
                VALUES ('P01', 'CB01', 'ARTICLE UN', 0.0, 1500.0, '2026-09-20T09:00:00')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-09-20T09:00:00', 'CLOTUREE', 'DEPOT A', 1)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO lignes_collecte (id_ligne, id_session, code_produit, code_barre_scanne,
                                             nom_produit_snap, quantite, date_saisie)
                VALUES (1, 1, 'P01', 'CB01', 'ARTICLE UN', 4.0, '2026-09-20T09:10:00')
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 4, true, MIGRATION_3_4)

        db.query("SELECT type_operation, nom_client, num_document FROM sessions WHERE id_session = 1")
            .use { curseur ->
                assertTrue(curseur.moveToFirst())
                assertEquals("INVENTAIRE", curseur.getString(0))
                // Un inventaire n'a ni client ni numéro : l'API exige null pour les deux.
                assertTrue(curseur.isNull(1))
                assertTrue(curseur.isNull(2))
            }
        db.query("SELECT quantite, prix_vente_snap FROM lignes_collecte WHERE id_ligne = 1").use { curseur ->
            assertTrue(curseur.moveToFirst())
            assertEquals(4.0, curseur.getDouble(0), 0.0)
            // Pas de prix figé pour une ligne d'inventaire : prix_vente doit partir à null.
            assertTrue(curseur.isNull(1))
        }
        db.query("SELECT COUNT(*) FROM stock").use { curseur ->
            assertTrue(curseur.moveToFirst())
            assertEquals(0, curseur.getInt(0))
        }
    }

    @Test
    fun migration1vers4_enchainee() {
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, date_heure_cloture,
                     statut, lieu, observations, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-09-17T10:00:00', NULL,
                        'BROUILLON', 'NGOYA I', NULL, 0)
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 4, true, *MIGRATIONS)

        db.query("SELECT lieu, statut_sync, num_document FROM sessions WHERE id_session = 1").use { curseur ->
            assertTrue(curseur.moveToFirst())
            assertEquals("NGOYA I", curseur.getString(0))
            assertEquals("NON_SYNCHRONISEE", curseur.getString(1))
            assertNull(curseur.getString(2))
        }
    }

    /**
     * 4 → 5 (TASK-32) : la table des lignes est reconstruite. Des sessions **non envoyées** —
     * un inventaire clôturé et une pré-commande en brouillon — doivent garder chaque ligne à
     * l'identique (id, code, code-barres, nom, quantité, prix figé), et rester Nirgescom.
     */
    @Test
    fun migration4vers5_lignesNonEnvoyeesIntactes_sessionsNirgescom_tablesOdooVides() {
        helper.createDatabase(nomBase, 4).use { db ->
            db.execSQL(
                """
                INSERT INTO articles (code_produit, code_barre_principal, nom_produit,
                                      quantite_ref, prix, date_import)
                VALUES ('P01', 'CB01', 'ARTICLE UN', 0.0, 1500.0, '2026-11-10T09:00:00'),
                       ('P02', NULL, 'ARTICLE DEUX', 0.0, 250.5, '2026-11-10T09:00:00')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, date_heure_cloture, statut,
                     lieu, nb_lignes, uuid_session, statut_sync, nb_tentatives, nom_client,
                     num_document)
                VALUES (1, 'INVENTAIRE', '2026-11-10T09:00:00', '2026-11-10T10:00:00',
                        'CLOTUREE', 'DEPOT A', 2, '0fa48e44-b49f-42dc-bd1b-133a72e1f3a4',
                        'ECHEC_SYNC', 1, NULL, NULL),
                       (2, 'COMMANDE', '2026-11-10T11:00:00', NULL, 'BROUILLON', 'DEPOT A', 1,
                        '1fa48e44-b49f-42dc-bd1b-133a72e1f3a4', 'NON_SYNCHRONISEE', 0,
                        'BAKANG', 'CMD-WH-T1-20261110-0001')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO lignes_collecte (id_ligne, id_session, code_produit, code_barre_scanne,
                                             nom_produit_snap, quantite, date_saisie,
                                             prix_vente_snap)
                VALUES (7, 1, 'P01', 'CB01', 'ARTICLE UN', 4.25, '2026-11-10T09:10:00', NULL),
                       (8, 1, 'P02', NULL, 'ARTICLE DEUX', 0.0, '2026-11-10T09:11:00', NULL),
                       (12, 2, 'P01', 'CB01', 'ARTICLE UN', 3.0, '2026-11-10T11:05:00', 1500.0)
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 5, true, MIGRATION_4_5)

        db.query(
            "SELECT id_ligne, id_session, code_produit, code_barre_scanne, nom_produit_snap, " +
                "quantite, date_saisie, prix_vente_snap, id_produit_odoo, lot " +
                "FROM lignes_collecte ORDER BY id_ligne"
        ).use { c ->
            val lignes = mutableListOf<String>()
            while (c.moveToNext()) {
                lignes += listOf(
                    c.getLong(0), c.getLong(1), c.getString(2),
                    if (c.isNull(3)) null else c.getString(3), c.getString(4), c.getDouble(5),
                    c.getString(6), if (c.isNull(7)) null else c.getDouble(7),
                    if (c.isNull(8)) null else c.getLong(8), if (c.isNull(9)) null else c.getString(9)
                ).joinToString("|")
            }
            assertEquals(
                listOf(
                    "7|1|P01|CB01|ARTICLE UN|4.25|2026-11-10T09:10:00|null|null|null",
                    "8|1|P02|null|ARTICLE DEUX|0.0|2026-11-10T09:11:00|null|null|null",
                    "12|2|P01|CB01|ARTICLE UN|3.0|2026-11-10T11:05:00|1500.0|null|null"
                ),
                lignes
            )
        }
        db.query("SELECT id_session, catalogue, statut, statut_sync, num_document FROM sessions ORDER BY id_session")
            .use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("NIRGESCOM", c.getString(1))
                assertEquals("ECHEC_SYNC", c.getString(3))
                assertTrue(c.moveToNext())
                assertEquals("NIRGESCOM", c.getString(1))
                assertEquals("BROUILLON", c.getString(2))
                assertEquals("CMD-WH-T1-20261110-0001", c.getString(4))
            }
        // L'autoincrement repart après le plus grand id recopié : pas de collision d'id_ligne.
        db.execSQL(
            "INSERT INTO lignes_collecte (id_session, code_produit, nom_produit_snap, quantite, " +
                "date_saisie) VALUES (2, 'P02', 'ARTICLE DEUX', 1.0, '2026-11-16T08:00:00')"
        )
        db.query("SELECT MAX(id_ligne) FROM lignes_collecte").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(13L, c.getLong(0))
        }
        // La cascade de suppression des sessions vers leurs lignes est conservée.
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("DELETE FROM sessions WHERE id_session = 1")
        db.query("SELECT COUNT(*) FROM lignes_collecte WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT (SELECT COUNT(*) FROM articles_odoo) + (SELECT COUNT(*) FROM lots_odoo)")
            .use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0, c.getInt(0))
            }
        // Le catalogue Nirgescom n'est pas touché.
        db.query("SELECT COUNT(*) FROM articles").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2, c.getInt(0))
        }
    }

    /**
     * 5 → 6 (TASK-33.2) : `sessions.emplacement_id`, nullable. Une session Odoo non envoyée
     * d'avant la connexion par compte garde tout, sans emplacement : l'envoi la refusera plutôt
     * que d'en inventer un.
     */
    @Test
    fun migration5vers6_sessionsIntactes_sansEmplacement() {
        helper.createDatabase(nomBase, 5).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, date_heure_cloture, statut,
                     lieu, nb_lignes, uuid_session, statut_sync, nb_tentatives, catalogue)
                VALUES (1, 'INVENTAIRE', '2026-11-12T09:00:00', '2026-11-12T10:00:00',
                        'CLOTUREE', 'WH/STOCK', 1, '2fa48e44-b49f-42dc-bd1b-133a72e1f3a4',
                        'ECHEC_SYNC', 2, 'ODOO')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO lignes_collecte (id_ligne, id_session, code_produit, nom_produit_snap,
                                             quantite, date_saisie, id_produit_odoo, lot)
                VALUES (3, 1, 'P01', 'ARTICLE UN', 2.0, '2026-11-12T09:10:00', 4512, 'L2026-11')
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 6, true, MIGRATION_5_6)

        db.query("SELECT catalogue, statut_sync, nb_tentatives, lieu, emplacement_id FROM sessions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("ODOO", c.getString(0))
            assertEquals("ECHEC_SYNC", c.getString(1))
            assertEquals(2, c.getInt(2))
            assertEquals("WH/STOCK", c.getString(3))
            assertTrue(c.isNull(4))
        }
        db.query("SELECT id_produit_odoo, lot, quantite FROM lignes_collecte WHERE id_ligne = 3").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(4512L, c.getLong(0))
            assertEquals("L2026-11", c.getString(1))
            assertEquals(2.0, c.getDouble(2), 0.0)
        }
        db.execSQL("UPDATE sessions SET emplacement_id = 8 WHERE id_session = 1")
        db.query("SELECT emplacement_id FROM sessions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(8L, c.getLong(0))
        }
    }

    /**
     * 6 → 7 (TASK-33.4) : `sessions.mode_inventaire` et `articles_odoo.stock`, nullables. Une
     * session Odoo d'avant garde tout, sans mode (odoo-api la traitera en partiel) ; un article
     * Odoo garde ses lots, son stock devient inconnu — jamais 0 — jusqu'au prochain téléchargement.
     */
    @Test
    fun migration6vers7_sansModeNiStockInvente() {
        helper.createDatabase(nomBase, 6).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes,
                     uuid_session, statut_sync, nb_tentatives, catalogue, emplacement_id)
                VALUES (1, 'INVENTAIRE', '2026-11-16T09:00:00', 'BROUILLON', 'WH/STOCK', 0,
                        '6d0b6a52-4f8e-4a3c-9a35-0d9b8d1f2c11', 'NON_SYNCHRONISEE', 0, 'ODOO', 8)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO articles_odoo (id_produit_odoo, code_produit, code_barre, nom_produit,
                                           unite, suivi_lot, prix, date_import)
                VALUES (4512, 'P01', '6001234567890', 'ARTICLE UN', 'Pièce(s)', 1, 1500.0,
                        '2026-11-16T08:00:00')
                """.trimIndent()
            )
            db.execSQL("INSERT INTO lots_odoo (id_produit_odoo, nom_lot) VALUES (4512, 'L2026-11')")
        }

        val db = helper.runMigrationsAndValidate(nomBase, 7, true, MIGRATION_6_7)

        db.query("SELECT emplacement_id, mode_inventaire, catalogue FROM sessions").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(8L, c.getLong(0))
            assertTrue(c.isNull(1))
            assertEquals("ODOO", c.getString(2))
        }
        db.query("SELECT stock, nom_produit FROM articles_odoo WHERE id_produit_odoo = 4512").use { c ->
            assertTrue(c.moveToFirst())
            assertTrue(c.isNull(0))
            assertEquals("ARTICLE UN", c.getString(1))
        }
        db.query("SELECT COUNT(*) FROM lots_odoo").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
    }

    /**
     * 7 → 8 (TASK-34.2) : un brouillon Odoo et ses lignes passent tels quels, sans document Odoo
     * rattaché ni état inventé ; aucune ligne n'est réputée envoyée (toutes restent retirables).
     */
    @Test
    fun migration7vers8_rienNEstRattacheNiEnvoye() {
        helper.createDatabase(nomBase, 7).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes,
                     uuid_session, statut_sync, nb_tentatives, catalogue, emplacement_id, mode_inventaire)
                VALUES (1, 'INVENTAIRE', '2026-12-01T09:00:00', 'BROUILLON', 'WH/MAGASIN CENTRAL PF', 1,
                        '6d0b6a52-4f8e-4a3c-9a35-0d9b8d1f2c11', 'NON_SYNCHRONISEE', 0, 'ODOO', 8, 'COMPLET')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO lignes_collecte
                    (id_ligne, id_session, code_produit, nom_produit_snap, quantite, date_saisie,
                     id_produit_odoo, lot)
                VALUES (7, 1, '00104', 'ARTICLE', 3.0, '2026-12-01T09:05:00', 32139, '001')
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 8, true, MIGRATION_7_8)

        db.query(
            "SELECT inventaire_odoo_id, etat_odoo, etat_odoo_lu_le, mode_inventaire, statut FROM sessions"
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertTrue(c.isNull(0))
            assertTrue(c.isNull(1))
            assertTrue(c.isNull(2))
            assertEquals("COMPLET", c.getString(3))
            assertEquals("BROUILLON", c.getString(4))
        }
        db.query("SELECT id_ligne, quantite, quantite_envoyee, lot FROM lignes_collecte").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(7L, c.getLong(0))
            assertEquals(3.0, c.getDouble(1), 0.0)
            assertTrue(c.isNull(2))
            assertEquals("001", c.getString(3))
        }
    }

    @Test
    fun migration1vers8_enchainee() {
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-01-10T09:00:00', 'CLOTUREE', 'DEPOT A', 0)
                """.trimIndent()
            )
        }
        val db = helper.runMigrationsAndValidate(nomBase, 8, true, *MIGRATIONS)
        db.query("SELECT catalogue, inventaire_odoo_id FROM sessions WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("NIRGESCOM", c.getString(0))
            assertTrue(c.isNull(1))
        }
    }

    @Test
    fun migration8vers9_copieDesLignesOdooVide_sessionsIntactes() {
        helper.createDatabase(nomBase, 8).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes,
                     uuid_session, statut_sync, nb_tentatives, catalogue, emplacement_id, mode_inventaire,
                     inventaire_odoo_id, etat_odoo)
                VALUES (1, 'INVENTAIRE', '2026-12-01T09:00:00', 'BROUILLON', 'WH/MAGASIN CENTRAL PF', 1,
                        '6d0b6a52-4f8e-4a3c-9a35-0d9b8d1f2c11', 'NON_SYNCHRONISEE', 0, 'ODOO', 8, 'PARTIEL',
                        4795, 'EN_COURS')
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 9, true, MIGRATION_8_9)

        db.query("SELECT COUNT(*) FROM lignes_odoo").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT inventaire_odoo_id, etat_odoo FROM sessions WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(4795L, c.getLong(0))
            assertEquals("EN_COURS", c.getString(1))
        }
    }

    @Test
    fun migration9vers10_lignesSansSousEmplacement_copieSansNomDEmplacement() {
        helper.createDatabase(nomBase, 9).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes,
                     uuid_session, statut_sync, nb_tentatives, catalogue, emplacement_id, mode_inventaire,
                     inventaire_odoo_id, etat_odoo)
                VALUES (1, 'INVENTAIRE', '2026-12-01T09:00:00', 'BROUILLON', 'WH/MAGASIN CENTRAL PF', 1,
                        '6d0b6a52-4f8e-4a3c-9a35-0d9b8d1f2c11', 'NON_SYNCHRONISEE', 0, 'ODOO', 8, 'COMPLET',
                        4808, 'EN_COURS')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO lignes_collecte
                    (id_ligne, id_session, code_produit, nom_produit_snap, quantite, date_saisie,
                     id_produit_odoo, lot, quantite_envoyee)
                VALUES (5, 1, '00018', 'CREME FACIALE', 4.0, '2026-12-01T09:10:00', 31118, '221', 4.0)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO lignes_odoo (id_session, id_produit_odoo, lot, emplacement_id, theorique, prefill)
                VALUES (1, 31118, '221', 165, 5.0, 1)
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 10, true, MIGRATION_9_10)

        db.query("SELECT quantite, quantite_envoyee, lot, emplacement_id FROM lignes_collecte WHERE id_ligne = 5").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(4.0, c.getDouble(0), 0.0)
            assertEquals(4.0, c.getDouble(1), 0.0)
            assertEquals("221", c.getString(2))
            assertTrue(c.isNull(3))
        }
        db.query("SELECT theorique, emplacement FROM lignes_odoo").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(5.0, c.getDouble(0), 0.0)
            assertTrue(c.isNull(1))
        }
    }

    @Test
    fun migration10vers11_sansPreremplissageNiBaseInventes() {
        helper.createDatabase(nomBase, 10).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes,
                     uuid_session, statut_sync, nb_tentatives, catalogue, emplacement_id, mode_inventaire,
                     inventaire_odoo_id, etat_odoo)
                VALUES (1, 'INVENTAIRE', '2026-12-01T09:00:00', 'BROUILLON', 'WH/MAGASIN CENTRAL PF', 1,
                        '6d0b6a52-4f8e-4a3c-9a35-0d9b8d1f2c11', 'NON_SYNCHRONISEE', 0, 'ODOO', 8, 'COMPLET',
                        4808, 'EN_COURS')
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO lignes_odoo (id_session, id_produit_odoo, lot, emplacement_id, theorique, compte, prefill, emplacement)
                VALUES (1, 31118, '221', 165, 5.0, 4.0, 1, 'WH/MAGASIN CENTRAL PF/Retours')
                """.trimIndent()
            )
        }

        val db = helper.runMigrationsAndValidate(nomBase, 11, true, MIGRATION_10_11)

        db.query("SELECT mode_inventaire, inventaire_odoo_id, preremplissage_odoo FROM sessions WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("COMPLET", c.getString(0))
            assertEquals(4808L, c.getLong(1))
            assertTrue(c.isNull(2))
        }
        db.query("SELECT compte, emplacement, base_odoo FROM lignes_odoo").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(4.0, c.getDouble(0), 0.0)
            assertEquals("WH/MAGASIN CENTRAL PF/Retours", c.getString(1))
            assertTrue(c.isNull(2))
        }
    }

    @Test
    fun migration1vers11_enchainee() {
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-01-10T09:00:00', 'CLOTUREE', 'DEPOT A', 0)
                """.trimIndent()
            )
        }
        val db = helper.runMigrationsAndValidate(nomBase, 11, true, *MIGRATIONS)
        db.query("SELECT statut, preremplissage_odoo FROM sessions WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("CLOTUREE", c.getString(0))
            assertTrue(c.isNull(1))
        }
    }

    @Test
    fun migration1vers10_enchainee() {
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-01-10T09:00:00', 'CLOTUREE', 'DEPOT A', 0)
                """.trimIndent()
            )
        }
        val db = helper.runMigrationsAndValidate(nomBase, 10, true, *MIGRATIONS)
        db.query("SELECT statut FROM sessions WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("CLOTUREE", c.getString(0))
        }
    }

    @Test
    fun migration1vers9_enchainee() {
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-01-10T09:00:00', 'CLOTUREE', 'DEPOT A', 0)
                """.trimIndent()
            )
        }
        val db = helper.runMigrationsAndValidate(nomBase, 9, true, *MIGRATIONS)
        db.query("SELECT catalogue FROM sessions WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("NIRGESCOM", c.getString(0))
        }
    }

    @Test
    fun migration1vers7_enchainee() {
        helper.createDatabase(nomBase, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions
                    (id_session, type_operation, date_heure_debut, statut, lieu, nb_lignes)
                VALUES (1, 'INVENTAIRE', '2026-01-10T09:00:00', 'CLOTUREE', 'DEPOT A', 0)
                """.trimIndent()
            )
        }
        val db = helper.runMigrationsAndValidate(nomBase, 7, true, *MIGRATIONS)
        db.query("SELECT catalogue FROM sessions WHERE id_session = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("NIRGESCOM", c.getString(0))
        }
    }
}
