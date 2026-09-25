package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import java.math.BigDecimal

/**
 * Total indicatif d'une pré-commande : somme de quantité × prix rayon figé, ligne par ligne.
 *
 * « Indicatif » au sens de la SPEC (§2, `prix_vente`) : Nirgescom reste maître du prix appliqué en
 * caisse. Calculé en décimal, par la représentation affichée des nombres, pour que 3 × 0.1 ne
 * donne pas 0.30000000000000004.
 *
 * `null` quand aucune ligne ne porte de prix — un inventaire, ou une pré-commande encore vide :
 * l'écran n'affiche alors pas de total plutôt qu'un « 0 FCFA » trompeur. Une ligne sans prix au
 * milieu d'une pré-commande (cas que `ValidationEnvoi` refuse à l'envoi) ne compte pas.
 */
fun totalIndicatif(lignes: List<LigneCollecteEntity>): Double? {
    val avecPrix = lignes.filter { it.prixVenteSnap != null }
    if (avecPrix.isEmpty()) return null
    return avecPrix.fold(BigDecimal.ZERO) { total, ligne ->
        total + BigDecimal(ligne.quantite.toString()) * BigDecimal(ligne.prixVenteSnap!!.toString())
    }.toDouble()
}
