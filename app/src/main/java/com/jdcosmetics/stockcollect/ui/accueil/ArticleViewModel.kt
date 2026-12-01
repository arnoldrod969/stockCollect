package com.jdcosmetics.stockcollect.ui.accueil

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.domain.service.BarcodeScanService
import com.jdcosmetics.stockcollect.domain.service.InfoStock
import com.jdcosmetics.stockcollect.domain.service.ResolutionResult
import com.jdcosmetics.stockcollect.domain.service.ResultatStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigneService
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** L'article affiché (ou pourquoi il n'y en a pas). */
sealed class FicheArticle {
    /** Rien encore : l'écran invite à scanner ou chercher. */
    object Aucune : FicheArticle()
    object Chargement : FicheArticle()

    /** Code-barres absent du catalogue **et** des codes-barres secondaires. */
    data class CodeInconnu(val codeBarre: String) : FicheArticle()

    /**
     * Code produit demandé (ouverture depuis une liste, TASK-30 : ligne « Autre dépôt ») absent du
     * catalogue local. Pas une impasse : la fiche montre le code, la copie hors ligne du dépôt
     * réglé et « Dans tous les dépôts » (en ligne, à la demande) ; le nom vient de ce résultat
     * ([EtatArticle.nomEnLigne]).
     */
    data class ProduitInconnu(val codeProduit: String, val stock: InfoStock = InfoStock.Inconnu) : FicheArticle()

    /**
     * @property codeBarreScanne le code lu, `null` si l'article vient d'une recherche ou d'un code
     *   produit.
     * @property viaTableCB le code lu est un code-barres secondaire (`art_codebarre`).
     * @property stock copie hors ligne du dépôt réglé ; [InfoStock.Inconnu] n'est **pas** zéro.
     */
    data class Trouvee(
        val article: ArticleEntity,
        val codeBarreScanne: String?,
        val viaTableCB: Boolean,
        val stock: InfoStock,
    ) : FicheArticle()
}

/** « Dans tous les dépôts » : chargé en ligne, seulement à la demande. */
sealed class StockTousDepots {
    object NonDemande : StockTousDepots()
    object Chargement : StockTousDepots()
    data class Resultat(val resultat: ResultatStockEnLigne) : StockTousDepots()
}

data class EtatArticle(
    val fiche: FicheArticle = FicheArticle.Aucune,
    val requete: String = "",
    val resultats: List<ArticleEntity> = emptyList(),
    /** Une recherche attend sa réponse : ne pas encore dire « aucun article ». */
    val rechercheEnCours: Boolean = false,
    val tousDepots: StockTousDepots = StockTousDepots.NonDemande,
    val afficherZeros: Boolean = false,
    /** Libellé du dépôt réglé (copie hors ligne), vide s'il n'y en a pas. */
    val magasin: String = "",
    /** Adresse et clé réglées : la consultation en ligne est possible (réseau mis à part). */
    val enLigneConfigure: Boolean = false,
    /** Nom lu en ligne d'un article hors catalogue ([FicheArticle.ProduitInconnu]), sinon `null`. */
    val nomEnLigne: String? = null,
)

/** Le code produit de la fiche affichée, s'il y en a un (trouvée au catalogue ou non). */
internal fun FicheArticle.codeProduit(): String? = when (this) {
    is FicheArticle.Trouvee -> article.codeProduit
    is FicheArticle.ProduitInconnu -> codeProduit
    else -> null
}

/**
 * Fiche article consultée **hors de toute session** (TASK-25).
 *
 * Ne dépend volontairement ni de `SessionRepository` ni de `LigneCollecteDao` : rien ici ne peut
 * ajouter une ligne à une session. L'ancien « Scanner un article » de l'accueil passait par le
 * scan de saisie et pouvait compléter un brouillon oublié.
 *
 * Arguments de navigation lus dans le [SavedStateHandle] : [Routes.ARG_CODE_BARRE] est résolu comme
 * un scan (deux étapes, [BarcodeScanService.resoudre]), sinon [Routes.ARG_CODE_PRODUIT] est lu au
 * catalogue, sinon l'écran s'ouvre sur sa recherche.
 */
