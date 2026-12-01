package com.jdcosmetics.stockcollect.ui.accueil

import kotlinx.coroutines.flow.combine
import com.jdcosmetics.stockcollect.data.db.dao.ArticleOdooDao
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.db.dao.LigneCollecteDao
import com.jdcosmetics.stockcollect.data.db.dao.SessionDao
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import com.jdcosmetics.stockcollect.domain.service.SyncService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Le brouillon le plus récent, avec ses compteurs. */
data class SessionEnCours(val session: SessionEntity, val nbArticles: Int, val unites: Double)

/** Où en est une session pendant « Tout envoyer ». */
sealed class EtatEnvoiSession {
    object EnAttente : EtatEnvoiSession()
    object EnCours : EtatEnvoiSession()
    object Envoyee : EtatEnvoiSession()

    /** [message] dit pourquoi, tel que `SyncService` l'a formulé ; montré sous la session. */
    data class Echec(val message: String) : EtatEnvoiSession()
}

/**
 * « Tout envoyer » en cours ou terminé. [etats] garde le sort de chaque session tentée jusqu'au
 * prochain envoi : une session refusée reste à envoyer, avec son motif sous elle.
 */
data class EnvoiGroupe(
    val enCours: Boolean,
    val total: Int,
    val faits: Int,
    val etats: Map<Long, EtatEnvoiSession>,
)

/**
 * Tout ce que l'Accueil affiche.
 *
 * @property charge vrai après la première lecture (avant : rien n'est affirmé, ni « catalogue vide »
 *   ni « aucune session en cours »).
 * @property nbArticlesCatalogue `null` tant que non lu.
 */
data class EtatAccueil(
    val charge: Boolean = false,
    val magasinLibelle: String = "",
    /** Le compte Odoo connecté, `""` hors mode Odoo (TASK-33.2). */
    val utilisateur: String = "",
    /**
     * Mode Odoo (TASK-33.3) : ni recettes, ni consultation d'article (catalogue et stock
     * Nirgescom), et « Odoo » à la place de « Nirgescom » dans les libellés.
     */
    val modeOdoo: Boolean = false,
    val envoiConfigure: Boolean = false,
    /**
     * Adresse et clé d'API réglées : les consultations en ligne (recettes des caisses) sont
     * possibles, même sans dépôt réglé — à la différence de [envoiConfigure].
     */
    val consultationConfiguree: Boolean = false,
    val sessionEnCours: SessionEnCours? = null,
    val aEnvoyer: List<SessionEntity> = emptyList(),
    val nbArticlesCatalogue: Int? = null,
    val dernierImport: String? = null,
    val envoi: EnvoiGroupe? = null,
)

/**
 * Accueil Compose (TASK-25), successeur de l'ancien `HomeViewModel`. Les sessions à envoyer viennent d'un `Flow` Room, collecté ici et republié en
 * `StateFlow` (jamais exposé tel quel) ; le reste est relu par [rafraichir] à chaque retour sur
 * l'écran.
 */
