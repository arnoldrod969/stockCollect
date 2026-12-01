package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.db.dao.MagasinDao
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Consultation du stock Nirgescom **en ligne**, sans rien garder (TASK-23, SPEC §9) : le stock de
 * n'importe quel dépôt (`GET /stock?magasin=`), ou un article dans tous les dépôts
 * (`GET /stock?code_produit=`).
 *
 * Relie le client, les décisions pures de [StockEnLigne] et deux lectures locales (noms des dépôts
 * dans `magasins`, nom de repli au catalogue) ; n'écrit **rien**, ni dans Room ni dans
 * [ParametresSync]. La copie hors ligne du dépôt réglé reste l'affaire de [StockNirgescomService].
 *
 * Exige l'adresse du serveur et la clé d'API, pas le dépôt réglé : la clé ne restreint pas
 * `/stock`. Le dépôt réglé, s'il y en a un, sert seulement à mettre sa ligne en évidence.
 */
@Singleton
class StockEnLigneService @Inject constructor(
    private val client: NirgescomClient,
    private val parametres: ParametresSync,
    private val magasinDao: MagasinDao,
    private val articleDao: ArticleDao
) {

    /** Adresse et clé réglées : la consultation est possible (réseau mis à part). */
    val estConfigure: Boolean
        get() = parametres.urlApi.isNotBlank() && parametres.cleApi.isNotBlank()

    /** Stock du dépôt [codeMagasin] (code Nirgescom, texte opaque). */
    suspend fun consulterDepot(codeMagasin: String): ResultatStockEnLigne {
        if (!estConfigure) return ResultatStockEnLigne.NonConfigure(StockEnLigne.MESSAGE_NON_CONFIGURE)
        val code = StockEnLigne.codeAInterroger(codeMagasin)
            ?: return ResultatStockEnLigne.Echec(StockEnLigne.MESSAGE_CODE_DEPOT_VIDE)
        return when (val reponse = client.consulterStockDepot(code)) {
            is ResultatReferentiel.Ok -> {
                val distant = reponse.donnees
                StockEnLigne.depot(
                    codeMagasin = code,
                    nomDepot = magasinDao.findByCode(code)?.nomMagasin,
                    magasinRegle = parametres.magasinCode,
                    distant = distant,
                    nomsCatalogue = nomsCatalogue(StockEnLigne.codesSansNom(distant.lignes))
                )
            }
            else -> StockEnLigne.echec(reponse)
        }
    }

    /** L'article [codeProduit] dans tous les dépôts. */
    suspend fun consulterArticle(codeProduit: String): ResultatStockEnLigne {
        if (!estConfigure) return ResultatStockEnLigne.NonConfigure(StockEnLigne.MESSAGE_NON_CONFIGURE)
        val code = StockEnLigne.codeAInterroger(codeProduit)
            ?: return ResultatStockEnLigne.Echec(StockEnLigne.MESSAGE_CODE_ARTICLE_VIDE)
        return when (val reponse = client.consulterStockArticle(code)) {
            is ResultatReferentiel.Ok -> {
                val distant = reponse.donnees
                val sansNom = distant.lignes.none { !it.nomProduit.isNullOrBlank() }
                StockEnLigne.article(
                    codeProduit = code,
                    nomCatalogue = if (sansNom) articleDao.findByCodeProduit(code)?.nomProduit else null,
                    magasinRegle = parametres.magasinCode,
                    distant = distant,
                    nomsDepots = magasinDao.getAll().associate { it.codeMagasin to it.nomMagasin }
                )
            }
            else -> StockEnLigne.echec(reponse)
        }
    }

    /** Noms du catalogue local pour [codes], par lots (limite de paramètres de SQLite). */
    private suspend fun nomsCatalogue(codes: List<String>): Map<String, String> {
        if (codes.isEmpty()) return emptyMap()
        return codes.chunked(TAILLE_LOT)
            .flatMap { lot -> articleDao.findByCodesProduit(lot) }
            .associate { it.codeProduit to it.nomProduit }
    }

    private companion object {
        const val TAILLE_LOT = 500
    }
}
