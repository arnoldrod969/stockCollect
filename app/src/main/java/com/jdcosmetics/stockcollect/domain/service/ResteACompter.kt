package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.util.FormatUtils
import java.text.Normalizer
import java.util.Locale

/**
 * Le reste à compter d'un inventaire Odoo **complet** (TASK-34.5) : les articles en stock dans
 * l'emplacement (et ses sous-emplacements) que personne n'a encore comptés. Depuis TASK-34.7, un
 * article non compté **garde son stock** (Compté est pré-rempli avec l'On Hand) ; la liste dit
 * ce qui n'a pas encore été vérifié.
 *
 * Deux sources, la plus précise d'abord :
 * - **le document Odoo** (copie `lignes_odoo` de la session, lue au dernier envoi ou
 *   « Rafraîchir ») : il porte les lignes pré-remplies par odoo-api et ce que les autres
 *   tablettes et Odoo web ont déjà compté ;
 * - **le catalogue téléchargé** de l'emplacement (`articles_odoo.stock`), quand le document n'a pas
 *   encore été lu : sans réseau, ou juste après la création. Il ne connaît que les comptages de
 *   cette tablette.
 *
 * Fonctions pures, testées en JVM (`ResteACompterTest`).
 */
object ResteACompter {

    enum class Source { DOCUMENT, CATALOGUE }

    /** Un article (ou un lot) attendu dans l'emplacement et que personne n'a encore compté. */
    data class ArticleAttendu(
        val cle: String,
        val idProduitOdoo: Long,
        val codeProduit: String?,
        val nom: String,
        val lot: String?,
        /** Le stock théorique (document) ou du catalogue ; null inconnu. */
        val stock: Double?,
        /** De quoi le compter d'un appui ; null si le produit manque au catalogue téléchargé. */
        val article: ArticleOdooEntity?,
        /** Un sous-emplacement de la session (TASK-34.8) ; null : l'emplacement de la session. */
        val emplacementId: Long? = null,
        /** Le nom de ce sous-emplacement, pour le montrer. */
        val emplacement: String? = null,
    )

    sealed class Etat {
        data class Connu(
            val attendus: Int,
            val comptes: Int,
            val restants: List<ArticleAttendu>,
            val source: Source,
        ) : Etat()

        /** Ni document lu, ni catalogue de cet emplacement : la tablette ne sait pas quoi attendre. */
        object Inconnu : Etat()
    }

    /** Le reste à compter s'affiche pour un inventaire partagé complet seulement. */
    fun concerne(session: SessionEntity): Boolean =
        InventairePartage.concerne(session) && session.modeInventaire == ModeInventaire.COMPLET

    /**
     * @param catalogueEnStock les articles du catalogue téléchargé à stock non nul.
     * @param catalogueDeLEmplacement le catalogue a été lu pour l'emplacement de la session (son
     *   stock n'a de sens que là).
     */
    fun calculer(
        session: SessionEntity,
        lignes: List<LigneCollecteEntity>,
        lignesOdoo: List<LigneOdooEntity>,
        catalogueEnStock: List<ArticleOdooEntity>,
        catalogueDeLEmplacement: Boolean,
        catalogue: Map<Long, ArticleOdooEntity> = catalogueEnStock.associateBy { it.idProduitOdoo },
    ): Etat {
        return when {
            lignesOdoo.isNotEmpty() -> depuisDocument(session, lignes, lignesOdoo, catalogue)
            catalogueDeLEmplacement && catalogueEnStock.isNotEmpty() -> depuisCatalogue(lignes, catalogueEnStock)
            else -> Etat.Inconnu
        }
    }

    private fun depuisDocument(
        session: SessionEntity,
        lignes: List<LigneCollecteEntity>,
        document: List<LigneOdooEntity>,
        catalogue: Map<Long, ArticleOdooEntity>,
    ): Etat.Connu {
        val comptesIci = lignes.map { it.cle }.toSet()
        val attendues = document.filter { estAttendue(it) }
        val restantes = attendues.filterNot {
            estCompteeDansOdoo(it) || LignesOdoo.cleDe(session, it) in comptesIci
        }
        return Etat.Connu(
            attendus = attendues.size,
            comptes = attendues.size - restantes.size,
            restants = restantes.map { l ->
                val article = catalogue[l.idProduitOdoo]
                val sous = LignesOdoo.sousEmplacement(session, l)
                ArticleAttendu(
                    cle = LignesOdoo.cleDe(session, l),
                    idProduitOdoo = l.idProduitOdoo,
                    codeProduit = article?.codeProduit?.ifBlank { null } ?: l.codeProduit?.ifBlank { null },
                    nom = article?.nomProduit ?: l.produit ?: "Produit Odoo ${l.idProduitOdoo}",
                    lot = l.lot.ifEmpty { null },
                    emplacementId = sous,
                    emplacement = sous?.let { LignesOdoo.nomEmplacement(l) },
                    stock = l.theorique,
                    article = article,
                )
            }.sortedWith(ORDRE),
            source = Source.DOCUMENT,
        )
    }

