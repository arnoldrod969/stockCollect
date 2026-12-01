package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.util.FormatUtils

/**
 * La liste complète d'un inventaire Odoo complet, comme Odoo la montre (TASK-34.8) : une ligne par
 * article, lot et emplacement — sous-emplacements compris — que le document porte, en stock ou
 * non, plus celles que la tablette a comptées et que le document n'a pas encore. Un filtre texte
 * et deux puces (« En stock seulement », par défaut, et « À compter ») retrouvent la façon
 * d'inventorier d'avant : les seuls articles en stock.
 *
 * Deux sources, comme [ResteACompter] : la copie du document (`lignes_odoo`), sinon le catalogue
 * téléchargé de l'emplacement (articles en stock, par produit). Rien n'est inventé : On Hand,
 * Compté et Écart viennent d'Odoo, sauf pour une ligne comptée ici, dont le total se recalcule en
 * direct ([LignesOdoo.enDirect]).
 *
 * Fonctions pures, testées en JVM (`ListeInventaireTest`).
 */
object ListeInventaire {

    enum class Source { DOCUMENT, CATALOGUE, AUCUNE }

    data class Element(
        /** La clé de ligne de la tablette ([LigneCollecteEntity.cle]) qu'aurait ce comptage. */
        val cle: String,
        val idProduitOdoo: Long,
        val codeProduit: String?,
        val nom: String,
        val lot: String?,
        /** Un sous-emplacement de la session ; null : l'emplacement de la session. */
        val emplacementId: Long?,
        /** Le nom de ce sous-emplacement. */
        val emplacement: String?,
        /** null : inconnu, jamais 0 par défaut. */
        val onHand: Double?,
        /** La ligne comptée sur cette tablette, s'il y en a une. */
        val ligne: LigneCollecteEntity?,
        /** La ligne du document, s'il y en a une. */
        val odoo: LigneOdooEntity?,
        /** Comptée par quelqu'un : cette tablette, une autre, ou Odoo web. */
        val comptee: Boolean,
        /** Du catalogue téléchargé : de quoi compter un article suivi par lot dont le lot manque. */
        val article: ArticleOdooEntity?,
        internal val texteRecherche: String,
    ) {
        val enConflit: Boolean get() = odoo?.enConflit == true

        /** Un article suivi par lot sans lot (catalogue) : le lot se choisit avant la quantité. */
        val lotAChoisir: Boolean get() = lot == null && article?.suiviLot == true
    }

    data class Liste(val elements: List<Element>, val source: Source)

    data class Filtre(
        val texte: String = "",
        val enStockSeulement: Boolean = true,
        val aCompterSeulement: Boolean = false,
    )

    data class Vue(
        val visibles: List<Element>,
        /** Lignes qui répondent au texte mais que les puces cachent. */
        val masquees: Int,
    )

    /**
     * @param catalogue les articles du catalogue téléchargé, par id, pour nommer et compter.
     * @param catalogueEnStock ceux à stock non nul, la liste de repli sans document.
     * @param catalogueDeLEmplacement le catalogue a été lu pour l'emplacement de la session.
     */
    fun construire(
        session: SessionEntity,
        lignes: List<LigneCollecteEntity>,
        lignesOdoo: List<LigneOdooEntity>,
        catalogue: Map<Long, ArticleOdooEntity>,
        catalogueEnStock: List<ArticleOdooEntity>,
        catalogueDeLEmplacement: Boolean,
    ): Liste {
        val locales = lignes.filter { it.idProduitOdoo != null }.associateBy { it.cle }
        val source = when {
            lignesOdoo.isNotEmpty() -> Source.DOCUMENT
            catalogueDeLEmplacement && catalogueEnStock.isNotEmpty() -> Source.CATALOGUE
            else -> Source.AUCUNE
        }
        val elements = mutableListOf<Element>()
        val vues = mutableSetOf<String>()
        when (source) {
            Source.DOCUMENT -> for (o in lignesOdoo) {
                val cle = LignesOdoo.cleDe(session, o)
                if (!vues.add(cle)) continue
                val locale = locales[cle]
                val article = catalogue[o.idProduitOdoo]
                val sous = LignesOdoo.sousEmplacement(session, o)
                elements += element(
                    cle = cle,
                    idProduitOdoo = o.idProduitOdoo,
                    codeProduit = article?.codeProduit?.ifBlank { null } ?: o.codeProduit?.ifBlank { null },
                    nom = article?.nomProduit ?: o.produit ?: "Produit Odoo ${o.idProduitOdoo}",
                    lot = o.lot.ifEmpty { null },
                    emplacementId = sous,
                    emplacement = sous?.let { LignesOdoo.nomEmplacement(o) },
                    onHand = o.theorique,
                    ligne = locale,
                    odoo = o,
                    comptee = locale != null || ResteACompter.estCompteeDansOdoo(o),
                    article = article,
                )
            }
            Source.CATALOGUE -> for (a in catalogueEnStock) {
                val cle = LigneCollecteEntity.cleOdoo(a.idProduitOdoo, null)
                if (!vues.add(cle)) continue
                // Le catalogue est par produit : un comptage de n'importe quel lot le couvre.
                val comptesDuProduit = lignes.filter { it.idProduitOdoo == a.idProduitOdoo }
                elements += element(
                    cle = cle,
                    idProduitOdoo = a.idProduitOdoo,
                    codeProduit = a.codeProduit.ifBlank { null },
                    nom = a.nomProduit,
                    lot = null,
                    emplacementId = null,
                    emplacement = null,
                    onHand = a.stock,
                    ligne = locales[cle],
                    odoo = null,
                    comptee = comptesDuProduit.isNotEmpty(),
                    article = a,
                )
                comptesDuProduit.forEach { vues += it.cle }
            }
            Source.AUCUNE -> Unit
        }
        // Les comptages de la tablette que la liste ne porte pas encore (pas encore envoyés, ou
        // un article arrivé dans l'emplacement depuis) : la liste reste complète.
        for (l in locales.values) {
            if (!vues.add(l.cle)) continue
            val article = l.idProduitOdoo?.let { catalogue[it] }
            elements += element(
                cle = l.cle,
                idProduitOdoo = l.idProduitOdoo!!,
                codeProduit = l.codeProduit.ifBlank { null },
                nom = l.nomProduitSnap,
                lot = l.lot,
                emplacementId = l.emplacementId,
                emplacement = l.emplacementId?.let { "emplacement $it" },
                onHand = when {
                    source == Source.DOCUMENT -> 0.0
                    l.lot == null && catalogueDeLEmplacement -> article?.stock
                    else -> null
                },
                ligne = l,
                odoo = null,
                comptee = true,
                article = article,
            )
        }
        return Liste(elements.sortedWith(ORDRE), source)
    }

