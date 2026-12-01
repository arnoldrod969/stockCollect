package com.jdcosmetics.stockcollect.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * Table : lignes_odoo (ajoutée en version 9, TASK-34.4)
 *
 * Les lignes du document d'inventaire Odoo d'une session partagée, telles qu'odoo-api les a
 * rendues à la dernière lecture (envoi, « Rafraîchir l'état Odoo », choix sur un conflit) : stock
 * théorique (On Hand), compté dans Odoo, écart, total des tablettes, part de cette session et
 * conflit éventuel avec une saisie faite dans Odoo web.
 *
 * **Une copie, jamais une source** : remplacée en bloc pour la session à chaque lecture
 * (`LigneOdooDao.remplacer`), elle reste lisible sans réseau, datée par `sessions.etat_odoo_lu_le`.
 * Séparée de `lignes_collecte` pour que rien de ce qu'Odoo dit ne touche un comptage. Elle porte
 * aussi les lignes que cette tablette n'a pas comptées (autres tablettes, pré-remplissage à 0 d'un
 * inventaire complet).
 *
 * Clé : session, produit Odoo, lot (`''` sans lot : une clé primaire ne peut pas être nulle) et
 * emplacement (un document Odoo peut porter des lignes de sous-emplacements).
 */
@Entity(
    tableName = "lignes_odoo",
    primaryKeys = ["id_session", "id_produit_odoo", "lot", "emplacement_id"]
)
data class LigneOdooEntity(
    @ColumnInfo(name = "id_session")
    val idSession: Long,

    @ColumnInfo(name = "id_produit_odoo")
    val idProduitOdoo: Long,

    /** Le nom du lot, `''` sans lot. */
    @ColumnInfo(name = "lot")
    val lot: String,

    @ColumnInfo(name = "emplacement_id")
    val emplacementId: Long,

    @ColumnInfo(name = "produit")
    val produit: String? = null,

    @ColumnInfo(name = "code_produit")
    val codeProduit: String? = null,

    /** On Hand : le stock théorique de la ligne dans Odoo ; null sans ligne Odoo. */
    @ColumnInfo(name = "theorique")
    val theorique: Double? = null,

    /** La quantité comptée dans Odoo (`product_qty`) ; null sans ligne Odoo. */
    @ColumnInfo(name = "compte")
    val compte: Double? = null,

    @ColumnInfo(name = "ecart")
    val ecart: Double? = null,

    /** Somme des parts de toutes les tablettes ; null si aucune n'a compté l'article. */
    @ColumnInfo(name = "compte_tablettes")
    val compteTablettes: Double? = null,

    /** La part de cette session, telle qu'odoo-api l'a reçue. */
    @ColumnInfo(name = "part")
    val part: Double? = null,

    /** Ligne pré-remplie à 0 par odoo-api (inventaire complet). */
    @ColumnInfo(name = "prefill")
    val prefill: Boolean = false,

    /** `ajoutee_dans_odoo`, `modifiee_dans_odoo`, `supprimee_dans_odoo`, `comptage_change_apres_choix` ; null sans conflit. */
    @ColumnInfo(name = "conflit_nature")
    val conflitNature: String? = null,

    @ColumnInfo(name = "conflit_valeur_odoo")
    val conflitValeurOdoo: Double? = null,

    @ColumnInfo(name = "conflit_valeur_tablettes")
    val conflitValeurTablettes: Double? = null,

    @ColumnInfo(name = "conflit_modifie_par")
    val conflitModifiePar: String? = null,

    @ColumnInfo(name = "conflit_modifie_le")
    val conflitModifieLe: String? = null,

    /** Le nom de l'emplacement de la ligne (version 10, TASK-34.8) ; null s'il n'a pas été lu. */
    @ColumnInfo(name = "emplacement")
    val emplacement: String? = null,

    /**
     * Choix « additionner » (version 11, TASK-35) : la valeur qu'Odoo web portait, gardée par
     * odoo-api ; la ligne vaut cette base + le total des tablettes. Null sans ce choix.
     */
    @ColumnInfo(name = "base_odoo")
    val baseOdoo: Double? = null,
) {
    val enConflit: Boolean get() = conflitNature != null
}
