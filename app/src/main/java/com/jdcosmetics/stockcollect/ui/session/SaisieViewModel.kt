package com.jdcosmetics.stockcollect.ui.session

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.repository.SessionRepository
import com.jdcosmetics.stockcollect.domain.service.InfoStock
import com.jdcosmetics.stockcollect.domain.service.NumeroDocument
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class SaisieUiState {
    object Idle : SaisieUiState()
    object Loading : SaisieUiState()
    data class SessionCreee(val idSession: Long) : SaisieUiState()
    object SessionCloturee : SaisieUiState()

    /**
     * Un brouillon existe, mais d'un autre type que celui demandé. Reprendre en silence
     * ferait compter un inventaire sous un mouvement de stock : c'est à l'utilisateur de trancher.
     */
    data class BrouillonAutreType(
        val idSession: Long,
        val typeBrouillon: String,
        val typeDemande: String
    ) : SaisieUiState()

    /**
     * Une pré-commande est déjà en cours alors qu'on en démarre une nouvelle. Contrairement à un
     * inventaire, elle ne se reprend pas en silence : elle appartient à un client, et y ajouter
     * les articles d'un autre client mêlerait deux commandes sous un seul numéro.
     */
    data class BrouillonCommandeEnCours(
        val idSession: Long,
        val nomClient: String?,
        val numDocument: String?
    ) : SaisieUiState()

    data class Erreur(val message: String) : SaisieUiState()
}

