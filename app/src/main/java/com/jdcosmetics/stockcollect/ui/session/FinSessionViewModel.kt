package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.LigneCollecteDao
import com.jdcosmetics.stockcollect.data.db.dao.SessionDao
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import com.jdcosmetics.stockcollect.domain.service.SyncService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** L'envoi à Nirgescom vu depuis l'écran de fin de clôture. */
sealed class EnvoiUiState {
    object Idle : EnvoiUiState()
    object Loading : EnvoiUiState()
    data class Succes(val message: String) : EnvoiUiState()

    /** [reessayable] : `503` ou réseau — « Réessayer » a une chance d'aboutir. */
    data class Echec(val message: String, val reessayable: Boolean) : EnvoiUiState()
}

/**
 * Fin de clôture (TASK-25) : récapitulatif de la session qui vient d'être clôturée, envoi à
 * Nirgescom sur place. L'export CSV passe par `ExportViewModel`, réutilisé tel quel.
 *
 * DAO injectés directement, comme les autres ViewModels (CLAUDE.md : seul `SaisieViewModel`
 * passe par `SessionRepository`).
 */
@HiltViewModel
class FinSessionViewModel @Inject constructor(
    private val sessionDao: SessionDao,
    private val ligneDao: LigneCollecteDao,
    private val syncService: SyncService,
    private val parametres: ParametresSync
) : ViewModel() {

    private val _session = MutableLiveData<SessionEntity?>()
    val session: LiveData<SessionEntity?> = _session

    private val _lignes = MutableLiveData<List<LigneCollecteEntity>>(emptyList())
    val lignes: LiveData<List<LigneCollecteEntity>> = _lignes

    private val _envoi = MutableLiveData<EnvoiUiState>(EnvoiUiState.Idle)
    val envoi: LiveData<EnvoiUiState> = _envoi

    private var idSession: Long = -1L

    /** Adresse, clé et dépôt réglés : sans eux, l'envoi n'est pas proposé, seulement expliqué. */
    val apiConfiguree: Boolean
        get() = parametres.estConfigure

    /** Ignoré s'il ne change pas : une recomposition ou une rotation ne relit rien. */
    fun charger(idSession: Long) {
        if (this.idSession == idSession) return
        this.idSession = idSession
        viewModelScope.launch {
            _session.value = sessionDao.getById(idSession)
            _lignes.value = ligneDao.getLignesBySessionSync(idSession)
        }
    }

    /** Relit la session (statut d'envoi, statut après export). */
    fun rafraichir() {
        if (idSession < 0) return
        viewModelScope.launch { _session.value = sessionDao.getById(idSession) }
    }

    fun envoyer() {
        if (idSession < 0 || _envoi.value == EnvoiUiState.Loading) return
        _envoi.value = EnvoiUiState.Loading
        viewModelScope.launch {
            _envoi.value = when (val resultat = syncService.synchroniser(idSession)) {
                is ResultatSync.Ok -> EnvoiUiState.Succes(
                    messageEnvoiReussi(resultat, Catalogue.label(_session.value?.catalogue ?: Catalogue.NIRGESCOM))
                )
                is ResultatSync.Reessayable -> EnvoiUiState.Echec(resultat.message, reessayable = true)
                is ResultatSync.Refuse -> EnvoiUiState.Echec(resultat.message, reessayable = false)
                is ResultatSync.Impossible -> EnvoiUiState.Echec(resultat.message, reessayable = false)
            }
            _session.value = sessionDao.getById(idSession)
        }
    }
}
