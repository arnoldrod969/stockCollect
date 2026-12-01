package com.jdcosmetics.stockcollect.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Table : articles_odoo (ajoutée en version 5, TASK-32)
 *
 * Le catalogue Odoo, tel que `GET /catalog` d'odoo-api le sert. **Séparé de `articles`** (le
 * catalogue Nirgescom), par décision utilisateur : les deux systèmes ont des articles proches aux
 * désignations différentes, et leur correspondance viendra plus tard d'un champ Odoo portant le
 * code Nirgescom. Un import Odoo ne touche donc jamais `articles`, `art_codebarre` ni `stock`.
 *
 * La clé est l'id du produit dans Odoo, **pas son code** : dans cet Odoo, plus de 500
 * `default_code` sont portés par deux produits stockables. Le code n'est qu'indexé, et deux
 * articles de même code coexistent ; le magasinier choisit sur le nom.
 *
 * Remplacée en bloc à chaque import (`ArticleOdooDao.remplacerTout`) : aucune ligne de session
 * n'y renvoie par clé étrangère — une ligne garde son instantané (code, nom, id, lot).
 */
@Entity(
    tableName = "articles_odoo",
    indices = [
        Index(value = ["code_produit"]),
        Index(value = ["code_barre"]),
        Index(value = ["nom_produit"])
    ]
)
data class ArticleOdooEntity(
    @PrimaryKey
    @ColumnInfo(name = "id_produit_odoo")
    val idProduitOdoo: Long,

    /** Le `default_code` Odoo, celui qu'Odoo affiche entre crochets ; vide s'il n'en a pas. */
    @ColumnInfo(name = "code_produit")
    val codeProduit: String,

    @ColumnInfo(name = "code_barre")
    val codeBarre: String? = null,

    @ColumnInfo(name = "nom_produit")
    val nomProduit: String,

    /** Unité de mesure Odoo (« Pièce(s) », « kg »…), pour information. */
    @ColumnInfo(name = "unite")
    val unite: String? = null,

    /** Suivi par lot (ou numéro de série) dans Odoo : une ligne exige alors un lot. */
    @ColumnInfo(name = "suivi_lot")
    val suiviLot: Boolean = false,

    @ColumnInfo(name = "prix")
    val prix: Double = 0.0,

    @ColumnInfo(name = "date_import")
    val dateImport: String,

    /**
     * Quantité en stock dans l'emplacement choisi et ses enfants, lue avec le catalogue
     * (TASK-33.4). `null` : inconnue (catalogue lu sans emplacement, ou d'avant la v7) — jamais
     * confondue avec 0.
     */
    @ColumnInfo(name = "stock")
    val stock: Double? = null
)

/**
 * Table : lots_odoo (version 5) — les lots en stock dans l'emplacement du magasin, par article
 * Odoo suivi par lot. Proposés au magasinier ; un lot absent de la liste reste saisissable
 * (odoo-api le refusera s'il n'existe pas dans Odoo). Remplacée avec `articles_odoo`.
 */
@Entity(
    tableName = "lots_odoo",
    primaryKeys = ["id_produit_odoo", "nom_lot"]
)
data class LotOdooEntity(
    @ColumnInfo(name = "id_produit_odoo")
    val idProduitOdoo: Long,

    @ColumnInfo(name = "nom_lot")
    val nomLot: String
)
