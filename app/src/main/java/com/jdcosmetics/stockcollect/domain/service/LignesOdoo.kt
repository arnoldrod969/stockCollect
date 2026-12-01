package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.remote.LigneDocument
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.util.FormatUtils

/**
 * Ce que la tablette montre des lignes du document Odoo d'un inventaire partagé (TASK-34.4) : On
 * Hand, compté, écart et part de la tablette, tels qu'odoo-api les a lus — jamais un chiffre
 * calculé ou deviné ici — et les conflits avec une saisie faite dans Odoo web.
 *
 * Fonctions pures, testées en JVM (`LignesOdooTest`).
 */
object LignesOdoo {

    const val NATURE_AJOUTEE = "ajoutee_dans_odoo"
    const val NATURE_MODIFIEE = "modifiee_dans_odoo"
    const val NATURE_SUPPRIMEE = "supprimee_dans_odoo"
    const val NATURE_CHANGE_APRES_CHOIX = "comptage_change_apres_choix"

    /** La copie locale d'une ligne du document ; l'emplacement manquant est celui de la session. */
    fun versEntite(idSession: Long, ligne: LigneDocument, emplacementSession: Long): LigneOdooEntity =
        LigneOdooEntity(
            idSession = idSession,
            idProduitOdoo = ligne.idProduitOdoo,
            lot = ligne.lot.orEmpty(),
            emplacementId = ligne.emplacementId ?: emplacementSession,
            produit = ligne.produit,
            codeProduit = ligne.codeProduit,
            theorique = ligne.theorique,
            compte = ligne.compte,
            ecart = ligne.ecart,
            compteTablettes = ligne.compteTablettes,
            part = ligne.part,
            prefill = ligne.prefill,
            conflitNature = ligne.conflit?.nature,
            conflitValeurOdoo = ligne.conflit?.valeurOdoo,
            conflitValeurTablettes = ligne.conflit?.valeurTablettes,
            conflitModifiePar = ligne.conflit?.modifiePar,
            conflitModifieLe = ligne.conflit?.modifieLe,
            emplacement = ligne.emplacement,
            baseOdoo = ligne.baseOdoo,
        )

    /**
     * Les lignes du document, rangées par la clé de ligne de la tablette
     * (`LigneCollecteEntity.cle`) : `odoo:<id>|<lot>` dans l'emplacement de la session,
     * `…@<emplacement>` dans un sous-emplacement (TASK-34.8), qu'une ligne comptée depuis la liste
     * de l'inventaire porte aussi.
     */
    fun parCle(session: SessionEntity, lignes: List<LigneOdooEntity>): Map<String, LigneOdooEntity> =
        lignes.associateBy { cleDe(session, it) }

    /** La clé de ligne de la tablette qui correspond à cette ligne du document. */
    fun cleDe(session: SessionEntity, ligne: LigneOdooEntity): String =
        LigneCollecteEntity.cleOdoo(ligne.idProduitOdoo, ligne.lot.ifEmpty { null }, sousEmplacement(session, ligne))

    /**
     * Le nom court d'un emplacement, sa dernière partie (« Retours Marché Central » pour
     * « WH/MAGASIN CENTRAL PF/Retours Marché Central ») : la ligne n'a pas la place du chemin, et
     * la session dit déjà où on compte.
     */
    fun nomEmplacement(ligne: LigneOdooEntity): String =
        ligne.emplacement?.substringAfterLast('/')?.trim()?.ifEmpty { null } ?: "emplacement ${ligne.emplacementId}"

    /** L'emplacement de la ligne s'il n'est pas celui de la session ; null sinon. */
    fun sousEmplacement(session: SessionEntity, ligne: LigneOdooEntity): Long? =
        ligne.emplacementId.takeIf { session.emplacementId != null && it != session.emplacementId }

    /**
     * La ligne de valeurs Odoo sous un article compté :
     * « En stock 12 · Compté 14 · Écart +2 · Vous 3 ». Rien n'est inventé : avant tout envoi
     * (ou avant la première lecture), la ligne le dit.
     */
    fun valeurs(ligne: LigneCollecteEntity, odoo: LigneOdooEntity?): String = when {
        odoo == null && ligne.quantiteEnvoyee == null -> "Valeurs Odoo connues après l'envoi"
        odoo == null -> "Pas encore lu dans le document Odoo"
        odoo.compte == null -> listOfNotNull(
            "Pas de ligne dans Odoo",
            odoo.compteTablettes?.let { "Tablettes ${q(it)}" },
            odoo.part?.let { "Vous ${q(it)}" },
        ).joinToString(" · ")
        else -> listOfNotNull(
            odoo.theorique?.let { "En stock ${q(it)}" },
            "Compté ${q(odoo.compte)}",
            odoo.ecart?.let { "Écart ${ecart(it)}" },
            odoo.part?.let { "Vous ${q(it)}" },
        ).joinToString(" · ")
    }