    private fun element(
        cle: String,
        idProduitOdoo: Long,
        codeProduit: String?,
        nom: String,
        lot: String?,
        emplacementId: Long?,
        emplacement: String?,
        onHand: Double?,
        ligne: LigneCollecteEntity?,
        odoo: LigneOdooEntity?,
        comptee: Boolean,
        article: ArticleOdooEntity?,
    ) = Element(
        cle = cle,
        idProduitOdoo = idProduitOdoo,
        codeProduit = codeProduit,
        nom = nom,
        lot = lot,
        emplacementId = emplacementId,
        emplacement = emplacement,
        onHand = onHand,
        ligne = ligne,
        odoo = odoo,
        comptee = comptee,
        article = article,
        texteRecherche = ResteACompter.sansAccents(
            listOfNotNull(codeProduit, nom, lot, emplacement).joinToString(" ")
        ),
    )

    /**
     * Le texte cherche dans le code, le nom, le lot et l'emplacement, sans accents ni casse. « En
     * stock seulement » garde ce qui a du stock et tout ce que cette tablette a compté ; « À
     * compter » cache ce que quelqu'un a déjà compté.
     */
    fun filtrer(elements: List<Element>, filtre: Filtre): Vue {
        val texte = ResteACompter.sansAccents(filtre.texte)
        val correspondants = if (texte.isEmpty()) elements else elements.filter { it.texteRecherche.contains(texte) }
        val visibles = correspondants.filter { e ->
            (!filtre.enStockSeulement || (e.onHand ?: 0.0) > 0.0 || e.ligne != null) &&
                (!filtre.aCompterSeulement || !e.comptee)
        }
        return Vue(visibles, correspondants.size - visibles.size)
    }

    /** « 11716 · lot A1 · Retours Marché Central » */
    fun detail(e: Element): String = listOfNotNull(e.codeProduit, e.lot?.let { "lot $it" }, e.emplacement)
        .joinToString(" · ")

    /**
     * Les valeurs de la ligne, comme les colonnes d'Odoo :
     * - comptée ici : « En stock 45 · Total 42 : vous 40, autres tablettes 2 · Écart −3 » (en direct) ;
     * - comptée ailleurs : « En stock 45 · Compté 42 · Écart −3 », tel qu'Odoo le dit ;
     * - pas comptée : « En stock 45 · Pas encore compté » — elle garde son stock à la validation.
     */
    fun valeurs(e: Element, source: Source): String {
        if (e.ligne != null) {
            return LignesOdoo.texteEnDirect(
                LignesOdoo.enDirect(e.ligne, e.odoo, documentLu = source == Source.DOCUMENT, stockCatalogue = e.onHand),
                avecLot = e.lot != null,
            )
        }
        val stock = e.onHand?.let { "En stock ${q(it)}" } ?: "Stock inconnu"
        val compte = e.odoo?.compte
        return if (e.comptee && compte != null) {
            listOfNotNull(stock, "Compté ${q(compte)}", e.odoo?.ecart?.let { "Écart ${LignesOdoo.ecart(it)}" })
                .joinToString(" · ")
        } else if (e.comptee) {
            "$stock · Compté"
        } else {
            "$stock · Pas encore compté"
        }
    }

    /** « 3 lignes masquées par les filtres » ; null s'il n'y en a pas. */
    fun avisMasquees(vue: Vue): String? = when (vue.masquees) {
        0 -> null
        1 -> "1 ligne masquée par les filtres"
        else -> "${vue.masquees} lignes masquées par les filtres"
    }

    /** « Préparation de la liste dans Odoo : 2 400 / 6 378 lignes » ; null si finie ou inconnue. */
    fun avisPreparation(lignesPosees: Int, lignesAttendues: Int?): String? {
        val attendues = lignesAttendues ?: return "Préparation de la liste dans Odoo : $lignesPosees lignes posées"
        if (lignesPosees >= attendues) return null
        return "Préparation de la liste dans Odoo : $lignesPosees / $attendues lignes. " +
            "Rafraîchissez dans une minute pour voir la suite."
    }

    private fun q(valeur: Double): String = FormatUtils.formatQuantiteAffichage(valeur)

    /** Par code, puis nom, lot et emplacement (celui de la session d'abord) : l'ordre d'Odoo. */
    private val ORDRE = compareBy<Element>(
        { it.codeProduit == null }, { it.codeProduit }, { it.nom }, { it.lot }, { it.emplacement != null }, { it.emplacement },
    )
}