@HiltViewModel
class SaisieViewModel @Inject constructor(
    private val repository: SessionRepository,
    private val parametres: ParametresSync,
    private val stockService: StockNirgescomService
) : ViewModel() {

    /** Le dépôt réglé, tel qu'il sera inscrit dans la session. Vide si rien n'est configuré. */
    val magasinConfigure: String
        get() = parametres.magasinLibelle

    private val _uiState = MutableLiveData<SaisieUiState>(SaisieUiState.Idle)
    val uiState: LiveData<SaisieUiState> = _uiState

    private val _sessionCourante = MutableLiveData<SessionEntity?>()
    val sessionCourante: LiveData<SessionEntity?> = _sessionCourante

    private var _idSessionCourante: Long = -1L

    private var _lignes = MutableLiveData<List<LigneCollecteEntity>>(emptyList())
    val lignes: LiveData<List<LigneCollecteEntity>> = _lignes

    /** Collecteur du Flow des lignes. Annulé avant toute relance — voir observerLignes. */
    private var lignesJob: Job? = null

    /**
     * Stock Nirgescom des articles de la session en cours, déjà mis en texte, par code produit
     * (TASK-20). Lu dans la copie locale seulement : jamais de réseau pendant la collecte.
     */
    private val _stockLignes = MutableLiveData<Map<String, String>>(emptyMap())
    val stockLignes: LiveData<Map<String, String>> = _stockLignes

    /** Articles dont [stockLignes] a été calculé : une quantité qui bouge ne relit pas le stock. */
    private var codesStockCalcules: Set<String> = emptySet()

    /**
     * Article refusé à l'ajout, avec la raison ; null sinon. État simple, remis à null par
     * [resetAjoutRefuse] une fois affiché : l'ajout part aussi du résultat de scan, qui revient
     * aussitôt sur la saisie — c'est elle qui le montre.
     */
    private val _ajoutRefuse = MutableLiveData<String?>(null)
    val ajoutRefuse: LiveData<String?> = _ajoutRefuse

    fun resetAjoutRefuse() { _ajoutRefuse.value = null }

    /** Libellés de stock des résultats de recherche, remplis avant leur publication. */
    private var stocksRecherche: Map<String, InfoStock> = emptyMap()

    private val _searchResults = MutableLiveData<List<ArticleEntity>>(emptyList())
    val searchResults: LiveData<List<ArticleEntity>> = _searchResults

    /**
     * Le dépôt n'est plus saisi ici : la session hérite du magasin réglé dans les Paramètres, dont
     * elle garde un **instantané** dans `lieu`, sur le même principe que `nom_produit_snap`.
     *
     * Relire le réglage au moment de l'envoi étiquetterait silencieusement la collecte sous le
     * mauvais dépôt si la tablette a été reconfigurée entre-temps. L'instantané fait au contraire
     * échouer l'envoi en 403 — bruyant, donc corrigeable.
     *
     * [nomClient] n'est lu que pour une pré-commande (`COMMANDE`), où il est obligatoire. Une
     * pré-commande exige en plus le dépôt et l'identifiant de tablette : ils entrent dans son
     * `num_document`, que l'API compare à la clé d'API.
     */
    fun creerSession(typeOperation: String, observations: String?, nomClient: String? = null) {
        val lieu = parametres.magasinLibelle.takeIf { it.isNotBlank() }
        val estCommande = typeOperation == TypeOperation.COMMANDE
        _uiState.value = SaisieUiState.Loading
        viewModelScope.launch {
            try {
                // Le brouillon du type demandé d'abord : chercher seulement le plus récent, tous
                // types confondus, laissait un vieux brouillon ENTREE masquer un inventaire en
                // cours — l'utilisateur n'avait alors que le mauvais brouillon à reprendre.
                val brouillonDuType = repository.getLastBrouillonDuType(typeOperation)
                if (brouillonDuType != null) {
                    if (estCommande) {
                        // Une pré-commande appartient à son client : c'est à l'utilisateur de
                        // dire s'il reprend celle en cours ou s'il la termine d'abord.
                        _uiState.value = SaisieUiState.BrouillonCommandeEnCours(
                            idSession = brouillonDuType.idSession,
                            nomClient = brouillonDuType.nomClient,
                            numDocument = brouillonDuType.numDocument
                        )
                    } else {
                        reprendre(brouillonDuType.idSession)
                    }
                    return@launch
                }
                // Un brouillon d'un autre type ne se reprend pas en silence : les observations
                // saisies seraient jetées, et la collecte irait grossir une session
                // que l'utilisateur n'a pas choisie.
                val brouillonAutreType = repository.getLastBrouillon()
                if (brouillonAutreType != null) {
                    _uiState.value = SaisieUiState.BrouillonAutreType(
                        idSession = brouillonAutreType.idSession,
                        typeBrouillon = brouillonAutreType.typeOperation,
                        typeDemande = typeOperation
                    )
                    return@launch
                }
                val id = if (estCommande) {
                    val refus = refusCommande(lieu, nomClient)
                    if (refus != null) {
                        _uiState.value = SaisieUiState.Erreur(refus)
                        return@launch
                    }
                    repository.creerCommande(
                        lieu = lieu,
                        observations = observations,
                        nomClient = nomClient!!.trim(),
                        codeMagasin = parametres.magasinCode,
                        identifiantTablette = parametres.identifiantTablette
                    )
                } else {
                    repository.creerSession(typeOperation, lieu, observations)
                }
                reprendre(id)
            } catch (e: Exception) {
                // Le message d'exception n'est ni français ni actionnable : il passe en détail
                // secondaire, derrière la consigne.
                _uiState.value = SaisieUiState.Erreur(
                    "La session n'a pas pu être créée. Réessayez ; si cela se reproduit, " +
                        "appelez le service informatique." + detailTechnique(e)
                )
            }
        }
    }

    /**
     * Pourquoi une pré-commande ne peut pas être créée, ou `null`. Refuser ici plutôt qu'à l'envoi :
     * le numéro est figé à la création, et une session clôturée ne se corrige plus.
     */
    private fun refusCommande(lieu: String?, nomClient: String?): String? {
        ValidationEnvoi.problemeNomClient(nomClient?.trim())?.let { return it }
        if (lieu == null) {
            return "Aucun dépôt n'est réglé sur la tablette : une pré-commande doit pouvoir être " +
                "envoyée à Nirgescom. Choisissez le dépôt dans Paramètres."
        }
        return NumeroDocument.problemeReglages(parametres.magasinCode, parametres.identifiantTablette)
    }

    /** L'utilisateur a choisi de reprendre le brouillon existant malgré son type différent. */
    fun reprendreBrouillon(idSession: Long) {
        viewModelScope.launch {
            try {
                reprendre(idSession)
            } catch (e: Exception) {
                _uiState.value = SaisieUiState.Erreur(
                    "Ce brouillon n'a pas pu être rouvert. Retrouvez-le dans l'Historique ; " +
                        "si cela se reproduit, appelez le service informatique." + detailTechnique(e)
                )
            }
        }
    }

    /** Même ordre que [chargerSessionExistante], et même garde contre un changement de session. */
    private suspend fun reprendre(idSession: Long) {
        _idSessionCourante = idSession
        observerLignes(idSession)
        chargerSession(idSession)
        if (idSession == _idSessionCourante) _uiState.value = SaisieUiState.SessionCreee(idSession)
    }

    /**
     * `observerLignes` part **avant** la lecture de la session, pas après : placé derrière une
     * suspension, deux appels rapprochés relançaient le collecteur dans l'ordre où leurs lectures
     * revenaient, et le premier pouvait l'emporter — liste de A affichée sous la session B.
     */
    fun chargerSessionExistante(idSession: Long) {
        _idSessionCourante = idSession
        observerLignes(idSession)
        viewModelScope.launch {
            chargerSession(idSession)
        }
    }

    /** Une lecture revenue après un changement de session ne doit pas écraser la courante. */
    private suspend fun chargerSession(id: Long) {
        val session = repository.getById(id)
        if (id == _idSessionCourante) _sessionCourante.value = session
    }

    /**
     * Le Flow Room ne se termine jamais : sans annulation, chaque appel empilerait un collecteur
     * de plus. Ce ViewModel étant partagé par activityViewModels() sur quatre écrans, les
     * collecteurs survivaient jusqu'à la destruction de l'Activity, à republier la même liste.
     */
    private fun observerLignes(idSession: Long) {
        lignesJob?.cancel()
        lignesJob = viewModelScope.launch {
            codesStockCalcules = emptySet()
            repository.getLignes(idSession).collect { liste ->
                _lignes.value = liste
                rafraichirStockLignes(liste)
            }
        }
    }

    /**
     * Relu seulement quand l'ensemble des articles change (ajout, suppression, autre session),
     * pas à chaque « + » : la copie locale ne bouge pas pendant la collecte.
     */
    private suspend fun rafraichirStockLignes(lignes: List<LigneCollecteEntity>) {
        val codes = lignes.map { it.codeProduit }.toSet()
        if (codes == codesStockCalcules) return
        codesStockCalcules = codes
        // infos() omet les articles sans ligne de stock : ils sont inconnus, pas absents de l'écran.
        val infos = stockService.infos(codes)
        // Un appel plus récent (autre session, rafraîchissement) a pu passer pendant la lecture :
        // publier ce résultat-ci effacerait le sien, et la garde ci-dessus bloquerait la suite.
        if (codes != codesStockCalcules) return
        _stockLignes.value = codes.associateWith { StockNirgescom.libelle(infos[it] ?: InfoStock.Inconnu) }
    }

    /** À rappeler au retour sur la saisie : le stock a pu être mis à jour entre-temps. */
    fun rafraichirStock() {
        codesStockCalcules = emptySet()
        viewModelScope.launch { rafraichirStockLignes(_lignes.value.orEmpty()) }
    }

    /** Libellé de stock d'un résultat de recherche (« Stock inconnu » faute de copie). */
    fun libelleStockRecherche(codeProduit: String): String =
        StockNirgescom.libelle(stocksRecherche[codeProduit] ?: InfoStock.Inconnu)

    fun ajouterLigne(article: ArticleEntity, codeBarreScanne: String?, quantite: Double) {
        val idSession = _idSessionCourante
        if (idSession < 0) return
        // Pré-commande : un prix que l'API refuserait est arrêté ici, pas à l'envoi — la clôture
        // est irréversible, et la commande resterait alors bloquée sur la tablette alors que le
        // client est déjà reparti avec son numéro. Seulement pour un article nouveau dans la
        // commande : au cumul, c'est le prix déjà figé (et déjà accepté) qui compte.
        val commande = _sessionCourante.value?.typeOperation == TypeOperation.COMMANDE
        val dejaPresent = _lignes.value.orEmpty().any { it.codeProduit == article.codeProduit }
        if (commande && !dejaPresent) {
            ValidationEnvoi.problemePrix(article.prix)?.let { probleme ->
                _ajoutRefuse.value = "« ${article.nomProduit} » (${article.codeProduit}) ne peut " +
                    "pas entrer dans une pré-commande : son prix $probleme. Le prix se corrige " +
                    "dans Nirgescom, puis mettez à jour le catalogue de la tablette."
                return
            }
        }
        viewModelScope.launch {
            repository.ajouterLigne(idSession, article, codeBarreScanne, quantite)
            chargerSession(idSession)
        }
    }

    fun mettreAJourQuantite(ligne: LigneCollecteEntity, nouvelleQuantite: Double) {
        viewModelScope.launch {
            repository.mettreAJourQuantite(ligne, nouvelleQuantite)
        }
    }

    fun supprimerLigne(ligne: LigneCollecteEntity) {
        viewModelScope.launch {
            repository.supprimerLigne(ligne)
            chargerSession(_idSessionCourante)
        }
    }

    fun rechercherArticles(query: String) {
        if (query.length < 2) {
            _searchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            val articles = repository.searchArticles(query)
            stocksRecherche = stockService.infos(articles.map { it.codeProduit })
            _searchResults.value = articles
        }
    }

    fun cloturer() {
        val id = _idSessionCourante
        if (id < 0) return
        viewModelScope.launch {
            // Dernier contrôle avant l'irréversible : une pré-commande qui ne pourrait pas partir
            // (prix figé hors bornes, client ou numéro invalide) reste en brouillon, corrigeable.
            val session = repository.getById(id)
            if (session?.typeOperation == TypeOperation.COMMANDE) {
                val problemes = ValidationEnvoi.verifier(
                    magasin = session.lieu.orEmpty(),
                    utilisateur = null,
                    lignes = repository.getLignesSync(id),
                    typeOperation = TypeOperation.COMMANDE,
                    numDocument = session.numDocument,
                    nomClient = session.nomClient
                )
                if (problemes.isNotEmpty()) {
                    _uiState.value = SaisieUiState.Erreur(
                        "Cette pré-commande ne pourrait pas être envoyée à Nirgescom, elle reste " +
                            "en brouillon :\n\n" + problemes.joinToString("\n") { "• $it" } +
                            "\n\nRetirez l'article en cause, ou faites corriger son prix dans " +
                            "Nirgescom puis mettez à jour le catalogue."
                    )
                    return@launch
                }
            }
            val success = repository.cloturer(id)
            if (success) {
                _uiState.value = SaisieUiState.SessionCloturee
            } else {
                // Le UPDATE gardé ne matche que BROUILLON : un échec veut dire que la session
                // était déjà clôturée, pas qu'il y a eu une panne.
                _uiState.value = SaisieUiState.Erreur(
                    "Cette session est déjà clôturée. Retrouvez-la dans l'Historique pour " +
                        "l'exporter ou l'envoyer à Nirgescom."
                )
            }
        }
    }

    fun getIdSessionCourante(): Long = _idSessionCourante

    /** Le message d'origine, sur une ligne à part, pour que la consigne reste lisible en premier. */
    private fun detailTechnique(e: Exception): String =
        e.message?.takeIf { it.isNotBlank() }?.let { "\n\n$it" }.orEmpty()

    fun resetState() { _uiState.value = SaisieUiState.Idle }
}