    /**
     * Pourquoi la ligne est en conflit, qui y a touché dans Odoo et quand, et ce que chacun dit.
     * L'utilisateur s'entend avec cette personne avant de choisir.
     */
    fun messageConflit(odoo: LigneOdooEntity): String {
        val qui = odoo.conflitModifiePar?.takeIf { it.isNotBlank() }?.let { " par $it" }.orEmpty()
        val quand = odoo.conflitModifieLe?.takeIf { it.isNotBlank() }?.let { " le ${DateUtils.toDisplay(it)}" }.orEmpty()
        val valeurOdoo = odoo.conflitValeurOdoo?.let { q(it) } ?: "—"
        val tablettes = odoo.conflitValeurTablettes?.let { q(it) } ?: "—"
        return when (odoo.conflitNature) {
            NATURE_AJOUTEE -> "Ligne saisie dans Odoo$qui$quand : $valeurOdoo. Les tablettes ont compté $tablettes."
            NATURE_SUPPRIMEE -> "Ligne supprimée dans Odoo$qui$quand. Les tablettes ont compté $tablettes."
            NATURE_CHANGE_APRES_CHOIX ->
                "La valeur d'Odoo ($valeurOdoo) avait été gardée ; le comptage des tablettes a changé depuis : $tablettes."
            else -> "Modifiée dans Odoo$qui$quand : $valeurOdoo. Les tablettes ont compté $tablettes."
        }
    }

    /** Le libellé du choix « garder Odoo », avec ce qu'il laisse dans le document. */
    fun libelleGarder(odoo: LigneOdooEntity): String =
        if (odoo.conflitNature == NATURE_SUPPRIMEE || odoo.conflitValeurOdoo == null) {
            "Garder Odoo : pas de ligne pour cet article"
        } else {
            "Garder la valeur d'Odoo : ${q(odoo.conflitValeurOdoo)}"
        }

    /** Le libellé du choix « écrire le comptage », avec ce qu'il écrit dans le document. */
    fun libelleEcrire(odoo: LigneOdooEntity): String =
        "Écrire le comptage des tablettes : ${odoo.conflitValeurTablettes?.let { q(it) } ?: "—"}"

    /**
     * Additionner (TASK-35) : Odoo et les tablettes ont compté deux endroits différents. Possible
     * seulement si Odoo porte une valeur (pas sur une ligne supprimée).
     */
    fun peutAdditionner(odoo: LigneOdooEntity): Boolean =
        odoo.conflitNature != NATURE_SUPPRIMEE && odoo.conflitValeurOdoo != null && odoo.conflitValeurTablettes != null

    /** « Additionner : Odoo 5 + tablettes 2 = 7 (deux endroits différents) ». */
    fun libelleAdditionner(odoo: LigneOdooEntity): String {
        val o = odoo.conflitValeurOdoo ?: 0.0
        val t = odoo.conflitValeurTablettes ?: 0.0
        return "Additionner : Odoo ${q(o)} + tablettes ${q(t)} = ${q(FormatUtils.normaliserQuantite(o + t))} " +
            "(comptés à deux endroits différents)"
    }

    /**
     * Ce qu'une ligne d'inventaire complet montre pendant la saisie (TASK-34.6), recalculé à chaque
     * quantité : On Hand, total compté (autres tablettes déjà lues + quantité saisie ici) et écart.
     */
    data class ValeursEnDirect(
        /** null : stock inconnu, jamais inventé. */
        val onHand: Double?,
        val total: Double,
        val vous: Double,
        /** Les parts des autres tablettes, telles que lues la dernière fois. */
        val autres: Double,
        /** La valeur d'Odoo web gardée par « additionner » (TASK-35), comptée dans [total]. */
        val odooWeb: Double = 0.0,
    ) {
        val ecart: Double? get() = onHand?.let { FormatUtils.normaliserQuantite(total - it) }
    }

