package com.jdcosmetics.stockcollect.ui.stock

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.ArticleStock
import com.jdcosmetics.stockcollect.data.db.dao.StockDao
import com.jdcosmetics.stockcollect.domain.service.EtatStock
import com.jdcosmetics.stockcollect.domain.service.MiseAJourStock
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class StockUiState {
    object Idle : StockUiState()
    object Loading : StockUiState()

    /** Stock écrit : court message de réussite. */
    data class Succes(val message: String) : StockUiState()

    /** Rien n'a été écrit (réponse vide, refus, réseau) : message complet, dans un dialogue. */
    data class Echec(val titre: String, val message: String) : StockUiState()
}

/**
 * Écran Stock (TASK-20) : la copie locale du stock Nirgescom du dépôt réglé, articles du catalogue
 * × stock, filtrable par nom ou code, et la mise à jour depuis l'API.
 *
 * Tout l'affichage se lit en base : l'écran fonctionne sans réseau, avec « inconnu » partout tant
 * qu'aucun stock valable n'est téléchargé.
 */
@HiltViewModel
class StockViewModel @Inject constructor(
    private val stockDao: StockDao,
    private val stockService: StockNirgescomService
) : ViewModel() {

    private val filtre = MutableStateFlow("")

    /** Copie affichable ? Une copie venue d'un autre dépôt passe toutes les quantités à « inconnu ». */
    private val copieValide = MutableStateFlow(false)

    private val _articles = MutableLiveData<List<ArticleStock>>(emptyList())
    val articles: LiveData<List<ArticleStock>> = _articles

    private val _etat = MutableLiveData<EtatStock?>(null)
    val etat: LiveData<EtatStock?> = _etat

    private val _descriptionCopie = MutableLiveData("")
    val descriptionCopie: LiveData<String> = _descriptionCopie

    private val _configure = MutableLiveData(stockService.estConfigure)
    val configure: LiveData<Boolean> = _configure

    private val _uiState = MutableLiveData<StockUiState>(StockUiState.Idle)
    val uiState: LiveData<StockUiState> = _uiState

    val magasin: String get() = stockService.magasin

    init {
        @OptIn(ExperimentalCoroutinesApi::class)
        viewModelScope.launch {
            filtre.flatMapLatest { stockDao.observerArticlesAvecStock(it) }
                .combine(copieValide) { liste, valide ->
                    if (valide) liste else liste.map { it.copy(quantite = null) }
                }
                .collect { _articles.value = it }
        }
        rafraichir()
    }

    /** Relu à chaque retour sur l'écran : le dépôt réglé a pu changer dans Paramètres. */
    fun rafraichir() {
        _configure.value = stockService.estConfigure
        viewModelScope.launch {
            val etat = stockService.etat()
            _etat.value = etat
            _descriptionCopie.value = StockNirgescom.descriptionCopie(etat)
            copieValide.value = etat.valide
        }
    }

    fun filtrer(texte: String) {
        filtre.value = texte.trim()
    }

    fun mettreAJour() {
        if (_uiState.value == StockUiState.Loading) return
        _uiState.value = StockUiState.Loading
        viewModelScope.launch {
            _uiState.value = when (val r = stockService.mettreAJour()) {
                is MiseAJourStock.Remplace -> StockUiState.Succes(
                    "Stock mis à jour : ${r.nbLignes} articles, arrêté le " +
                        StockNirgescom.formatDate(r.arreteLe) + "." +
                        if (r.lignesIgnorees > 0) " ${r.lignesIgnorees} lignes incomplètes ignorées." else ""
                )
                MiseAJourStock.DejaAJour -> StockUiState.Succes(StockNirgescom.MESSAGE_A_JOUR)
                is MiseAJourStock.Conserve -> StockUiState.Echec("Stock non modifié", r.message)
                is MiseAJourStock.Echec -> StockUiState.Echec("Mise à jour impossible", r.message)
            }
            rafraichir()
        }
    }

    fun resetState() {
        _uiState.value = StockUiState.Idle
    }
}