    private fun depuisCatalogue(lignes: List<LigneCollecteEntity>, enStock: List<ArticleOdooEntity>): Etat.Connu {
        val produitsComptes = lignes.mapNotNull { it.idProduitOdoo }.toSet()
        val restants = enStock.filterNot { it.idProduitOdoo in produitsComptes }
        return Etat.Connu(
            attendus = enStock.size,
            comptes = enStock.size - restants.size,
            restants = restants.map { a ->
                ArticleAttendu(
                    cle = LigneCollecteEntity.cleOdoo(a.idProduitOdoo, null),
                    idProduitOdoo = a.idProduitOdoo,
                    codeProduit = a.codeProduit.ifBlank { null },
                    nom = a.nomProduit,
                    lot = null,
                    stock = a.stock,
                    article = a,
                )
            }.sortedWith(ORDRE),
            source = Source.CATALOGUE,
        )
    }

    /**
     * En stock dans Odoo : c'est ce qu'il faut vérifier. Depuis TASK-34.7 le document porte aussi
     * une ligne pour tout article déjà passé par l'emplacement, à 0 aujourd'hui : la liste complète
     * les montre, le reste à compter non.
     */
    fun estAttendue(ligne: LigneOdooEntity): Boolean = (ligne.theorique ?: 0.0) > 0.0

    /**
     * Déjà comptée par quelqu'un : une tablette (total des tablettes connu), ou Odoo web (ligne
     * ajoutée à la main, ou ligne pré-remplie dont la valeur a été changée). Une ligne
     * pré-remplie vaut 0 (odoo-api avant TASK-34.7) ou l'On Hand (depuis) : changée, elle ne vaut
     * plus ni l'un ni l'autre. Odoo web qui y retape exactement l'On Hand ne se distingue pas — le
     * résultat à la validation est le même.
     */
    fun estCompteeDansOdoo(ligne: LigneOdooEntity): Boolean {
        if (ligne.compteTablettes != null || !ligne.prefill) return true
        val compte = ligne.compte ?: return false
        return compte != 0.0 && compte != ligne.theorique
    }

    /** « 12 sur 230 comptés » */
    fun progression(etat: Etat.Connu): String = "${etat.comptes} sur ${etat.attendus} comptés"

    /** Le titre du bandeau : ce qu'il reste, ou que tout est compté. */
    fun titre(etat: Etat.Connu): String = when (val n = etat.restants.size) {
        0 -> "Tout l'emplacement est compté"
        1 -> "Reste 1 article à compter"
        else -> "Reste $n articles à compter"
    }

    /** D'où vient la liste, et ce qu'elle ignore. */
    fun provenance(etat: Etat.Connu, session: SessionEntity): String = when (etat.source) {
        Source.DOCUMENT -> session.etatOdooLuLe?.let {
            "D'après le document Odoo lu le ${DateUtils.toDisplay(it)}, tablettes et Odoo web compris."
        } ?: "D'après le document Odoo, tablettes et Odoo web compris."
        Source.CATALOGUE ->
            "D'après le catalogue téléchargé : les comptages des autres tablettes n'y sont pas. " +
                "Envoyez ou rafraîchissez pour les voir."
    }

    const val MESSAGE_INCONNU =
        "Reste à compter inconnu : rafraîchissez l'état Odoo, ou téléchargez le catalogue de cet " +
            "emplacement dans Réglages › Import."

    /** La ligne secondaire d'un article restant : « 11716 · lot A1 · Retours · stock 45 ». */
    fun detail(article: ArticleAttendu): String = listOfNotNull(
        article.codeProduit,
        article.lot?.let { "lot $it" },
        article.emplacement,
        article.stock?.let { "stock ${FormatUtils.formatQuantiteAffichage(it)}" },
        if (article.article == null) "absent du catalogue téléchargé" else null,
    ).joinToString(" · ")

    /** Le filtre de la feuille : code, nom ou lot, sans accents ni casse. */
    fun filtrer(restants: List<ArticleAttendu>, saisie: String): List<ArticleAttendu> {
        val f = sansAccents(saisie)
        if (f.isEmpty()) return restants
        return restants.filter {
            sansAccents("${it.codeProduit.orEmpty()} ${it.nom} ${it.lot.orEmpty()} ${it.emplacement.orEmpty()}").contains(f)
        }
    }

    private val MARQUES = Regex("\\p{Mn}+")

    internal fun sansAccents(texte: String): String =
        Normalizer.normalize(texte, Normalizer.Form.NFD).replace(MARQUES, "").lowercase(Locale.ROOT).trim()

    /** Par code, puis par nom et lot : l'ordre où on les cherche en rayon avec la liste Odoo. */
    private val ORDRE =
        compareBy<ArticleAttendu>({ it.codeProduit == null }, { it.codeProduit }, { it.nom }, { it.lot }, { it.emplacement })
}
