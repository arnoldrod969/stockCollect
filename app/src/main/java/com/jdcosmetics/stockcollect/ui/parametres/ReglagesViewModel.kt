package com.jdcosmetics.stockcollect.ui.parametres

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.ArtCodebarreDao
import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Ce que la liste des Réglages résume de chaque section, relu à chaque retour sur l'écran.
 *
 * @property connexionReglee adresse, clé et dépôt réglés (`ParametresSync.estConfigure`).
 * @property depot libellé du dépôt réglé, `""` si aucun.
 * @property tablette identifiant de la tablette, `""` si aucun.
 * @property dernierImport date ISO du dernier import du catalogue, `null` si jamais.
 */
data class ResumeReglages(
    val connexionReglee: Boolean = false,
    val adresseReglee: Boolean = false,
    val depot: String = "",
    val tablette: String = "",
    val nbArticles: Int = 0,
    val nbCodesBarres: Int = 0,
    val dernierImport: String? = null,
)

/**
 * Onglet Réglages : une liste de sections (Connexion, Import du catalogue, Apparence, À propos)
 * qui ouvrent chacune leur écran. Ne modifie rien ; l'apparence se lit dans le thème.
 */
@HiltViewModel
class ReglagesViewModel @Inject constructor(
    private val parametres: ParametresSync,
    private val articleDao: ArticleDao,
    private val artCodebarreDao: ArtCodebarreDao,
) : ViewModel() {

    private val _resume = MutableLiveData(ResumeReglages())
    val resume: LiveData<ResumeReglages> = _resume

    init {
        rafraichir()
    }

    fun rafraichir() {
        viewModelScope.launch {
            _resume.value = ResumeReglages(
                connexionReglee = parametres.estConfigure,
                adresseReglee = parametres.urlApi.isNotBlank() && parametres.cleApi.isNotBlank(),
                depot = parametres.magasinLibelle,
                tablette = parametres.identifiantTablette,
                nbArticles = articleDao.count(),
                nbCodesBarres = artCodebarreDao.count(),
                dernierImport = articleDao.getLastImportDate(),
            )
        }
    }
}
