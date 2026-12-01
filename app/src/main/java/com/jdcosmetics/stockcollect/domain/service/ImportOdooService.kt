package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.dao.ArticleOdooDao
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.LotOdooEntity
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.remote.ArticleOdooDistant
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.util.DateUtils
import javax.inject.Inject
import javax.inject.Singleton

/** Ce qu'a donné une mise à jour du catalogue Odoo, du point de vue de l'écran d'import. */
sealed class ImportCatalogueOdoo {
    /** [ecartes] : articles reçus sans id ni nom, non écrits (ils ne pourraient pas être envoyés). */
    data class Importe(val articles: Int, val lots: Int, val ecartes: Int) : ImportCatalogueOdoo()

    /** `304` : la tablette a déjà cette version. Un succès. */
    object DejaAJour : ImportCatalogueOdoo()

    data class Echec(val message: String) : ImportCatalogueOdoo()
}

/** Le contenu à écrire, décidé sans base ni réseau ([ImportOdoo.preparer]). */
data class CatalogueOdooPrepare(
    val articles: List<ArticleOdooEntity>,
    val lots: List<LotOdooEntity>,
    val ecartes: Int
)

/**
 * Décisions pures de l'import Odoo (TASK-32), testées en JVM.
 *
 * Contrairement au catalogue Nirgescom, il n'y a rien à arbitrer : l'article est identifié par son
 * id Odoo, unique par construction ; deux articles de même code ou de même nom coexistent
 * légitimement. Un article sans id ou sans nom est écarté et compté : il ne pourrait être ni
 * reconnu ni envoyé.
 */
object ImportOdoo {

    const val MESSAGE_CATALOGUE_VIDE =
        "Le serveur Odoo n'a renvoyé aucun article. Le catalogue de la tablette est conservé tel " +
            "quel. Prévenez le service informatique."

    fun preparer(distants: List<ArticleOdooDistant>, dateImport: String): CatalogueOdooPrepare {
        val articles = LinkedHashMap<Long, ArticleOdooEntity>()
        val lots = LinkedHashSet<LotOdooEntity>()
        var ecartes = 0
        for (distant in distants) {
            val id = distant.idProduitOdoo
            val nom = distant.nomProduit?.trim().orEmpty()
            if (id == null || nom.isEmpty() || articles.containsKey(id)) {
                ecartes++
                continue
            }
            articles[id] = ArticleOdooEntity(
                idProduitOdoo = id,
                codeProduit = distant.codeProduit?.trim().orEmpty(),
                codeBarre = distant.codeBarre?.trim()?.takeIf { it.isNotEmpty() },
                nomProduit = nom,
                unite = distant.unite,
                suiviLot = distant.suiviLot,
                prix = distant.prixDetail ?: 0.0,
                stock = distant.stock,
                dateImport = dateImport
            )
            distant.lots.map { it.trim() }.filter { it.isNotEmpty() }.forEach {
                lots.add(LotOdooEntity(id, it))
            }
        }
        return CatalogueOdooPrepare(articles.values.toList(), lots.toList(), ecartes)
    }
}

/**
 * Mise à jour du catalogue Odoo depuis odoo-api (`GET /catalog`, TASK-32). Écrit uniquement dans
 * `articles_odoo` et `lots_odoo`, remplacés en bloc : le catalogue Nirgescom (`articles`,
 * `art_codebarre`, `stock`) n'est jamais touché.
 *
 * `ETag` propre au catalogue Odoo, avec la règle de [ImportNirgescomService] : enregistré après
 * écriture seulement, rejoué seulement si la table locale n'est pas vide.
 */
@Singleton
class ImportOdooService @Inject constructor(
    private val client: NirgescomClient,
    private val parametres: ParametresSync,
    private val articleOdooDao: ArticleOdooDao
) {

    /**
     * [emplacementId] : l'emplacement dont viennent les lots, par défaut celui choisi. Le choix
     * d'un emplacement passe le nouveau avant de l'enregistrer (TASK-33.2) : l'ETag du serveur
     * dépend de l'emplacement, un autre emplacement redonne donc le catalogue complet.
     */
    suspend fun importerCatalogue(
        emplacementId: Long? = parametres.emplacementOdooId,
    ): ImportCatalogueOdoo {
        val etag = if (articleOdooDao.count() > 0) parametres.etagCatalogueOdoo.orEmpty() else ""
        return when (val resultat = client.recupererCatalogueOdoo(etag, emplacementId)) {
            is ResultatReferentiel.Ok -> {
                val catalogue = resultat.donnees
                val prepare = ImportOdoo.preparer(catalogue.articles, DateUtils.nowIso())
                if (prepare.articles.isEmpty()) {
                    return ImportCatalogueOdoo.Echec(ImportOdoo.MESSAGE_CATALOGUE_VIDE)
                }
                parametres.etagCatalogueOdoo = null
                articleOdooDao.remplacerTout(prepare.articles, prepare.lots)
                // D'où viennent lots et stock, pour le dire au magasinier (TASK-33.4).
                parametres.catalogueOdooLuLe = catalogue.luLe
                parametres.catalogueOdooEmplacement = catalogue.emplacementNom
                parametres.etagCatalogueOdoo = resultat.etag
                ImportCatalogueOdoo.Importe(prepare.articles.size, prepare.lots.size, prepare.ecartes)
            }
            ResultatReferentiel.Inchange -> ImportCatalogueOdoo.DejaAJour
            else -> ImportCatalogueOdoo.Echec(ImportNirgescom.messageEchec(resultat, odoo = true))
        }
    }

    suspend fun nombreArticles(): Int = articleOdooDao.count()
}
