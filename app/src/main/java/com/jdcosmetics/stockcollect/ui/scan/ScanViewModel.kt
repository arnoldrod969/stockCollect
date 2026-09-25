package com.jdcosmetics.stockcollect.ui.scan

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.domain.service.BarcodeScanService
import com.jdcosmetics.stockcollect.domain.service.InfoStock
import com.jdcosmetics.stockcollect.domain.service.ResolutionResult
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import com.jdcosmetics.stockcollect.util.Constants
import com.jdcosmetics.stockcollect.util.Event
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class ScanUiState {
    object Idle : ScanUiState()
    object Scanning : ScanUiState()
    data class Resolu(val result: ResolutionResult.Trouve) : ScanUiState()
    data class NonTrouve(val codeBarre: String) : ScanUiState()
    object Loading : ScanUiState()
}

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val scanService: BarcodeScanService,
    private val articleDao: ArticleDao,
    private val stockService: StockNirgescomService
) : ViewModel() {

    private val _uiState = MutableLiveData<Event<ScanUiState>>(Event(ScanUiState.Idle))
    val uiState: LiveData<Event<ScanUiState>> = _uiState

    private val _searchResults = MutableLiveData<List<ArticleEntity>>(emptyList())
    val searchResults: LiveData<List<ArticleEntity>> = _searchResults

    /**
     * Stock Nirgescom de l'article résolu, déjà mis en texte (« Stock Nirgescom : 12 (au 25/09
     * 14:20) » ou « Stock inconnu »), `null` tant qu'aucun article n'est résolu. Lu dans la copie
     * locale seulement : jamais de réseau au scan (TASK-20).
     */
    private val _stockArticle = MutableLiveData<String?>(null)
    val stockArticle: LiveData<String?> = _stockArticle

    /** Libellés de stock des résultats de recherche, remplis **avant** la publication des résultats. */
    @Volatile
    private var stocksRecherche: Map<String, InfoStock> = emptyMap()

    private var dernierScanMs = 0L
    private var resolutionJob: Job? = null

    fun rechercherArticles(query: String) {
        viewModelScope.launch {
            val articles = articleDao.searchAllSync(query)
            stocksRecherche = stockService.infos(articles.map { it.codeProduit })
            _searchResults.postValue(articles)
        }
    }

    /** Libellé de stock d'un résultat de recherche (« Stock inconnu » faute de copie). */
    fun libelleStockRecherche(codeProduit: String): String =
        StockNirgescom.libelle(stocksRecherche[codeProduit] ?: InfoStock.Inconnu)

    fun onCodeBarreDetecte(codeBarre: String) {
        val maintenant = System.currentTimeMillis()
        if (maintenant - dernierScanMs < Constants.SCAN_DEBOUNCE_MS) return
        dernierScanMs = maintenant

        resolutionJob?.cancel()
        resolutionJob = viewModelScope.launch {
            _uiState.value = Event(ScanUiState.Loading)
            val result = scanService.resoudre(codeBarre)
            _stockArticle.value = (result as? ResolutionResult.Trouve)?.let {
                StockNirgescom.libelle(stockService.info(it.article.codeProduit))
            }
            _uiState.value = Event(when (result) {
                is ResolutionResult.Trouve -> ScanUiState.Resolu(result)
                is ResolutionResult.NonTrouve -> ScanUiState.NonTrouve(result.codeBarre)
            })
        }
    }

    fun onSaisieManuelle(codeBarre: String) {
        if (codeBarre.isBlank()) return
        onCodeBarreDetecte(codeBarre)
    }

    fun reset() {
        _uiState.value = Event(ScanUiState.Idle)
        _stockArticle.value = null
        dernierScanMs = 0L
    }
}
