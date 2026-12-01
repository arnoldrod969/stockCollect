package com.jdcosmetics.stockcollect.domain.service

import android.database.SQLException
import androidx.annotation.VisibleForTesting
import com.jdcosmetics.stockcollect.data.db.dao.StockDao
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.data.remote.StockDistant
import com.jdcosmetics.stockcollect.util.DateUtils
import javax.inject.Inject
import javax.inject.Singleton

/** Issue d'une mise à jour du stock, telle que l'écran Stock doit la raconter. */
sealed class MiseAJourStock {
    data class Remplace(val nbLignes: Int, val lignesIgnorees: Int, val arreteLe: String) : MiseAJourStock()

    /** `304` : succès, rien n'est réécrit ; l'heure du contrôle est retenue. */
    object DejaAJour : MiseAJourStock()

    /** Réponse vide : rien n'est effacé, [message] le dit. */
    data class Conserve(val message: String) : MiseAJourStock()

    data class Echec(val message: String) : MiseAJourStock()
}

/**
 * Stock Nirgescom du dépôt réglé, téléchargé puis consulté hors ligne (TASK-20, SPEC §9).
 *
 * Relie le client, les décisions pures de [StockNirgescom] et [ParametresSync] ; n'invente aucune
 * règle. Sans réseau ni stock téléchargé, tout le reste de l'app fonctionne comme avant : les
 * lectures ([info], [infos]) rendent [InfoStock.Inconnu] et ne touchent jamais au réseau.
 *
 * Tenue de l'`ETag` (comme le catalogue) : effacé avant l'écriture, enregistré seulement **après**
 * une écriture réussie, rejoué seulement si la table n'est pas vide et vient du dépôt réglé.
 */
@Singleton
class StockNirgescomService @Inject constructor(
    private val client: NirgescomClient,
    private val parametres: ParametresSync,
    private val stockDao: StockDao
) {

    /** La mise à jour exige la même configuration que l'envoi d'une session. */
    val estConfigure: Boolean get() = parametres.estConfigure

    /** Libellé du dépôt réglé, pour dire à l'opérateur de quel stock il s'agit. */
    val magasin: String get() = parametres.magasinLibelle

    suspend fun mettreAJour(): MiseAJourStock {
        val magasin = parametres.magasinCode
        val etag = StockNirgescom.etagARejouer(
            stockDao.count(), magasin, parametres.stockMagasinCode, parametres.etagStock
        )
        return appliquerReponse(client.recupererStock(magasin, etag), magasin)
    }

    /**
     * La suite de [mettreAJour], une fois la réponse obtenue. Séparée de l'appel réseau pour être
     * éprouvée sur une base Room en mémoire avec des réponses fabriquées.
     *
     * @param magasin code du dépôt interrogé, retenu comme origine de la copie.
     * @param maintenant horodatage ISO de la tablette (repli de `arrete_le`, heure d'un `304`).
     */
    @VisibleForTesting
    internal suspend fun appliquerReponse(
        reponse: ResultatReferentiel<StockDistant>,
        magasin: String,
        maintenant: String = DateUtils.nowIso()
    ): MiseAJourStock = when (val suite = StockNirgescom.suiteStock(reponse)) {
        SuiteStock.DejaAJour -> {
            // Un 304 ne peut venir que d'un ETag rejoué, donc d'une copie valide ; la condition
            // garde l'heure du contrôle honnête si ce n'était pas le cas.
            if (StockNirgescom.copieValide(magasin, parametres.stockMagasinCode)) {
                parametres.stockVerifieLe = maintenant
            }
            MiseAJourStock.DejaAJour
        }
        is SuiteStock.Conserver -> {
            val copie = etat()
            MiseAJourStock.Conserve(
                StockNirgescom.messageConserve(
                    suite.raison,
                    copie.dateReference.takeIf {
                        copie.nbLignes > 0 && StockNirgescom.copieValide(magasin, copie.magasinCopie)
                    }
                )
            )
        }
        is SuiteStock.Echec -> MiseAJourStock.Echec(suite.message)
        is SuiteStock.Remplacer -> remplacer(suite, magasin, maintenant)
    }

    private suspend fun remplacer(
        suite: SuiteStock.Remplacer,
        magasin: String,
        maintenant: String
    ): MiseAJourStock {
        // Effacé avant d'écrire : si l'écriture échoue, aucun ETag ne prétend décrire la table.
        parametres.etagStock = ""
        try {
            stockDao.remplacerTout(suite.stock)
        } catch (e: SQLException) {
            return MiseAJourStock.Echec(
                "Le stock n'a pas pu être enregistré sur la tablette : ${e.message ?: "erreur de la base"}."
            )
        }
        val arreteLe = suite.arreteLe ?: maintenant
        parametres.stockMagasinCode = magasin
        parametres.stockArreteLe = arreteLe
        parametres.stockVerifieLe = ""
        parametres.etagStock = suite.etag.orEmpty()
        return MiseAJourStock.Remplace(suite.stock.size, suite.lignesIgnorees, arreteLe)
    }

    suspend fun etat(): EtatStock {
        val nb = stockDao.count()
        val magasinCopie = parametres.stockMagasinCode
        return EtatStock(
            nbLignes = nb,
            arreteLe = parametres.stockArreteLe,
            verifieLe = parametres.stockVerifieLe,
            magasinCopie = magasinCopie,
            valide = nb > 0 && StockNirgescom.copieValide(parametres.magasinCode, magasinCopie)
        )
    }

    /** Stock d'un article pour l'affichage ; [InfoStock.Inconnu] sans copie valable. */
    suspend fun info(codeProduit: String): InfoStock = infos(listOf(codeProduit))[codeProduit]
        ?: InfoStock.Inconnu

    /** Stock de plusieurs articles ; un code absent de la map est inconnu. */
    suspend fun infos(codesProduit: Collection<String>): Map<String, InfoStock> {
        if (codesProduit.isEmpty()) return emptyMap()
        val copie = etat()
        if (!copie.valide) return emptyMap()
        val au = copie.dateReference
        // SQLite limite le nombre de paramètres d'une requête (999 sur les anciennes versions).
        return codesProduit.distinct().chunked(TAILLE_LOT)
            .flatMap { lot -> stockDao.findByCodesProduit(lot) }
            .associate { it.codeProduit to InfoStock.Connu(it.quantite, au) }
    }

    private companion object {
        const val TAILLE_LOT = 500
    }
}
