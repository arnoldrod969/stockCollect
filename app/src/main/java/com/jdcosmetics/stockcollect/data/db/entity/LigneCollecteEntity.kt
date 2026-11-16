package com.jdcosmetics.stockcollect.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Table : lignes_collecte
 * Détail des articles saisis dans chaque session.
 *
 * nom_produit_snap : copie défensive du nom au moment de la saisie.
 * Protège l'historique en cas de réimport du catalogue.
 */
@Entity(
    tableName = "lignes_collecte",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id_session"],
            childColumns = ["id_session"],
            onDelete = ForeignKey.CASCADE
        ),
    ],
    // Plus de clé étrangère vers `articles` depuis la version 5 : une ligne peut venir du catalogue
    // Odoo (`articles_odoo`), et SQLite ne sait pas viser deux tables. Elle n'était d'ailleurs
    // jamais sollicitée — aucun article n'est jamais supprimé — et la ligne garde son instantané.
    indices = [
        Index(value = ["id_session"]),
        Index(value = ["code_produit"]),
        Index(value = ["id_produit_odoo"])
    ]
)
data class LigneCollecteEntity(

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id_ligne")
    val idLigne: Long = 0,

    @ColumnInfo(name = "id_session")
    val idSession: Long,

    @ColumnInfo(name = "code_produit")
    val codeProduit: String,

    // Code-barres utilisé lors du scan — null si ajout par recherche textuelle
    @ColumnInfo(name = "code_barre_scanne")
    val codeBarreScanne: String? = null,

    // Snapshot du nom au moment de la saisie
    @ColumnInfo(name = "nom_produit_snap")
    val nomProduitSnap: String,

    // Doit être >= 0 (0 accepté pour inventaire)
    @ColumnInfo(name = "quantite")
    val quantite: Double,

    @ColumnInfo(name = "date_saisie")
    val dateSaisie: String,

    /**
     * Prix rayon de l'article au moment où il entre dans une pré-commande, envoyé tel quel dans
     * `prix_vente`. Figé comme [nomProduitSnap] : une mise à jour du catalogue ne change pas une
     * commande déjà saisie, ni le total annoncé au client. Null pour un inventaire (l'API exige
     * alors `prix_vente = null`). Ajouté en version 4.
     */
    @ColumnInfo(name = "prix_vente_snap")
    val prixVenteSnap: Double? = null,

    /**
     * L'id du produit Odoo d'une ligne de session Odoo (version 5, TASK-32), envoyé tel quel dans
     * `id_produit_odoo` : seul identifiant sûr, le code Odoo pouvant être porté par deux produits.
     * Null pour une ligne Nirgescom.
     */
    @ColumnInfo(name = "id_produit_odoo")
    val idProduitOdoo: Long? = null,

    /** Le lot compté, pour un article Odoo suivi par lot ; null sinon (version 5). */
    @ColumnInfo(name = "lot")
    val lot: String? = null
) {
    /**
     * Ce qui distingue une ligne d'une autre dans sa session : le code pour une ligne Nirgescom
     * (comme avant), l'id Odoo et le lot pour une ligne Odoo. Sert de clé d'affichage et de
     * regroupement ; deux articles Odoo de même code restent deux lignes.
     */
    val cle: String
        get() = if (idProduitOdoo != null) cleOdoo(idProduitOdoo, lot) else codeProduit

    companion object {
        fun cleOdoo(idProduitOdoo: Long, lot: String?): String =
            "odoo:$idProduitOdoo" + (lot?.let { "|$it" } ?: "")
    }
}
