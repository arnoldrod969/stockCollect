package com.jdcosmetics.stockcollect.ui.detail

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.LigneCollecteDao
import com.jdcosmetics.stockcollect.data.db.dao.SessionDao
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatEtat
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import com.jdcosmetics.stockcollect.domain.service.SyncService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Ce que l'écran a à afficher au sujet de l'envoi vers Nirgescom. */
sealed class SyncUiState {
    object Idle : SyncUiState()
    object Loading : SyncUiState()
    data class Succes(val message: String) : SyncUiState()
    data class Echec(val message: String) : SyncUiState()
}

@HiltViewModel
class DetailSessionViewModel @Inject constructor(
    private val sessionDao: SessionDao,
    private val ligneDao: LigneCollecteDao,
    private val syncService: SyncService,
    private val client: NirgescomClient
) : ViewModel() {

    private val _session = MutableLiveData<SessionEntity?>()
    val session: LiveData<SessionEntity?> = _session

    private val _lignes = MutableLiveData<List<LigneCollecteEntity>>(emptyList())
    val lignes: LiveData<List<LigneCollecteEntity>> = _lignes

    /** Les lignes du document Odoo d'un inventaire partagé (TASK-34.4), lues la dernière fois. */
    private val _lignesOdoo = MutableLiveData<List<LigneOdooEntity>>(emptyList())
    val lignesOdoo: LiveData<List<LigneOdooEntity>> = _lignesOdoo

    /**
     * Vrai quand la lecture est revenue sans session (supprimée, identifiant périmé) : distingue
     * « introuvable » de « pas encore lue », que [session] à `null` ne sait pas dire.
     */
    private val _sessionIntrouvable = MutableLiveData(false)
    val sessionIntrouvable: LiveData<Boolean> = _sessionIntrouvable

    private val _syncState = MutableLiveData<SyncUiState>(SyncUiState.Idle)
    val syncState: LiveData<SyncUiState> = _syncState

    private var idSession: Long = -1L

    /**
     * Collecteur du Flow des lignes. Le ViewModel survit à la recréation de la vue, et chaque
     * `onViewCreated` rappelle [charger] : sans annulation, les collecteurs s'empilaient et
     * republiaient tous la même liste (TASK-13, même correctif que `SaisieViewModel.lignesJob`).
     */
    private var lignesJob: Job? = null

    fun charger(idSession: Long) {
        this.idSession = idSession
        lignesJob?.cancel()
        lignesJob = viewModelScope.launch {
            publierSession(sessionDao.getById(idSession))
            launch { syncService.observerLignesOdoo(idSession).collect { _lignesOdoo.value = it } }
            ligneDao.getLignesBySession(idSession).collect { liste ->
                _lignes.value = liste
            }
        }
    }

    /**
     * Relit la session seule — le Flow des lignes tourne déjà, inutile de le relancer. Publique :
     * l'écran l'appelle après un export CSV, qui fait passer la session en « Exportée ».
     */
    fun rafraichirSession() {
        viewModelScope.launch { publierSession(sessionDao.getById(idSession)) }
    }

    private fun publierSession(session: SessionEntity?) {
        _session.value = session
        _sessionIntrouvable.value = session == null
    }

    fun synchroniser() {
        // Double appui pendant l'envoi : un seul envoi part (le second serait de toute façon
        // ignoré par l'API, mais compterait une tentative de plus).
        if (_syncState.value is SyncUiState.Loading) return
        _syncState.value = SyncUiState.Loading
        viewModelScope.launch {
            val resultat = syncService.synchroniser(idSession)
            _syncState.value = when (resultat) {
                is ResultatSync.Ok -> SyncUiState.Succes(
                    messageSucces(resultat, Catalogue.label(_session.value?.catalogue ?: Catalogue.NIRGESCOM))
                )
                is ResultatSync.Refuse -> SyncUiState.Echec(resultat.message)
                is ResultatSync.Reessayable -> SyncUiState.Echec(resultat.message)
                is ResultatSync.Impossible -> SyncUiState.Echec(resultat.message)
            }
            rafraichirSession()
        }
    }

    /**
     * Un renvoi après coupure réseau n'insère rien de neuf et c'est **normal** (contrat §4.2) :
     * le dire évite qu'un « 0 ligne insérée » ne passe pour un échec.
     */
    private fun messageSucces(resultat: ResultatSync.Ok, systeme: String): String = when {
        resultat.inserees < 0 -> "Session envoyée à $systeme."
        resultat.ignorees > 0 && resultat.inserees == 0 ->
            "$systeme avait déjà reçu cette session : ${lignes(resultat.ignorees)} y " +
                "${if (resultat.ignorees > 1) "sont" else "est"} déjà. Rien à refaire."
        resultat.ignorees > 0 ->
            "Session envoyée à $systeme : ${lignes(resultat.inserees)} de plus, " +
                "${resultat.ignorees} y étaient déjà."
        else -> "Session envoyée à $systeme : ${lignes(resultat.inserees)} en tout."
    }

    /** L'accord au singulier compte : une session d'une seule ligne n'est pas un cas rare ici. */
    private fun lignes(nb: Int) = "$nb ligne${if (nb > 1) "s" else ""}"

    /** Interroge le serveur de la session (Nirgescom ou Odoo) sur le sort des lignes déjà envoyées (contrat §4.3). */
    fun consulterEtat() {
        if (_syncState.value is SyncUiState.Loading) return
        val uuid = _session.value?.uuidSession
        if (uuid.isNullOrBlank()) {
            _syncState.value = SyncUiState.Echec(
                "Cette session n'a pas encore été envoyée. Touchez « Envoyer » d'abord."
            )
            return
        }
        val systeme = Catalogue.label(_session.value?.catalogue ?: Catalogue.NIRGESCOM)
        val odoo = _session.value?.catalogue == Catalogue.ODOO
        _syncState.value = SyncUiState.Loading
        viewModelScope.launch {
            _syncState.value = when (val r = client.consulterDocument(uuid)) {
                is ResultatEtat.Ok -> {
                    val e = r.etat
                    val base = "Chez $systeme : ${e.traite} lignes traitées, ${e.enAttente} en " +
                        "attente, ${e.erreur} en erreur (sur ${e.total})."
                    if (e.erreurs.isEmpty()) SyncUiState.Succes(base)
                    // Des lignes en erreur ne sont pas un échec d'envoi : la session est bien
                    // arrivée, c'est le serveur qui bute sur des produits. D'où le rouge, mais pas
                    // de changement de statut_sync.
                    else SyncUiState.Echec(
                        "$base\n\nCes lignes sont à corriger dans $systeme :\n" +
                            e.erreurs.joinToString("\n")
                    )
                }
                is ResultatEtat.Inconnue ->
                    SyncUiState.Echec(
                        "$systeme n'a aucune ligne pour cette session. Renvoyez-la."
                    )
                is ResultatEtat.CleRefusee -> SyncUiState.Echec(
                    if (odoo) {
                        "Votre connexion Odoo a expiré. Reconnectez-vous avec votre compte Odoo, " +
                            "puis réessayez.\n\n${r.detail}"
                    } else {
                        "Clé d'API refusée par Nirgescom. Vérifiez la clé dans Paramètres ; si elle " +
                            "est correcte, appelez le service informatique.\n\n${r.detail}"
                    }
                )
                is ResultatEtat.NonAutorisee -> SyncUiState.Echec(
                    "$systeme a rangé cette session sous un autre dépôt que celui de la clé " +
                        "d'API réglée sur la tablette : elle n'est pas consultable avec cette " +
                        "clé. Appelez le service informatique si c'est inattendu.\n\n${r.detail}"
                )
                is ResultatEtat.IdentifiantInvalide -> SyncUiState.Echec(
                    "$systeme ne reconnaît pas l'identifiant de cette session. Prévenez le " +
                        "service informatique.\n\n${r.detail}"
                )
                is ResultatEtat.ConfigurationServeur -> SyncUiState.Echec(
                    "Le serveur $systeme est mal configuré (${if (odoo) "réglages" else "clé d'API ou base de données"} côté " +
                        "serveur). Ni le WiFi ni la tablette ne sont en cause : prévenez le " +
                        "service informatique.\n\n${r.detail}"
                )
                is ResultatEtat.Indisponible -> SyncUiState.Echec(
                    "$systeme ne répond pas pour le moment. Réessayez dans quelques minutes." +
                        "\n\n${r.detail}"
                )
                is ResultatEtat.Injoignable ->
                    SyncUiState.Echec(
                        "Serveur injoignable. Vérifiez que la tablette est sur le WiFi de " +
                            "l'entrepôt, puis réessayez.\n\n${r.detail}"
                    )
                is ResultatEtat.ReponseInattendue ->
                    SyncUiState.Echec(
                        "Réponse inattendue du serveur. Réessayez ; si cela se reproduit, " +
                            "prévenez le service informatique.\n\nCode ${r.code}. ${r.detail}"
                    )
            }
        }
    }

    fun resetSyncState() { _syncState.value = SyncUiState.Idle }
}
