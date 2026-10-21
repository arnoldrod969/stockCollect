package com.jdcosmetics.stockcollect.ui.historique

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.SessionDao
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Ce que l'écran Sessions affiche : la liste filtrée, les filtres actifs et les puces à proposer.
 * Absent (`null` côté écran) tant que la première lecture de la base n'est pas revenue.
 */
data class EtatSessions(
    val sessions: List<SessionEntity>,
    val filtreType: String?,
    val aEnvoyerSeulement: Boolean,
    /** Puces de type : Inventaire, Pré-commande, plus Entrée / Sortie s'il en reste. */
    val typesFiltrables: List<String>,
    val nbTotal: Int,
    val nbAEnvoyer: Int,
)

@HiltViewModel
class HistoriqueViewModel @Inject constructor(
    private val sessionDao: SessionDao
) : ViewModel() {

    /** La liste filtrée seule (historique de l'API, lue par les tests). */
    private val _sessions = MutableLiveData<List<SessionEntity>>()
    val sessions: LiveData<List<SessionEntity>> = _sessions

    private val _etat = MutableLiveData<EtatSessions>()
    val etat: LiveData<EtatSessions> = _etat

    private val _aClotureeExportable = MutableLiveData(false)
    val aClotureeExportable: LiveData<Boolean> = _aClotureeExportable

    private var filtre: String? = null
    private var aEnvoyerSeulement = false
    private var touteSessions: List<SessionEntity>? = null

    init { charger() }

    private fun charger() {
        viewModelScope.launch {
            sessionDao.getAllSessions().collect { liste ->
                touteSessions = liste
                appliquerFiltre()
            }
        }
        viewModelScope.launch {
            sessionDao.getSessionsByStatut("CLOTUREE").collect { sessions ->
                _aClotureeExportable.value = sessions.isNotEmpty()
            }
        }
    }

    /** [type] `null` = tous les types. */
    fun filtrer(type: String?) {
        filtre = type
        appliquerFiltre()
    }

    /** Ne garder que les sessions qui attendent un envoi à Nirgescom. */
    fun filtrerAEnvoyer(actif: Boolean) {
        aEnvoyerSeulement = actif
        appliquerFiltre()
    }

    private fun appliquerFiltre() {
        val toutes = touteSessions ?: return
        val filtrees = PresentationSessions.filtrer(toutes, filtre, aEnvoyerSeulement)
        _sessions.value = filtrees
        _etat.value = EtatSessions(
            sessions = filtrees,
            filtreType = filtre,
            aEnvoyerSeulement = aEnvoyerSeulement,
            typesFiltrables = PresentationSessions.typesFiltrables(toutes),
            nbTotal = toutes.size,
            nbAEnvoyer = toutes.count(PresentationSessions::estAEnvoyer),
        )
    }
}