    /**
     * @param documentLu le document de l'inventaire complet a été lu : il porte une ligne pré-remplie
     *   pour tout article (et lot) en stock dans l'emplacement, donc une ligne absente vaut 0.
     * @param stockCatalogue le stock du catalogue téléchargé pour cet emplacement ; il est par
     *   produit, donc ignoré pour une ligne avec lot.
     */
    fun enDirect(
        ligne: LigneCollecteEntity,
        odoo: LigneOdooEntity?,
        documentLu: Boolean,
        stockCatalogue: Double?,
    ): ValeursEnDirect {
        val onHand = when {
            odoo?.theorique != null -> odoo.theorique
            documentLu -> 0.0
            ligne.lot == null -> stockCatalogue
            else -> null
        }
        val autres = FormatUtils.normaliserQuantite(((odoo?.compteTablettes ?: 0.0) - (odoo?.part ?: 0.0)).coerceAtLeast(0.0))
        val odooWeb = if (odoo?.enConflit == true) 0.0 else odoo?.baseOdoo ?: 0.0
        return ValeursEnDirect(
            onHand, FormatUtils.normaliserQuantite(autres + odooWeb + ligne.quantite), ligne.quantite, autres, odooWeb,
        )
    }

    /**
     * « En stock 45 · Écart −5 », ou, quand d'autres tablettes ont compté le même article (et lot,
     * et emplacement) : « En stock 45 · Total 42 : vous 40, autres tablettes 2 · Écart −3 ». Le
     * total est ce qu'Odoo recevra ; l'écart se lit contre lui.
     */
    fun texteEnDirect(v: ValeursEnDirect, avecLot: Boolean = false): String = listOfNotNull(
        v.onHand?.let { "En stock ${q(it)}" } ?: if (avecLot) "Stock du lot inconnu" else "Stock inconnu",
        if (v.autres > 0.0 || v.odooWeb > 0.0) {
            "Total ${q(v.total)} : " + listOfNotNull(
                "vous ${q(v.vous)}",
                if (v.autres > 0.0) "autres tablettes ${q(v.autres)}" else null,
                if (v.odooWeb > 0.0) "Odoo web ${q(v.odooWeb)}" else null,
            ).joinToString(", ")
        } else {
            null
        },
        v.ecart?.let { "Écart ${ecart(it)}" },
    ).joinToString(" · ")

    /** Au-dessus des lignes d'un inventaire complet : d'où vient le stock affiché, et de quand. */
    fun provenanceStock(
        documentLu: Boolean,
        documentLuLe: String?,
        catalogueDeLEmplacement: Boolean,
        catalogueLuLe: String?,
    ): String = when {
        documentLu -> documentLuLe?.let { "Stock Odoo lu le ${DateUtils.toDisplay(it)}" } ?: "Stock Odoo du document"
        catalogueDeLEmplacement -> catalogueLuLe?.let { "Stock du catalogue Odoo lu le ${DateUtils.toDisplay(it)}" }
            ?: "Stock du catalogue Odoo"
        else -> "Stock Odoo inconnu : rafraîchissez l'état Odoo avec le réseau."
    }

    /** Les lignes en conflit parmi celles que la tablette a comptées. */
    fun nombreConflits(lignes: List<LigneCollecteEntity>, parCle: Map<String, LigneOdooEntity>): Int =
        lignes.count { parCle[it.cle]?.enConflit == true }

    /** « 1 ligne en conflit avec Odoo » ; null sans conflit. */
    fun avisConflits(nombre: Int): String? = when (nombre) {
        0 -> null
        1 -> "1 ligne en conflit avec une saisie dans Odoo : touchez « Choisir » sur la ligne."
        else -> "$nombre lignes en conflit avec des saisies dans Odoo : touchez « Choisir » sur chacune."
    }

    /** La date des valeurs Odoo montrées, lues au dernier envoi ou « Rafraîchir ». */
    fun provenance(session: SessionEntity): String? =
        session.etatOdooLuLe?.let { "Valeurs Odoo lues le ${DateUtils.toDisplay(it)}" }

    private fun q(valeur: Double): String = FormatUtils.formatQuantiteAffichage(valeur)

    /** Un écart signé, « +2 », « −3 » ou « 0 ». */
    fun ecart(valeur: Double): String = when {
        valeur > 0 -> "+${q(valeur)}"
        valeur < 0 -> "−${q(-valeur)}"
        else -> "0"
    }
}
