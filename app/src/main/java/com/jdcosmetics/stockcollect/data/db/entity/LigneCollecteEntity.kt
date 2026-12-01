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
    val lot: String? = null,

    /**
     * La quantité qu'odoo-api a reçue pour cette ligne au dernier envoi réussi d'un inventaire
     * partagé (version 8, TASK-34.2) ; null si elle n'a jamais été envoyée. Une ligne envoyée ne
     * se retire plus (décision utilisateur : on perdrait la trace de ce qui a été compté), sa
     * quantité reste corrigeable jusqu'à 0. Différente de [quantite] : comptage pas encore transmis.
     * Toujours null hors inventaire partagé.
     */
    @ColumnInfo(name = "quantite_envoyee")
    val quantiteEnvoyee: Double? = null,

    /**
     * Le sous-emplacement compté, pour une ligne d'inventaire Odoo complet comptée dans un
     * sous-emplacement de la session depuis la liste de l'inventaire (version 10, TASK-34.8) ;
     * null : l'emplacement de la session, comme toute ligne avant cette version.
     */
    @ColumnInfo(name = "emplacement_id")
    val emplacementId: Long? = null
) {
    /**
     * Ce qui distingue une ligne d'une autre dans sa session : le code pour une ligne Nirgescom
     * (comme avant), l'id Odoo et le lot pour une ligne Odoo. Sert de clé d'affichage et de
     * regroupement ; deux articles Odoo de même code restent deux lignes.
     */
    val cle: String
        get() = if (idProduitOdoo != null) cleOdoo(idProduitOdoo, lot, emplacementId) else codeProduit

    companion object {
        /**
         * `odoo:<id>`, `|<lot>` pour un lot, `@<emplacement>` pour un sous-emplacement : la clé
         * d'une ligne de l'emplacement de la session n'a pas changé avec la version 10.
         */
        fun cleOdoo(idProduitOdoo: Long, lot: String?, emplacementId: Long? = null): String =
            "odoo:$idProduitOdoo" + (lot?.let { "|$it" } ?: "") + (emplacementId?.let { "@$it" } ?: "")
    }
}