@HiltViewModel
class AccueilViewModel @Inject constructor(
    private val sessionDao: SessionDao,
    private val ligneDao: LigneCollecteDao,
    private val articleDao: ArticleDao,
    private val articleOdooDao: ArticleOdooDao,
    private val parametres: ParametresSync,
    private val syncService: SyncService,
) : ViewModel() {

    private val _etat = MutableStateFlow(EtatAccueil())
    val etat: StateFlow<EtatAccueil> = _etat.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    /** Bilan d'un « Tout envoyer », pour la Snackbar ; [messageAffiche] une fois montré. */
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            // Clôturées non envoyées, plus les inventaires Odoo partagés ouverts (TASK-34.2) qui ont
            // des comptages pas encore transmis.
            combine(
                sessionDao.observerSessionsNonEnvoyees(),
                sessionDao.observerInventairesPartagesOuverts(),
                ligneDao.observerSessionsAvecComptagesNonEnvoyes(),
            ) { cloturees, partages, nonEnvoyes ->
                ResumeAccueil.sessionsAEnvoyer(partages + cloturees, nonEnvoyes.toSet())
            }.collect { aEnvoyer ->
                _etat.update { it.copy(aEnvoyer = aEnvoyer) }
            }
        }
        // Relu aussi quand la porte de connexion Odoo se ferme (TASK-33.2) : l'emplacement et
        // son catalogue arrivent sans que l'Accueil quitte le premier plan. Le premier état
        // reçu fait la lecture initiale.
        viewModelScope.launch {
            parametres.etapeConnexion.collect { rafraichir() }
        }
    }

    /**
     * Relit réglages, brouillon et catalogue. Appelé à chaque `ON_RESUME` : le ViewModel survit à
     * l'aller-retour vers un autre écran, et sans cela le brouillon qu'on vient de créer ou le
     * catalogue qu'on vient d'importer n'apparaîtraient pas.
     */
    fun rafraichir() {
        _etat.update {
            it.copy(
                magasinLibelle = parametres.magasinLibelle,
                utilisateur = if (parametres.modeOdoo) parametres.utilisateurOdooNom else "",
                modeOdoo = parametres.modeOdoo,
                envoiConfigure = parametres.estConfigure,
                consultationConfiguree = !parametres.modeOdoo &&
                    parametres.urlApi.isNotBlank() && parametres.cleApi.isNotBlank(),
            )
        }
        viewModelScope.launch {
            val brouillon = sessionDao.getLastBrouillon()
            val enCours = brouillon?.let {
                SessionEnCours(
                    session = it,
                    nbArticles = ligneDao.countBySession(it.idSession),
                    unites = ligneDao.sommeQuantitesSession(it.idSession),
                )
            }
            // Le catalogue qu'utilisera une nouvelle session : celui du serveur réglé (TASK-32).
            val odoo = parametres.systemeServeur == Catalogue.ODOO
            val nbArticles = if (odoo) articleOdooDao.count() else articleDao.count()
            val dernierImport = if (odoo) articleOdooDao.derniereDateImport() else articleDao.getLastImportDate()
            _etat.update {
                it.copy(
                    charge = true,
                    sessionEnCours = enCours,
                    nbArticlesCatalogue = nbArticles,
                    dernierImport = dernierImport,
                )
            }
        }
    }

    /**
     * Envoie une à une, par `SyncService` (qui applique toutes les règles du contrat : `201`
     * toujours un succès, `500` non réessayable…), les sessions à envoyer affichées. S'arrête au
     * premier « injoignable » ([ResumeAccueil.continuerApres]).
     */
    fun toutEnvoyer() {
        val courant = _etat.value
        if (courant.envoi?.enCours == true || !parametres.estConfigure) return
        val ids = courant.aEnvoyer.map { it.idSession }
        if (ids.isEmpty()) return
        _etat.update {
            it.copy(envoi = EnvoiGroupe(true, ids.size, 0, ids.associateWith { EtatEnvoiSession.EnAttente }))
        }
        viewModelScope.launch {
            val resultats = mutableListOf<ResultatSync>()
            for (id in ids) {
                majEnvoi(id, EtatEnvoiSession.EnCours, faits = resultats.size)
                val resultat = syncService.synchroniser(id)
                resultats += resultat
                majEnvoi(
                    id,
                    if (resultat is ResultatSync.Ok) EtatEnvoiSession.Envoyee
                    else EtatEnvoiSession.Echec(ResumeAccueil.messageDe(resultat, Catalogue.label(parametres.systemeServeur))),
                    faits = resultats.size,
                )
                if (!ResumeAccueil.continuerApres(resultat)) break
            }
            val nonTentees = ids.size - resultats.size
            _etat.update { e ->
                e.envoi?.let { envoi ->
                    // Les non tentées repassent « en attente » sans indicateur : rien n'a été fait.
                    val etats = envoi.etats.filterValues { it !is EtatEnvoiSession.EnAttente }
                    e.copy(envoi = envoi.copy(enCours = false, etats = etats))
                } ?: e
            }
            _message.value = ResumeAccueil.bilanEnvoi(resultats, nonTentees, Catalogue.label(parametres.systemeServeur))
        }
    }

    private fun majEnvoi(id: Long, etatSession: EtatEnvoiSession, faits: Int) {
        _etat.update { e ->
            val envoi = e.envoi ?: return@update e
            e.copy(envoi = envoi.copy(faits = faits, etats = envoi.etats + (id to etatSession)))
        }
    }

    fun messageAffiche() {
        _message.value = null
    }
}
