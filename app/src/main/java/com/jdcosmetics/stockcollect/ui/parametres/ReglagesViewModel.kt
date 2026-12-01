package com.jdcosmetics.stockcollect.ui.parametres

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.ArtCodebarreDao
import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.db.dao.ArticleOdooDao
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.prefs.PreferencesRecettes
import com.jdcosmetics.stockcollect.domain.service.ConnexionOdooService
import com.jdcosmetics.stockcollect.domain.service.DureeMaxRecettes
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
 * @property dureeMaxRecettes durée maximale d'une consultation des recettes (TASK-28).
 * @property modeOdoo connexion par compte Odoo (TASK-33.2) : les sections Compte Odoo et
 *   Emplacement remplacent la connexion à Nirgescom ; l'import devient « Catalogue Odoo » et la
 *   section Recettes disparaît (TASK-33.3).
 */
data class ResumeReglages(
    val connexionReglee: Boolean = false,
    val adresseReglee: Boolean = false,
    val depot: String = "",
    val tablette: String = "",
    val nbArticles: Int = 0,
    val nbCodesBarres: Int = 0,
    val dernierImport: String? = null,
    val dureeMaxRecettes: DureeMaxRecettes = DureeMaxRecettes.PAR_DEFAUT,
    val modeOdoo: Boolean = false,
    val utilisateurOdoo: String = "",
    val loginOdoo: String = "",
    val entrepotOdoo: String = "",
    val nbArticlesOdoo: Int = 0,
    val dernierImportOdoo: String? = null,
)

/**
 * Onglet Réglages : une liste de sections (Connexion, Import du catalogue, Apparence, Recettes,
 * À propos). Les trois premières ouvrent leur écran ; Recettes se règle sur place, par un dialogue
 * ([definirDureeMaxRecettes]). L'apparence se lit dans le thème.
 */
@HiltViewModel
class ReglagesViewModel @Inject constructor(
    private val parametres: ParametresSync,
    private val articleDao: ArticleDao,
    private val artCodebarreDao: ArtCodebarreDao,
    private val articleOdooDao: ArticleOdooDao,
    private val preferencesRecettes: PreferencesRecettes,
    private val connexionOdoo: ConnexionOdooService,
) : ViewModel() {

    private val _resume = MutableLiveData(ResumeReglages())
    val resume: LiveData<ResumeReglages> = _resume

    init {
        // Relu aussi à chaque changement d'étape de connexion (TASK-33.2) : un emplacement
        // choisi par-dessus cet écran, ou une déconnexion. Le premier état reçu fait la lecture
        // initiale.
        viewModelScope.launch {
            parametres.etapeConnexion.collect { rafraichir() }
        }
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
                dureeMaxRecettes = preferencesRecettes.dureeMax(),
                modeOdoo = parametres.modeOdoo,
                utilisateurOdoo = parametres.utilisateurOdooNom,
                loginOdoo = parametres.utilisateurOdooLogin,
                entrepotOdoo = parametres.entrepotOdooNom,
                nbArticlesOdoo = articleOdooDao.count(),
                dernierImportOdoo = articleOdooDao.derniereDateImport(),
            )
        }
    }

    /** Rouvre le choix de l'emplacement, par-dessus l'app ; « Annuler » y garde l'actuel. */
    fun changerEmplacementOdoo() = connexionOdoo.changerEmplacement()

    /** La porte de connexion s'affiche d'elle-même ; les sessions restent sur la tablette. */
    fun deconnecterOdoo() {
        viewModelScope.launch { connexionOdoo.deconnecter() }
    }

    /** Écrit la durée maximale des recettes ; l'écran Recettes la relit à son retour au premier plan. */
    fun definirDureeMaxRecettes(duree: DureeMaxRecettes) {
        preferencesRecettes.definirDureeMax(duree)
        _resume.value = (_resume.value ?: ResumeReglages()).copy(dureeMaxRecettes = duree)
    }
}