@HiltViewModel
class ArticleViewModel @Inject constructor(
    etatSauve: SavedStateHandle,
    private val scanService: BarcodeScanService,
    private val articleDao: ArticleDao,
    private val stockService: StockNirgescomService,
    private val stockEnLigneService: StockEnLigneService,
) : ViewModel() {

    private val _etat = MutableStateFlow(EtatArticle())
    val etat: StateFlow<EtatArticle> = _etat.asStateFlow()

    private val _retoursScan = Channel<Boolean>(Channel.BUFFERED)
    /** Un par scan résolu : `true` trouvé (bip), `false` inconnu (signal distinct). */
    val retoursScan: Flow<Boolean> = _retoursScan.receiveAsFlow()

    /** L'écran a été ouvert sans argument : il commence par scanner ou chercher. */
    val ouvertSansArgument: Boolean

    private var jobFiche: Job? = null
    private var jobRecherche: Job? = null
    private var jobEnLigne: Job? = null

    init {
        val codeBarre = etatSauve.get<String>(Routes.ARG_CODE_BARRE)?.takeIf { it.isNotBlank() }
        val codeProduit = etatSauve.get<String>(Routes.ARG_CODE_PRODUIT)?.takeIf { it.isNotBlank() }
        ouvertSansArgument = codeBarre == null && codeProduit == null
        rafraichir()
        when {
            codeBarre != null -> resoudre(codeBarre, signaler = false)
            codeProduit != null -> ouvrirProduit(codeProduit)
        }
    }

    /** Relit réglages et stock hors ligne (retour au premier plan : le stock a pu être mis à jour). */
    fun rafraichir() {
        _etat.update { it.copy(magasin = stockService.magasin, enLigneConfigure = stockEnLigneService.estConfigure) }
        val fiche = _etat.value.fiche as? FicheArticle.Trouvee ?: return
        viewModelScope.launch {
            val stock = stockService.info(fiche.article.codeProduit)
            _etat.update { e ->
                val courante = e.fiche as? FicheArticle.Trouvee
                if (courante?.article?.codeProduit == fiche.article.codeProduit) e.copy(fiche = courante.copy(stock = stock)) else e
            }
        }
    }

    /** Un code lu (caméra ou douchette) : remplace l'article affiché. */
    fun scanner(code: String) {
        if (code.isBlank()) return
        resoudre(code, signaler = true)
    }

    private fun resoudre(code: String, signaler: Boolean) {
        nouvelleFiche {
            when (val r = scanService.resoudre(code)) {
                is ResolutionResult.Trouve -> {
                    publier(FicheArticle.Trouvee(r.article, r.codeBarre, r.viaTableCB, stockService.info(r.article.codeProduit)))
                    if (signaler) _retoursScan.send(true)
                }
                is ResolutionResult.NonTrouve -> {
                    publier(FicheArticle.CodeInconnu(r.codeBarre))
                    if (signaler) _retoursScan.send(false)
                }
            }
        }
    }

    /** Ouvre l'article [codeProduit] du catalogue local. */
    fun ouvrirProduit(codeProduit: String) {
        nouvelleFiche {
            val article = articleDao.findByCodeProduit(codeProduit)
            if (article == null) {
                // Pas d'appel réseau implicite, comme pour un article connu : « Voir le stock en
                // ligne » reste un geste, et son résultat apporte le nom.
                publier(FicheArticle.ProduitInconnu(codeProduit, stockService.info(codeProduit)))
            } else {
                publier(FicheArticle.Trouvee(article, null, false, stockService.info(article.codeProduit)))
            }
        }
    }

    /** Un résultat de recherche choisi. */
    fun choisir(article: ArticleEntity) {
        nouvelleFiche {
            publier(FicheArticle.Trouvee(article, null, false, stockService.info(article.codeProduit)))
        }
    }

    /** Remplace la fiche : recherche fermée, stock en ligne oublié (il concernait l'ancien article). */
    private fun nouvelleFiche(charger: suspend () -> Unit) {
        jobFiche?.cancel()
        jobEnLigne?.cancel()
        jobRecherche?.cancel()
        _etat.update {
            it.copy(
                fiche = FicheArticle.Chargement, requete = "", resultats = emptyList(), rechercheEnCours = false,
                tousDepots = StockTousDepots.NonDemande, afficherZeros = false, nomEnLigne = null,
            )
        }
        jobFiche = viewModelScope.launch { charger() }
    }

    private fun publier(fiche: FicheArticle) {
        _etat.update { it.copy(fiche = fiche) }
    }

    /** Recherche par nom, code produit ou code-barres principal, dès 2 caractères. */
    fun rechercher(texte: String) {
        _etat.update { it.copy(requete = texte) }
        jobRecherche?.cancel()
        val requete = texte.trim()
        if (requete.length < LONGUEUR_MIN_RECHERCHE) {
            _etat.update { it.copy(resultats = emptyList(), rechercheEnCours = false) }
            return
        }
        _etat.update { it.copy(rechercheEnCours = true) }
        jobRecherche = viewModelScope.launch {
            delay(DELAI_RECHERCHE_MS)
            val resultats = articleDao.searchAllSync(requete)
            _etat.update { it.copy(resultats = resultats, rechercheEnCours = false) }
        }
    }

    /** Stock de l'article affiché dans tous les dépôts, lu en ligne ; rien n'est gardé. */
    fun chargerTousDepots() {
        val code = _etat.value.fiche.codeProduit() ?: return
        if (_etat.value.tousDepots is StockTousDepots.Chargement) return
        _etat.update { it.copy(tousDepots = StockTousDepots.Chargement, enLigneConfigure = stockEnLigneService.estConfigure) }
        jobEnLigne = viewModelScope.launch {
            val resultat = stockEnLigneService.consulterArticle(code)
            _etat.update { e ->
                // Un autre article a pu être scanné entre-temps : ce résultat ne le concerne pas.
                if (e.fiche.codeProduit() == code) {
                    e.copy(
                        tousDepots = StockTousDepots.Resultat(resultat),
                        nomEnLigne = if (e.fiche is FicheArticle.ProduitInconnu) {
                            StockEnLigne.nomArticle(resultat) ?: e.nomEnLigne
                        } else null,
                    )
                } else e
            }
        }
    }

    fun basculerZeros() {
        _etat.update { it.copy(afficherZeros = !it.afficherZeros) }
    }

    companion object {
        const val LONGUEUR_MIN_RECHERCHE = 2
        /** Plafond de `ArticleDao.searchAllSync` : atteint, l'écran invite à préciser. */
        const val RESULTATS_MAX = 50
        const val DELAI_RECHERCHE_MS = 200L
    }
}
