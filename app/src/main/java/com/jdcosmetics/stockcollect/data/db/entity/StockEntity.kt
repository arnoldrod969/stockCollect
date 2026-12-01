package com.jdcosmetics.stockcollect.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Table : stock
 *
 * Copie locale du stock réel Nirgescom **du dépôt réglé** (`GET /stock?magasin=`, SPEC §9),
 * consultée hors ligne : le WiFi ne porte pas dans toutes les allées. Remplacée en bloc à chaque
 * téléchargement ; la date de lecture côté serveur (`arrete_le`) et l'`ETag` vivent dans
 * `ParametresSync`, comme ceux du catalogue.
 *
 * Pas de clé étrangère vers `articles` : le stock peut citer un article absent du catalogue de la
 * tablette, et un réimport du catalogue ne doit pas buter dessus. Le rapprochement se fait par
 * `code_produit`, à l'affichage. Ajoutée en version 4.
 */
@Entity(tableName = "stock")
data class StockEntity(

    @PrimaryKey
    @ColumnInfo(name = "code_produit")
    val codeProduit: String,

    /** Stock réel (`stReel`), éventuellement négatif : Nirgescom l'accepte, la tablette l'affiche tel quel. */
    @ColumnInfo(name = "quantite")
    val quantite: Double
)
