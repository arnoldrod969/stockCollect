package com.jdcosmetics.stockcollect.ui.stock

import com.jdcosmetics.stockcollect.data.db.entity.MagasinEntity
import com.jdcosmetics.stockcollect.domain.service.LigneStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ModeStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom

/**
 * Règles d'affichage de l'écran Stock, pures et testées en JVM (`AffichageStockTest`). Les
 * décisions métier restent dans `StockNirgescom` / `StockEnLigne` ; ici, ce que l'écran en montre.
 */
object AffichageStock {

    /**
     * Quantité de la copie hors ligne : `null` = **inconnu**, jamais « 0 » (article absent de la
     * copie, ou copie d'un autre dépôt). Négative affichée telle quelle.
     */
    fun quantite(quantite: Double?): String =
        quantite?.let { StockNirgescom.formatQuantite(it) } ?: StockEnLigne.QUANTITE_INCONNUE

    /** Une quantité négative se voit (couleur d'erreur), sans être corrigée. */
    fun estNegative(quantite: Double?): Boolean = quantite != null && quantite < 0.0

    /**
     * Filtre local des résultats en ligne, insensible à la casse : sur le produit (nom, code) en
     * mode dépôt, sur le dépôt (nom, code) en mode article. Un filtre vide garde tout.
     */
    fun filtrer(lignes: List<LigneStockEnLigne>, mode: ModeStockEnLigne, filtre: String): List<LigneStockEnLigne> {
        val f = filtre.trim()
        if (f.isEmpty()) return lignes
        return lignes.filter { ligne ->
            when (mode) {
                ModeStockEnLigne.DEPOT ->
                    ligne.libelleProduit.contains(f, ignoreCase = true) ||
                        ligne.codeProduit.contains(f, ignoreCase = true)
                ModeStockEnLigne.ARTICLE ->
                    ligne.libelleDepot.contains(f, ignoreCase = true) ||
                        ligne.codeMagasin.contains(f, ignoreCase = true)
            }
        }
    }

    /** « 1 article à zéro masqué », « 7 dépôts à zéro masqués ». */
    fun zerosMasques(nb: Int, mode: ModeStockEnLigne): String {
        val nom = if (mode == ModeStockEnLigne.DEPOT) "article" else "dépôt"
        return if (nb == 1) "1 $nom à zéro masqué" else "$nb ${nom}s à zéro masqués"
    }

    /** « 2 lignes incomplètes ignorées » (sans code produit ou sans code dépôt). */
    fun lignesIgnorees(nb: Int): String =
        if (nb == 1) "1 ligne incomplète ignorée" else "$nb lignes incomplètes ignorées"

    /**
     * Libellé d'un dépôt dans le choix du stock en ligne. Contrairement aux Paramètres, un dépôt
     * sans nom **se consulte** (seul `POST /documents` a besoin du nom) : il s'affiche par son code.
     */
    fun libelleDepot(magasin: MagasinEntity): String =
        magasin.nomMagasin?.takeIf { it.isNotBlank() } ?: magasin.codeMagasin

    /** Ligne secondaire d'un dépôt dans un choix : son code, et « Mon dépôt » s'il est réglé. */
    fun detailDepot(magasin: MagasinEntity, magasinRegle: String): String = buildString {
        append(magasin.codeMagasin)
        if (magasin.nomMagasin.isNullOrBlank()) append(" · sans nom dans Nirgescom")
        if (StockEnLigne.estDepotRegle(magasin.codeMagasin, magasinRegle)) append(" · Mon dépôt")
    }
}
