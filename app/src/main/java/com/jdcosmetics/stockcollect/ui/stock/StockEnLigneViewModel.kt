package com.jdcosmetics.stockcollect.ui.stock

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.db.dao.MagasinDao
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.MagasinEntity
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.domain.service.ResultatStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigneService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Une consultation en ligne : [resultat] reste affiché pendant qu'une actualisation tourne
 * ([enCours]), pour que la liste ne disparaisse pas à chaque « Actualiser ». `null` : rien encore
 * consulté.
 */
data class ConsultationStock(
    val enCours: Boolean = false,
    val resultat: ResultatStockEnLigne? = null,
)

/** L'article choisi dans l'onglet « Un article ». [nom] `null` : code tapé, absent du catalogue. */
data class ArticleConsulte(val codeProduit: String, val nom: String?)

/**
 * Onglets « Autre dépôt » et « Un article » de l'écran Stock (TASK-23) : consultation **en ligne**
 * du stock Nirgescom, par [StockEnLigneService], qui n'écrit rien sur la tablette.
 *
 * L'onglet « Mon dépôt » (copie hors ligne) reste à [StockViewModel], inchangé.
 *
 * Jamais d'appel sans code : un dépôt doit être choisi, un article désigné. Une nouvelle
 * consultation annule celle en cours du même onglet (choix changé pendant le chargement).
 */
@HiltViewModel
class StockEnLigneViewModel @Inject constructor(
    private val service: StockEnLigneService,
    private val parametres: ParametresSync,
    private val magasinDao: MagasinDao,
    private val articleDao: ArticleDao,
) : ViewModel() {

    private val _configure = MutableLiveData(service.estConfigure)
    /** Adresse et clé réglées : sans elles, les deux onglets disent où les régler. */
    val configure: LiveData<Boolean> = _configure

    private val _magasins = MutableLiveData<List<MagasinEntity>>(emptyList())
    /** Tous les dépôts du cache, y compris ceux sans nom (consultables par leur code). */
    val magasins: LiveData<List<MagasinEntity>> = _magasins

    private val _magasinRegle = MutableLiveData(parametres.magasinCode)
    /** Code du dépôt réglé (`""` si aucun), pour le signaler dans le choix et les résultats. */
    val magasinRegle: LiveData<String> = _magasinRegle

    private val _depotChoisi = MutableLiveData<MagasinEntity?>(null)
    val depotChoisi: LiveData<MagasinEntity?> = _depotChoisi

    private val _consultationDepot = MutableLiveData(ConsultationStock())
    val consultationDepot: LiveData<ConsultationStock> = _consultationDepot

    private val _resultatsRecherche = MutableLiveData<List<ArticleEntity>>(emptyList())
    val resultatsRecherche: LiveData<List<ArticleEntity>> = _resultatsRecherche

    private val _articleChoisi = MutableLiveData<ArticleConsulte?>(null)
    val articleChoisi: LiveData<ArticleConsulte?> = _articleChoisi

    private val _consultationArticle = MutableLiveData(ConsultationStock())
    val consultationArticle: LiveData<ConsultationStock> = _consultationArticle

    private var travailDepot: Job? = null
    private var travailArticle: Job? = null
    private var travailRecherche: Job? = null

    init {
        rafraichir()
    }

    /** Relu au retour sur l'écran : connexion et liste des dépôts ont pu changer dans Réglages. */
    fun rafraichir() {
        _configure.value = service.estConfigure
        _magasinRegle.value = parametres.magasinCode
        viewModelScope.launch {
            val liste = magasinDao.getAll()
            _magasins.value = liste
            // Un dépôt retiré du cache entre-temps n'est plus proposé ; le résultat déjà lu reste.
            _depotChoisi.value?.let { choisi ->
                _depotChoisi.value = liste.firstOrNull { it.codeMagasin == choisi.codeMagasin } ?: choisi
            }
        }
    }

    // ---- Autre dépôt ----------------------------------------------------------------------

    fun choisirDepot(magasin: MagasinEntity) {
        _depotChoisi.value = magasin
        _consultationDepot.value = ConsultationStock()
        actualiserDepot()
    }

    /** Relit le dépôt choisi. Sans dépôt choisi, ne fait rien : aucun appel sans code. */
    fun actualiserDepot() {
        val code = _depotChoisi.value?.codeMagasin?.let(StockEnLigne::codeAInterroger) ?: return
        travailDepot?.cancel()
        _consultationDepot.value = (_consultationDepot.value ?: ConsultationStock()).copy(enCours = true)
        travailDepot = viewModelScope.launch {
            val resultat = service.consulterDepot(code)
            _consultationDepot.value = ConsultationStock(enCours = false, resultat = resultat)
            if (resultat is ResultatStockEnLigne.NonConfigure) _configure.value = false
        }
    }

    // ---- Un article -----------------------------------------------------------------------

    /** Recherche au catalogue local, à chaque frappe (légèrement différée). Vide : aucun résultat. */
    fun rechercherArticle(texte: String) {
        travailRecherche?.cancel()
        val requete = texte.trim()
        if (requete.isEmpty()) {
            _resultatsRecherche.value = emptyList()
            return
        }
        travailRecherche = viewModelScope.launch {
            delay(DELAI_RECHERCHE_MS)
            _resultatsRecherche.value = articleDao.searchAllSync(requete)
        }
    }

    fun choisirArticle(article: ArticleEntity) {
        consulterArticle(ArticleConsulte(article.codeProduit, article.nomProduit))
    }

    /**
     * Un code tapé tel quel, pour un article absent du catalogue de la tablette (Nirgescom peut
     * le connaître dans un autre dépôt). Un code vide est ignoré.
     */
    fun choisirCodeSaisi(code: String) {
        val propre = StockEnLigne.codeAInterroger(code) ?: return
        consulterArticle(ArticleConsulte(propre, null))
    }

    private fun consulterArticle(article: ArticleConsulte) {
        _articleChoisi.value = article
        _consultationArticle.value = ConsultationStock()
        actualiserArticle()
    }

    fun actualiserArticle() {
        val code = _articleChoisi.value?.codeProduit?.let(StockEnLigne::codeAInterroger) ?: return
        travailArticle?.cancel()
        _consultationArticle.value = (_consultationArticle.value ?: ConsultationStock()).copy(enCours = true)
        travailArticle = viewModelScope.launch {
            val resultat = service.consulterArticle(code)
            _consultationArticle.value = ConsultationStock(enCours = false, resultat = resultat)
            if (resultat is ResultatStockEnLigne.NonConfigure) _configure.value = false
        }
    }

    /** Retour à la recherche : l'article et son résultat sont oubliés. */
    fun oublierArticle() {
        travailArticle?.cancel()
        _articleChoisi.value = null
        _consultationArticle.value = ConsultationStock()
    }

    private companion object {
        const val DELAI_RECHERCHE_MS = 200L
    }
}
