package com.jdcosmetics.stockcollect.domain

import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity

/**
 * Un article tel que la saisie le manipule, quel que soit son catalogue (TASK-32) : Nirgescom
 * (`articles`, identifié par son code) ou Odoo (`articles_odoo`, identifié par son id — un même
 * code y est porté par plusieurs produits).
 *
 * [cle] est l'identité de l'article dans une session, la même que [LigneCollecteEntity.cle] :
 * le code pour Nirgescom, `odoo:<id>` pour Odoo (sans le lot, que la ligne ajoute).
 */
data class ArticleSaisie(
    val codeProduit: String,
    val nomProduit: String,
    val codeBarre: String? = null,
    val prix: Double? = null,
    val idProduitOdoo: Long? = null,
    /** Article Odoo suivi par lot : chaque ligne exige un lot. */
    val suiviLot: Boolean = false,
    /** Odoo : quantité en stock dans l'emplacement (TASK-33.4), `null` si inconnue. */
    val stock: Double? = null,
) {
    val cle: String
        get() = if (idProduitOdoo != null) LigneCollecteEntity.cleOdoo(idProduitOdoo, null) else codeProduit

    /**
     * Ce que le magasinier reconnaît : Odoo affiche le code entre crochets devant le nom, et c'est
     * ce code-là qu'il tape. Nirgescom : le nom seul, le code est montré à part.
     */
    val libelle: String
        get() = if (idProduitOdoo != null && codeProduit.isNotEmpty()) "[$codeProduit] $nomProduit" else nomProduit
}

fun ArticleEntity.versSaisie(): ArticleSaisie =
    ArticleSaisie(codeProduit = codeProduit, nomProduit = nomProduit, codeBarre = codeBarrePrincipal, prix = prix)

fun ArticleOdooEntity.versSaisie(): ArticleSaisie =
    ArticleSaisie(
        codeProduit = codeProduit,
        nomProduit = nomProduit,
        codeBarre = codeBarre,
        prix = prix,
        idProduitOdoo = idProduitOdoo,
        suiviLot = suiviLot,
        stock = stock,
    )
