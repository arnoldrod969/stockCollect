package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.domain.service.OuvertureInventaire
import com.jdcosmetics.stockcollect.data.remote.InventaireDistant
import com.jdcosmetics.stockcollect.data.remote.ConsultationEmplacement
import com.jdcosmetics.stockcollect.data.remote.DocumentOdooOuvert
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.prefs.PreferencesSaisie
import com.jdcosmetics.stockcollect.data.repository.SessionRepository
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.domain.ArticleSaisie
import com.jdcosmetics.stockcollect.domain.service.BarcodeScanService
import com.jdcosmetics.stockcollect.domain.versSaisie
import com.jdcosmetics.stockcollect.domain.service.InfoStock
import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.domain.service.ListeInventaire
import com.jdcosmetics.stockcollect.domain.service.LignesOdoo
import com.jdcosmetics.stockcollect.data.remote.PreparationDocument
import com.jdcosmetics.stockcollect.domain.service.ResteACompter
import com.jdcosmetics.stockcollect.domain.service.ResultatEtatOdoo
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import com.jdcosmetics.stockcollect.domain.service.SyncService
import com.jdcosmetics.stockcollect.domain.service.ResolutionResult
import com.jdcosmetics.stockcollect.domain.service.NumeroDocument
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import com.jdcosmetics.stockcollect.util.FormatUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

sealed class SaisieUiState {
    object Idle : SaisieUiState()
    object Loading : SaisieUiState()
    data class SessionCreee(val idSession: Long) : SaisieUiState()
    object SessionCloturee : SaisieUiState()

    /** Le brouillon vient d'être abandonné (TASK-31) : l'écran revient à l'Accueil. */
    object SessionAbandonnee : SaisieUiState()

    /** L'abandon n'a pas eu lieu : la session n'était plus un brouillon. */
    data class AbandonImpossible(val message: String) : SaisieUiState()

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
     * Un inventaire Odoo est en cours dans l'autre mode (partiel / complet, TASK-33.4). Le
     * reprendre en silence l'enverrait dans un mode que l'utilisateur n'a pas choisi — un complet
     * remet à 0 tout ce qui n'est pas compté.
     */
    data class BrouillonAutreMode(
        val idSession: Long,
        val modeBrouillon: String,
        val modeDemande: String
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

/**
 * Retour d'un scan ou d'un ajout sur l'écran de saisie (TASK-25), à rendre **une fois** : bip,
 * vibration, ligne mise en évidence, Snackbar. File d'attente plutôt qu'état unique : deux scans
 * de douchette dans la même image ne doivent pas en perdre un. Chaque retour a un [jeton] unique,
 * que l'écran rend par [SaisieViewModel.retourTraite] une fois affiché.
 */
sealed class RetourSaisie {
    abstract val jeton: Long

    /** Article compté ou ajouté : [annulation] défait exactement cet ajout. */
    data class Ajoute(
        override val jeton: Long,
        val nomProduit: String,
        val annulation: AnnulationAjout,
    ) : RetourSaisie()

    /** Pré-commande : article reconnu, la feuille de quantité s'ouvre ([SaisieViewModel.articleAQuantifier]). */
    data class Reconnu(override val jeton: Long) : RetourSaisie()

    /** Code-barres absent du catalogue et des codes secondaires. */
    data class Inconnu(override val jeton: Long, val codeBarre: String) : RetourSaisie()

    /** Article refusé ([SaisieViewModel.ajoutRefuse] porte la raison). */
    data class Refuse(override val jeton: Long) : RetourSaisie()
}

/**
 * Article de pré-commande en attente de sa quantité (feuille « Ajouter à la commande »). Le prix
 * montré est celui qui sera **figé** : celui de la ligne si l'article est déjà dans la commande
 * (un cumul garde le prix déjà figé), sinon le prix rayon actuel.
 */
data class ArticleAQuantifier(
    val article: ArticleSaisie,
    val codeBarre: String?,
    val prixFige: Double?,
    val quantiteDejaCommandee: Double?,
    val libelleStock: String,
)

/**
 * Article Odoo suivi par lot en attente de son lot et de sa quantité (feuille « Lot », TASK-32).
 * [lots] : les lots en stock au dernier import, proposés ; un autre reste saisissable.
 * [lotPropose] : le dernier lot compté pour cet article dans la session, présélectionné.
 */
/** Le stock du catalogue Odoo des articles de la session (TASK-34.6). */
data class StockCatalogueOdoo(
    val parId: Map<Long, Double> = emptyMap(),
    /** Le catalogue a été lu pour l'emplacement de la session. */
    val deLEmplacement: Boolean = false,
    val luLe: String? = null,
)

data class ArticleALot(
    val article: ArticleSaisie,
    val codeBarre: String?,
    val lots: List<String>,
    val lotPropose: String?,
    /** D'où viennent les lots proposés : « Lots en stock dans …, selon Odoo, lus le … » (TASK-33.4). */
    val provenance: String? = null,
)

/**
 * Filtre « En stock ici » de la recherche Odoo (TASK-33.4). Absent (`null`) quand il n'a pas de
 * sens : session Nirgescom, ou catalogue Odoo sans stock connu.
 *
 * @property masques articles correspondant à la saisie mais écartés (sans stock ici), à dire
 *   pour qu'un article à stock nul reste trouvable.
 */
data class FiltreEnStock(val actif: Boolean, val masques: Int = 0)

/**
 * Envoi ou relecture d'un inventaire Odoo partagé depuis la saisie (TASK-34.2). [Clos] : le
 * document a été validé ou annulé dans Odoo, la session vient de passer en lecture seule.
 */
sealed class EnvoiPartage {
    object EnCours : EnvoiPartage()
    data class Reussi(val message: String) : EnvoiPartage()
    data class Echec(val message: String) : EnvoiPartage()
    data class Clos(val message: String) : EnvoiPartage()
}

/**
 * Ce que Nouvelle session sait de l'inventaire Odoo de l'emplacement (TASK-34.3), lu auprès
 * d'odoo-api à l'ouverture de l'écran. [SansObjet] en mode Nirgescom.
 */
sealed class EtatOuverture {
    object SansObjet : EtatOuverture()
    object Recherche : EtatOuverture()

    /**
     * Aucun inventaire StockCollect en cours. Sans [documents], partiel ou complet se choisissent
     * ([autres] : documents IT signalés, serveur d'avant TASK-35). Avec [documents] (TASK-35), un
     * inventaire est ouvert dans Odoo sur l'emplacement : on ne peut que le rejoindre.
     */
    data class Libre(
        val autres: String? = null,
        val documents: List<DocumentOdooOuvert> = emptyList(),
    ) : EtatOuverture()

    /** Un inventaire est en cours : la seule option est de le rejoindre, dans son mode. */
    data class EnCours(val inventaire: InventaireDistant, val autres: String? = null) : EtatOuverture()

    /** Pas de réponse lisible (réseau, droits…) : pas de création, l'écran dit pourquoi. */
    data class Impossible(val message: String) : EtatOuverture()
}

@HiltViewModel
class SaisieViewModel @Inject constructor(
    private val repository: SessionRepository,
    private val parametres: ParametresSync,
    private val stockService: StockNirgescomService,
    private val scanService: BarcodeScanService,
    private val preferencesSaisie: PreferencesSaisie,
    private val syncService: SyncService,
) : ViewModel() {

    /** Envoi ou relecture en cours ou terminé (inventaire partagé) ; null sinon. */
    private val _envoiPartage = MutableLiveData<EnvoiPartage?>(null)
    val envoiPartage: LiveData<EnvoiPartage?> = _envoiPartage

    fun envoiPartageTraite() {
        if (_envoiPartage.value !is EnvoiPartage.EnCours) _envoiPartage.value = null
    }

    /** Message d'un geste refusé sur une ligne (retrait d'un article déjà envoyé) ; null sinon. */
    private val _refusLigne = MutableLiveData<String?>(null)
    val refusLigne: LiveData<String?> = _refusLigne

    fun refusLigneTraite() { _refusLigne.value = null }

    /** Le dépôt réglé, tel qu'il sera inscrit dans la session. Vide si rien n'est configuré. */
    val magasinConfigure: String
        get() = parametres.magasinLibelle

    /** La session ouverte se compte sur le catalogue Odoo (sinon, celui du serveur réglé). */
    val sessionOdoo: Boolean
        get() = (_sessionCourante.value?.catalogue ?: parametres.systemeServeur) == Catalogue.ODOO

    /** Mode Odoo (TASK-33.3) : pas de pré-commande, l'emplacement au lieu du dépôt. */
    val modeOdoo: Boolean
        get() = parametres.modeOdoo

    private val _uiState = MutableLiveData<SaisieUiState>(SaisieUiState.Idle)
    val uiState: LiveData<SaisieUiState> = _uiState

    private val _ouverture = MutableLiveData<EtatOuverture>(EtatOuverture.SansObjet)
    val ouverture: LiveData<EtatOuverture> = _ouverture
    private var consultationJob: Job? = null

    /**
     * Relit l'inventaire en cours sur l'emplacement (TASK-34.3) : à l'ouverture de Nouvelle
     * session, à chaque retour au premier plan et sur « Réessayer ». Ce qui était déjà lu reste
     * affiché pendant la relecture, pour ne pas faire clignoter les cartes.
     */
    fun consulterEmplacement() {
        if (!parametres.modeOdoo) {
            _ouverture.value = EtatOuverture.SansObjet
            return
        }
        consultationJob?.cancel()
        val actuel = _ouverture.value
        if (actuel !is EtatOuverture.Libre && actuel !is EtatOuverture.EnCours) {
            _ouverture.value = EtatOuverture.Recherche
        }
        consultationJob = viewModelScope.launch {
            _ouverture.value = when (val c = syncService.consulterEmplacement()) {
                is ConsultationEmplacement.Libre ->
                    if (OuvertureInventaire.doitRejoindre(c.autres)) {
                        EtatOuverture.Libre(documents = c.autres)
                    } else {
                        EtatOuverture.Libre(OuvertureInventaire.messageAutresDocuments(c.autres))
                    }
                is ConsultationEmplacement.EnCours ->
                    EtatOuverture.EnCours(c.inventaire, OuvertureInventaire.messageAutresDocuments(c.autres))
                is ConsultationEmplacement.Echec ->
                    EtatOuverture.Impossible(OuvertureInventaire.messageRefus(c.resultat))
            }
        }
    }

    private val _sessionCourante = MutableLiveData<SessionEntity?>()
    val sessionCourante: LiveData<SessionEntity?> = _sessionCourante

    private var _idSessionCourante: Long = -1L

    private var _lignes = MutableLiveData<List<LigneCollecteEntity>>(emptyList())
    val lignes: LiveData<List<LigneCollecteEntity>> = _lignes

    /**
     * Les lignes du document Odoo de la session partagée (TASK-34.4), telles que lues au dernier
     * envoi, « Rafraîchir » ou choix sur un conflit ; vide avant, et pour toute autre session.
     */
    private val _lignesOdoo = MutableLiveData<List<LigneOdooEntity>>(emptyList())
    val lignesOdoo: LiveData<List<LigneOdooEntity>> = _lignesOdoo

    /**
     * Le reste à compter d'un inventaire complet (TASK-34.5) ; null pour toute autre session.
     * Recalculé quand les lignes, la copie du document Odoo ou la session changent.
     */
    private val _resteACompter = MutableLiveData<ResteACompter.Etat?>(null)
    val resteACompter: LiveData<ResteACompter.Etat?> = _resteACompter

    /**
     * La liste complète de l'inventaire complet, comme Odoo (TASK-34.8) ; null pour toute autre
     * session. Recalculée avec le reste à compter.
     */
    private val _listeInventaire = MutableLiveData<ListeInventaire.Liste?>(null)
    val listeInventaire: LiveData<ListeInventaire.Liste?> = _listeInventaire

    /** La préparation en cours du document de chaque session (TASK-34.7), lue au dernier échange. */
    private val _preparations = MutableLiveData<Map<Long, PreparationDocument>>(emptyMap())
    val preparations: LiveData<Map<Long, PreparationDocument>> = _preparations

    init {
        viewModelScope.launch { syncService.preparations.collect { _preparations.value = it } }
    }

    /** Les articles du catalogue des produits du document, relus quand ces produits changent. */
    private var catalogueListe: Map<Long, ArticleOdooEntity> = emptyMap()
    private var idsCatalogueListe: Set<Long> = emptySet()

    /**
     * Le stock du catalogue Odoo téléchargé pour les articles de la session (TASK-34.6), quand ce
     * catalogue est celui de l'emplacement de la session ; sinon vide. Avec la date de lecture.
     */
    private val _stockCatalogueOdoo = MutableLiveData(StockCatalogueOdoo())
    val stockCatalogueOdoo: LiveData<StockCatalogueOdoo> = _stockCatalogueOdoo
    private var idsStockCatalogue: Set<Long> = emptySet()

    /** Sessions dont le document Odoo a déjà été lu en silence à l'ouverture (une fois chacune). */
    private val documentsLusEnSilence = mutableSetOf<Long>()

    private suspend fun rafraichirStockCatalogue(force: Boolean = false) {
        val session = _sessionCourante.value?.takeIf { it.idSession == _idSessionCourante }
        if (session == null || !ResteACompter.concerne(session)) {
            idsStockCatalogue = emptySet()
            _stockCatalogueOdoo.value = StockCatalogueOdoo()
            return
        }
        val ids = _lignes.value.orEmpty().mapNotNull { it.idProduitOdoo }.toSet()
        if (!force && ids == idsStockCatalogue) return
        idsStockCatalogue = ids
        val deLEmplacement = parametres.catalogueOdooEmplacement?.takeIf { it.isNotBlank() } == session.lieu
        val stocks = if (deLEmplacement) repository.stocksOdoo(ids).mapNotNull { (id, s) -> s?.let { id to it } }.toMap() else emptyMap()
        if (ids != idsStockCatalogue) return
        _stockCatalogueOdoo.value = StockCatalogueOdoo(stocks, deLEmplacement, parametres.catalogueOdooLuLe)
    }

    /**
     * Un inventaire complet ouvert sur la tablette : son document Odoo est lu une fois, sans
     * message, pour connaître tout de suite l'On Hand de chaque article et lot (TASK-34.6). Sans
     * réseau, rien ne se passe ; un document fermé entre-temps le dit comme « Rafraîchir ».
     */
    private fun lireDocumentEnSilence(session: SessionEntity) {
        if (!ResteACompter.concerne(session) || !documentsLusEnSilence.add(session.idSession)) return
        viewModelScope.launch {
            val r = syncService.rafraichirEtatOdoo(session.idSession)
            if (r is ResultatEtatOdoo.Lu && r.clos && _envoiPartage.value == null) {
                _envoiPartage.value = EnvoiPartage.Clos(r.message)
            }
            chargerSession(session.idSession)
        }
    }

    /** Le catalogue en stock, lu une fois par session (et à chaque retour sur l'écran). */
    private var catalogueEnStock: List<ArticleOdooEntity>? = null

    private suspend fun recalculerReste() {
        val session = _sessionCourante.value?.takeIf { it.idSession == _idSessionCourante }
        if (session == null || !ResteACompter.concerne(session)) {
            _resteACompter.value = null
            _listeInventaire.value = null
            return
        }
        val enStock = catalogueEnStock ?: repository.articlesOdooEnStock().also { catalogueEnStock = it }
        val lignes = _lignes.value.orEmpty()
        val lignesOdoo = _lignesOdoo.value.orEmpty()
        val ids = lignesOdoo.map { it.idProduitOdoo }.toSet() + lignes.mapNotNull { it.idProduitOdoo }
        if (ids != idsCatalogueListe) {
            catalogueListe = repository.articlesOdoo(ids)
            idsCatalogueListe = ids
        }
        if (session.idSession != _idSessionCourante) return
        val catalogue = enStock.associateBy { it.idProduitOdoo } + catalogueListe
        val deLEmplacement = parametres.catalogueOdooEmplacement?.takeIf { it.isNotBlank() } == session.lieu
        val (reste, liste) = withContext(Dispatchers.Default) {
            ResteACompter.calculer(session, lignes, lignesOdoo, enStock, deLEmplacement, catalogue) to
                ListeInventaire.construire(session, lignes, lignesOdoo, catalogue, enStock, deLEmplacement)
        }
        if (session.idSession != _idSessionCourante) return
        _resteACompter.value = reste
        _listeInventaire.value = liste
    }

    /** Collecteur du Flow des lignes. Annulé avant toute relance — voir observerLignes. */
    private var lignesJob: Job? = null

    /**
     * Stock Nirgescom des articles de la session en cours, déjà mis en texte, par code produit
     * (TASK-20). Lu dans la copie locale seulement : jamais de réseau pendant la collecte.
     */
    private val _stockLignes = MutableLiveData<Map<String, String>>(emptyMap())
    val stockLignes: LiveData<Map<String, String>> = _stockLignes

    /**
     * « Stock Nirgescom au 21/10 07:30 » : la date de la copie, dite une fois au-dessus des lignes
     * (chaque ligne ne porte que la quantité, [stockLignes]). `null` sans stock connu.
     */
    private val _dateStockLignes = MutableLiveData<String?>(null)
    val dateStockLignes: LiveData<String?> = _dateStockLignes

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

    private val _searchResults = MutableLiveData<List<ArticleSaisie>>(emptyList())
    val searchResults: LiveData<List<ArticleSaisie>> = _searchResults

    private val _filtreEnStock = MutableLiveData<FiltreEnStock?>(null)
    val filtreEnStock: LiveData<FiltreEnStock?> = _filtreEnStock

    /** La dernière saisie cherchée, relancée quand le filtre change. */
    private var derniereRecherche = ""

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
    fun creerSession(
        typeOperation: String,
        observations: String?,
        nomClient: String? = null,
        modeInventaire: String? = null,
        /** Un document ouvert dans Odoo web à rejoindre (TASK-35), dans son mode à lui. */
        documentOdoo: Long? = null,
    ) {
        val lieu = parametres.magasinLibelle.takeIf { it.isNotBlank() }
        val estCommande = typeOperation == TypeOperation.COMMANDE
        // Le catalogue suit le serveur réglé, et la session le garde (TASK-32).
        val catalogue = parametres.systemeServeur
        // Partiel ou complet : un inventaire Odoo seulement (TASK-33.4), partiel par défaut.
        val mode = modeSession(typeOperation, catalogue, modeInventaire)
        // Inventaire Odoo partagé (TASK-34.3) : la session naît rattachée au document de
        // l'emplacement, celui en cours (rejoint) ou un nouveau.
        val emplacementOdoo = if (catalogue == Catalogue.ODOO) parametres.emplacementOdooId else null
        val partage = typeOperation == TypeOperation.INVENTAIRE && emplacementOdoo != null
        val ouverture = _ouverture.value
        _uiState.value = SaisieUiState.Loading
        viewModelScope.launch {
            try {
                if (partage && (ouverture is EtatOuverture.Libre || ouverture is EtatOuverture.EnCours)) {
                    // Un brouillon rattaché à un autre document que celui en cours : ce document a
                    // pu être fermé dans Odoo sans que la tablette le sache. Le relire le ferme ici
                    // aussi le cas échéant, au lieu de reprendre une session qui ne recevra plus rien.
                    val enCours = (ouverture as? EtatOuverture.EnCours)?.inventaire?.id ?: documentOdoo
                    repository.getLastBrouillonDuType(typeOperation)
                        ?.takeIf { it.inventaireOdooId != null && it.inventaireOdooId != enCours }
                        ?.let { syncService.rafraichirEtatOdoo(it.idSession) }
                }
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
                        val modeBrouillon = modeSession(
                            brouillonDuType.typeOperation, brouillonDuType.catalogue, brouillonDuType.modeInventaire
                        )
                        if (modeBrouillon != null && mode != null && modeBrouillon != mode) {
                            _uiState.value = SaisieUiState.BrouillonAutreMode(
                                idSession = brouillonDuType.idSession,
                                modeBrouillon = modeBrouillon,
                                modeDemande = mode
                            )
                        } else {
                            reprendre(brouillonDuType.idSession)
                        }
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
                    val refus = refusCommande(lieu, nomClient, catalogue)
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
                } else if (partage) {
                    val attendu = documentOdoo ?: (ouverture as? EtatOuverture.EnCours)?.inventaire?.id
                    when (val d = syncService.ouvrirInventaire(mode ?: ModeInventaire.PARTIEL, attendu, documentOdoo)) {
                        is OuvertureInventaire.Decision.Refus -> {
                            _uiState.value = SaisieUiState.Erreur(d.message)
                            return@launch
                        }
                        is OuvertureInventaire.Decision.Changement -> {
                            // Quelqu'un vient d'ouvrir un inventaire : le montrer, ne rien créer.
                            val autres = (ouverture as? EtatOuverture.Libre)?.autres
                                ?: (ouverture as? EtatOuverture.EnCours)?.autres
                            _ouverture.value = EtatOuverture.EnCours(d.inventaire, autres)
                            _uiState.value = SaisieUiState.Erreur(d.message)
                            return@launch
                        }
                        is OuvertureInventaire.Decision.DocumentsOuverts -> {
                            // Un inventaire est ouvert dans Odoo (TASK-35) : le proposer, ne rien créer.
                            _ouverture.value = EtatOuverture.Libre(documents = d.documents)
                            _uiState.value = SaisieUiState.Erreur(d.message)
                            return@launch
                        }
                        is OuvertureInventaire.Decision.Rattacher -> repository.creerSession(
                            typeOperation, lieu, observations, catalogue, emplacementOdoo,
                            OuvertureInventaire.modeDe(d.inventaire), d.inventaire.id, d.inventaire.etat,
                            d.inventaire.preremplissage,
                        )
                    }
                } else {
                    // L'emplacement Odoo choisi, figé avec la session (TASK-33.2).
                    repository.creerSession(typeOperation, lieu, observations, catalogue, emplacementOdoo, mode)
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
    private fun refusCommande(lieu: String?, nomClient: String?, catalogue: String): String? {
        if (catalogue == Catalogue.ODOO) return REFUS_COMMANDE_ODOO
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
        changerDeSession(idSession)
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
        changerDeSession(idSession)
        observerLignes(idSession)
        viewModelScope.launch {
            chargerSession(idSession)
        }
    }

    /**
     * L'ordre « derniers touchés », la feuille de quantité et les retours en attente appartiennent
     * à une session : ils ne suivent pas l'utilisateur dans une autre.
     */
    private fun changerDeSession(idSession: Long) {
        if (idSession != _idSessionCourante) {
            _recents.value = emptyList()
            _articleAQuantifier.value = null
            _articleALot.value = null
            derniersLots.clear()
            _retours.value = emptyList()
        }
        _idSessionCourante = idSession
    }

    /** Une lecture revenue après un changement de session ne doit pas écraser la courante. */
    private suspend fun chargerSession(id: Long) {
        val session = repository.getById(id)
        if (id == _idSessionCourante) {
            _sessionCourante.value = session
            recalculerReste()
            rafraichirStockCatalogue()
            if (session != null && session.statut == StatutSession.BROUILLON) lireDocumentEnSilence(session)
        }
    }

    /**
     * Le Flow Room ne se termine jamais : sans annulation, chaque appel empilerait un collecteur
     * de plus. Ce ViewModel étant partagé par tous les écrans du graphe de session, les
     * collecteurs survivraient jusqu'à sa sortie, à republier la même liste.
     */
    private fun observerLignes(idSession: Long) {
        lignesJob?.cancel()
        lignesJob = viewModelScope.launch {
            codesStockCalcules = emptySet()
            // Enfant du même job : annulé avec lui au changement de session.
            catalogueEnStock = null
            launch {
                syncService.observerLignesOdoo(idSession).collect {
                    _lignesOdoo.value = it
                    recalculerReste()
                }
            }
            repository.getLignes(idSession).collect { liste ->
                _lignes.value = liste
                recalculerReste()
                rafraichirStockCatalogue()
                rafraichirStockLignes(liste)
            }
        }
    }

    /**
     * Relu seulement quand l'ensemble des articles change (ajout, suppression, autre session),
     * pas à chaque « + » : la copie locale ne bouge pas pendant la collecte.
     */
    private suspend fun rafraichirStockLignes(lignes: List<LigneCollecteEntity>) {
        // Le stock est celui de Nirgescom : une ligne Odoo n'en a pas, même si son code y existe.
        val codes = lignes.filter { it.idProduitOdoo == null }.map { it.codeProduit }.toSet()
        if (codes == codesStockCalcules) return
        codesStockCalcules = codes
        // infos() omet les articles sans ligne de stock : ils sont inconnus, pas absents de l'écran.
        val infos = stockService.infos(codes)
        // Un appel plus récent (autre session, rafraîchissement) a pu passer pendant la lecture :
        // publier ce résultat-ci effacerait le sien, et la garde ci-dessus bloquerait la suite.
        if (codes != codesStockCalcules) return
        _stockLignes.value = codes.associateWith { StockNirgescom.libelleCourt(infos[it] ?: InfoStock.Inconnu) }
        _dateStockLignes.value = StockNirgescom.libelleDateCopie(infos.values)
    }

    /** À rappeler au retour sur la saisie : le stock a pu être mis à jour entre-temps. */
    fun rafraichirStock() {
        codesStockCalcules = emptySet()
        // Le catalogue Odoo a pu être retéléchargé entre-temps (Réglages › Import).
        catalogueEnStock = null
        viewModelScope.launch {
            rafraichirStockLignes(_lignes.value.orEmpty())
            recalculerReste()
            rafraichirStockCatalogue(force = true)
        }
    }

    /** Libellé de stock d'un résultat de recherche (« Stock inconnu » faute de copie). */
    fun libelleStockRecherche(codeProduit: String): String =
        StockNirgescom.libelle(stocksRecherche[codeProduit] ?: InfoStock.Inconnu)

    fun ajouterLigne(article: ArticleEntity, codeBarreScanne: String?, quantite: Double) =
        ajouterLigne(article.versSaisie(), codeBarreScanne, quantite)

    fun ajouterLigne(article: ArticleSaisie, codeBarreScanne: String?, quantite: Double) {
        val idSession = _idSessionCourante
        if (idSession < 0) return
        // Pré-commande : un prix que l'API refuserait est arrêté ici, pas à l'envoi — la clôture
        // est irréversible, et la commande resterait alors bloquée sur la tablette alors que le
        // client est déjà reparti avec son numéro. Seulement pour un article nouveau dans la
        // commande : au cumul, c'est le prix déjà figé (et déjà accepté) qui compte.
        val commande = _sessionCourante.value?.typeOperation == TypeOperation.COMMANDE
        val dejaPresent = _lignes.value.orEmpty().any { it.cle == article.cle }
        if (commande && !dejaPresent) {
            refusPrix(article)?.let { refus ->
                _ajoutRefuse.value = refus
                return
            }
        }
        viewModelScope.launch {
            repository.ajouterLigne(idSession, article, codeBarreScanne, quantite, lot = null)
            chargerSession(idSession)
        }
    }

    /** Pourquoi [article] ne peut pas entrer dans une pré-commande (prix que l'API refuserait). */
    private fun refusPrix(article: ArticleSaisie): String? =
        ValidationEnvoi.problemePrix(article.prix ?: 0.0)?.let { probleme ->
            "« ${article.nomProduit} » (${article.codeProduit}) ne peut " +
                "pas entrer dans une pré-commande : son prix $probleme. Le prix se corrige " +
                "dans Nirgescom, puis mettez à jour le catalogue de la tablette."
        }

    // ---- Écran de saisie Compose (TASK-25) : scan = +1, feuille de pré-commande, Annuler ----

    /**
     * Les scans sont traités **un par un** : `ajouterLigne` lit puis écrit, et deux scans du même
     * article entrelacés (douchette en rafale) perdraient un +1.
     */
    private val verrouScans = Mutex()

    private var prochainJeton = 0L

    private val _retours = MutableLiveData<List<RetourSaisie>>(emptyList())
    val retours: LiveData<List<RetourSaisie>> = _retours

    /** L'écran a rendu ce retour (bip, Snackbar…) : il sort de la file. */
    fun retourTraite(jeton: Long) {
        _retours.value = _retours.value.orEmpty().filter { it.jeton != jeton }
    }

    private fun publier(fabrique: (Long) -> RetourSaisie) {
        val retour = fabrique(prochainJeton++)
        _retours.value = _retours.value.orEmpty() + retour
    }

    /** Articles touchés en dernier par un ajout, le plus récent d'abord ([ordonnerLignes]). */
    private val _recents = MutableLiveData<List<String>>(emptyList())
    val recents: LiveData<List<String>> = _recents

    private val _articleAQuantifier = MutableLiveData<ArticleAQuantifier?>(null)
    val articleAQuantifier: LiveData<ArticleAQuantifier?> = _articleAQuantifier

    /** Feuille de quantité refermée sans ajout. */
    fun fermerFeuilleCommande() { _articleAQuantifier.value = null }

    private val _articleALot = MutableLiveData<ArticleALot?>(null)
    val articleALot: LiveData<ArticleALot?> = _articleALot

    /** Feuille « Lot » refermée sans ajout. */
    fun fermerFeuilleLot() { _articleALot.value = null }

    /** Dernier lot compté par article Odoo ([ArticleSaisie.cle]) dans la session courante. */
    private val derniersLots = mutableMapOf<String, String>()

    /** Une feuille attend une réponse : un scan arrivé pendant ce temps ne la remplace pas. */
    private val feuilleOuverte: Boolean
        get() = _articleAQuantifier.value != null || _articleALot.value != null

    /**
     * Un code lu par la caméra ou la douchette. Inventaire : +1 sur l'article, sans quitter
     * l'écran. Pré-commande : la feuille de quantité s'ouvre. Code inconnu : retour distinct,
     * aucune création d'article (impasse voulue, CLAUDE.md).
     *
     * Ignoré pendant qu'une feuille de quantité est ouverte : la quantité en cours de choix ne
     * doit pas être remplacée par l'article suivant sans que l'utilisateur l'ait confirmée.
     */
    fun traiterCode(code: String) {
        val idSession = _idSessionCourante
        if (idSession < 0 || code.isBlank()) return
        viewModelScope.launch {
            verrouScans.withLock {
                if (feuilleOuverte) return@withLock
                val session = _sessionCourante.value?.takeIf { it.idSession == idSession }
                    ?: repository.getById(idSession)
                if (session?.catalogue == Catalogue.ODOO) {
                    val lu = code.trim()
                    val article = repository.resoudreCodeOdoo(lu)
                    if (article == null) publier { RetourSaisie.Inconnu(it, lu) }
                    else articleChoisi(idSession, article, lu)
                    return@withLock
                }
                when (val resolution = scanService.resoudre(code)) {
                    is ResolutionResult.NonTrouve ->
                        publier { RetourSaisie.Inconnu(it, resolution.codeBarre) }
                    is ResolutionResult.Trouve ->
                        articleChoisi(idSession, resolution.article.versSaisie(), resolution.codeBarre)
                }
            }
        }
    }

    /**
     * Article choisi dans la recherche : même chemin qu'un scan (+1 en inventaire, feuille de
     * quantité en pré-commande), sans code-barres scanné.
     */
    fun choisirArticle(article: ArticleEntity) = choisirArticle(article.versSaisie())

    /**
     * @param lot le lot à proposer pour un article suivi par lot (une ligne « lot 057 » du reste à
     *   compter, TASK-34.5) ; sinon le dernier lot compté de l'article.
     */
    fun choisirArticle(article: ArticleSaisie, lot: String? = null) {
        val idSession = _idSessionCourante
        if (idSession < 0) return
        viewModelScope.launch {
            verrouScans.withLock {
                if (feuilleOuverte) return@withLock
                articleChoisi(idSession, article, null, lot)
            }
        }
    }

    private suspend fun articleChoisi(idSession: Long, article: ArticleSaisie, codeBarre: String?, lot: String? = null) {
        val session = _sessionCourante.value?.takeIf { it.idSession == idSession }
            ?: repository.getById(idSession)
        if (idSession != _idSessionCourante || session == null) return
        // Une session clôturée ne bouge plus : rien n'y est ajouté, même par un scan tardif.
        if (session.statut != StatutSession.BROUILLON) return
        if (session.typeOperation == TypeOperation.COMMANDE) {
            val existante = repository.ligneDe(idSession, article, null)
            if (existante == null) {
                refusPrix(article)?.let { refus ->
                    _ajoutRefuse.value = refus
                    publier { RetourSaisie.Refuse(it) }
                    return
                }
            }
            val stock = stockService.infos(listOf(article.codeProduit))[article.codeProduit]
            _articleAQuantifier.value = ArticleAQuantifier(
                article = article,
                codeBarre = codeBarre,
                prixFige = existante?.prixVenteSnap ?: article.prix,
                quantiteDejaCommandee = existante?.quantite,
                libelleStock = StockNirgescom.libelle(stock ?: InfoStock.Inconnu)
            )
            publier { RetourSaisie.Reconnu(it) }
        } else if (article.suiviLot) {
            // Odoo refuse une ligne sans lot pour un article suivi : le lot se choisit d'abord.
            _articleALot.value = ArticleALot(
                article = article,
                codeBarre = codeBarre,
                lots = (article.idProduitOdoo?.let { repository.lotsOdoo(it) }.orEmpty() + listOfNotNull(lot)).distinct(),
                lotPropose = lot ?: derniersLots[article.cle],
                provenance = provenanceLots(parametres.catalogueOdooLuLe, parametres.catalogueOdooEmplacement)
            )
            publier { RetourSaisie.Reconnu(it) }
        } else {
            ajouterTrace(idSession, article, codeBarre, 1.0, lot = null)
        }
    }

    /**
     * « Ajouter » de la feuille « Lot » : [quantite] de [enAttente] dans le lot [lot], une ligne
     * par lot. Même prudence que [ajouterALaCommande] : l'article est passé par l'écran.
     */
    fun ajouterAvecLot(enAttente: ArticleALot, lot: String, quantite: Double) {
        val idSession = _idSessionCourante
        val nomLot = lot.trim()
        if (idSession < 0 || quantite <= 0.0 || nomLot.isEmpty()) return
        viewModelScope.launch {
            verrouScans.withLock {
                if (_articleALot.value == enAttente) _articleALot.value = null
                derniersLots[enAttente.article.cle] = nomLot
                ajouterTrace(idSession, enAttente.article, enAttente.codeBarre, quantite, nomLot)
            }
        }
    }

    /**
     * « Ajouter à la commande » de la feuille : la quantité choisie pour [enAttente], puis la
     * feuille se ferme. L'article est passé par l'écran plutôt que relu ici : la feuille se
     * referme (animation, `onDismissRequest`) avant l'appel, et [fermerFeuilleCommande] a pu
     * remettre [articleAQuantifier] à `null` entre-temps — l'ajout confirmé ne doit pas se perdre.
     */
    fun ajouterALaCommande(enAttente: ArticleAQuantifier, quantite: Double) {
        val idSession = _idSessionCourante
        if (idSession < 0 || quantite <= 0.0) return
        viewModelScope.launch {
            verrouScans.withLock {
                // Seule la feuille de cet article se ferme : un scan arrivé juste après a pu en
                // ouvrir une autre, qui reste.
                if (_articleAQuantifier.value == enAttente) _articleAQuantifier.value = null
                // Le prix a été contrôlé à l'ouverture de la feuille ; rejoué ici, au cas où
                // l'article serait sorti de la commande entre-temps (« Annuler », balayage).
                if (repository.ligneDe(idSession, enAttente.article, null) == null) {
                    refusPrix(enAttente.article)?.let { refus ->
                        _ajoutRefuse.value = refus
                        publier { RetourSaisie.Refuse(it) }
                        return@withLock
                    }
                }
                ajouterTrace(idSession, enAttente.article, enAttente.codeBarre, quantite, lot = null)
            }
        }
    }

    private suspend fun ajouterTrace(
        idSession: Long,
        article: ArticleSaisie,
        codeBarre: String?,
        quantite: Double,
        lot: String?
    ) {
        val ajout = repository.ajouterLigneTracee(idSession, article, codeBarre, quantite, lot)
        val cle = article.idProduitOdoo?.let { LigneCollecteEntity.cleOdoo(it, lot) } ?: article.codeProduit
        _recents.value = toucher(_recents.value.orEmpty(), cle)
        chargerSession(idSession)
        publier {
            RetourSaisie.Ajoute(
                jeton = it,
                nomProduit = article.nomProduit + (lot?.let { " · lot $it" } ?: ""),
                annulation = AnnulationAjout(
                    idLigne = ajout.idLigne,
                    cle = cle,
                    quantiteAjoutee = FormatUtils.normaliserQuantite(quantite),
                    ligneCreee = ajout.creee
                )
            )
        }
    }

    /** « Annuler » d'un ajout : défait exactement celui-là ([decisionAnnulation]). */
    fun annulerAjout(annulation: AnnulationAjout) {
        val idSession = _idSessionCourante
        if (idSession < 0) return
        viewModelScope.launch {
            verrouScans.withLock {
                val ligne = repository.getLignesSync(idSession)
                    .firstOrNull { it.idLigne == annulation.idLigne }
                when (val decision = decisionAnnulation(ligne?.quantite, annulation)) {
                    DecisionAnnulation.Rien -> Unit
                    DecisionAnnulation.Supprimer -> {
                        // Envoyée entre le scan et « Annuler » : elle ne se retire plus, on
                        // retranche seulement ce +1 (TASK-34.2).
                        if (!repository.supprimerLigne(ligne!!)) repository.mettreAJourQuantite(ligne, 0.0)
                    }
                    is DecisionAnnulation.Remplacer ->
                        repository.mettreAJourQuantite(ligne!!, decision.quantite)
                }
                chargerSession(idSession)
            }
        }
    }

    /** « Annuler » après un balayage : la ligne revient telle qu'elle était. */
    fun restaurerLigne(ligne: LigneCollecteEntity) {
        viewModelScope.launch {
            verrouScans.withLock {
                repository.restaurerLigne(ligne)
                chargerSession(ligne.idSession)
            }
        }
    }

    /**
     * Pourquoi une pré-commande ne pourrait pas être créée avec les réglages actuels (dépôt,
     * identifiant de tablette), ou `null` : affiché sur la carte Pré-commande avant le geste.
     */
    fun refusReglagesCommande(): String? {
        if (parametres.systemeServeur == Catalogue.ODOO) return REFUS_COMMANDE_ODOO
        if (parametres.magasinLibelle.isBlank()) {
            return "Aucun dépôt n'est réglé sur la tablette. Choisissez-le dans Réglages."
        }
        return NumeroDocument.problemeReglages(parametres.magasinCode, parametres.identifiantTablette)
    }

    /**
     * La quantité comptée d'une ligne de la liste de l'inventaire (TASK-34.8) : elle **remplace**
     * celle de cette tablette pour cet article, ce lot et cet emplacement, ou crée la ligne — un 0
     * compris, qui est un vrai comptage. Un article suivi par lot dont le lot manque passe par
     * [choisirArticle].
     */
    fun saisirQuantiteListe(element: ListeInventaire.Element, quantite: Double) {
        val idSession = _idSessionCourante
        if (idSession < 0 || quantite < 0.0 || element.lotAChoisir) return
        viewModelScope.launch {
            verrouScans.withLock {
                val session = repository.getById(idSession)
                if (idSession != _idSessionCourante || session?.statut != StatutSession.BROUILLON) return@withLock
                val article = element.article?.versSaisie() ?: ArticleSaisie(
                    codeProduit = element.codeProduit.orEmpty(),
                    nomProduit = element.nom,
                    idProduitOdoo = element.idProduitOdoo,
                    suiviLot = element.lot != null,
                )
                val existante = repository.ligneDe(idSession, article, element.lot, element.emplacementId)
                if (existante != null) {
                    repository.mettreAJourQuantite(existante, quantite)
                } else {
                    repository.ajouterLigne(idSession, article, null, quantite, element.lot, element.emplacementId)
                }
                element.lot?.let { derniersLots[article.cle] = it }
                _recents.value = toucher(_recents.value.orEmpty(), element.cle)
                chargerSession(idSession)
            }
        }
    }

    fun mettreAJourQuantite(ligne: LigneCollecteEntity, nouvelleQuantite: Double) {
        viewModelScope.launch {
            repository.mettreAJourQuantite(ligne, nouvelleQuantite)
        }
    }

    /**
     * Retire une ligne (corbeille, appui long, balayage). Seulement en brouillon : une session
     * clôturée ne se corrige plus, même si un geste arrivait après la clôture.
     */
    fun supprimerLigne(ligne: LigneCollecteEntity) {
        val statut = sessionCourante.value?.statut
        if (statut != null && statut != StatutSession.BROUILLON) return
        viewModelScope.launch {
            if (!repository.supprimerLigne(ligne)) {
                _refusLigne.value = MESSAGE_LIGNE_ENVOYEE
            }
            chargerSession(_idSessionCourante)
        }
    }

    /**
     * Envoie les totaux de l'inventaire partagé (TASK-34.2) : la session reste ouverte, on peut
     * continuer à compter et renvoyer. Un document clos dans Odoo la ferme.
     */
    fun envoyerPartage() {
        val id = _idSessionCourante
        if (id < 0 || _envoiPartage.value is EnvoiPartage.EnCours) return
        _envoiPartage.value = EnvoiPartage.EnCours
        viewModelScope.launch {
            val resultat = syncService.synchroniser(id)
            val session = repository.getById(id)
            val ferme = session != null && session.statut != StatutSession.BROUILLON
            _envoiPartage.value = when {
                resultat is ResultatSync.Ok -> EnvoiPartage.Reussi(resultat.message ?: "Comptages envoyés à Odoo.")
                ferme -> EnvoiPartage.Clos(messageDe(resultat))
                else -> EnvoiPartage.Echec(messageDe(resultat))
            }
            chargerSession(id)
        }
    }

    /** Relit l'état du document Odoo (« Rafraîchir ») ; un document clos ferme la session. */
    fun rafraichirEtatOdoo() {
        val id = _idSessionCourante
        if (id < 0 || _envoiPartage.value is EnvoiPartage.EnCours) return
        _envoiPartage.value = EnvoiPartage.EnCours
        viewModelScope.launch {
            _envoiPartage.value = when (val r = syncService.rafraichirEtatOdoo(id)) {
                is ResultatEtatOdoo.Lu -> if (r.clos) EnvoiPartage.Clos(r.message) else EnvoiPartage.Reussi(r.message)
                is ResultatEtatOdoo.Echec -> EnvoiPartage.Echec(r.message)
            }
            chargerSession(id)
        }
    }

    /**
     * Le choix explicite de l'utilisateur sur une ligne en conflit avec Odoo web (TASK-34.4) :
     * [ReponsesInventaires.CHOIX_GARDER_ODOO] ou [ReponsesInventaires.CHOIX_ECRIRE_COMPTAGE].
     */
    fun resoudreConflit(ligne: LigneOdooEntity, choix: String) {
        val id = _idSessionCourante
        if (id < 0 || _envoiPartage.value is EnvoiPartage.EnCours) return
        _envoiPartage.value = EnvoiPartage.EnCours
        viewModelScope.launch {
            val sous = _sessionCourante.value?.let { LignesOdoo.sousEmplacement(it, ligne) }
            _envoiPartage.value = when (val r = syncService.resoudreConflit(id, ligne.idProduitOdoo, ligne.lot, choix, sous)) {
                is ResultatEtatOdoo.Lu -> if (r.clos) EnvoiPartage.Clos(r.message) else EnvoiPartage.Reussi(r.message)
                is ResultatEtatOdoo.Echec -> EnvoiPartage.Echec(r.message)
            }
            chargerSession(id)
        }
    }

    private fun messageDe(resultat: ResultatSync): String = when (resultat) {
        is ResultatSync.Ok -> resultat.message.orEmpty()
        is ResultatSync.Refuse -> resultat.message
        is ResultatSync.Reessayable -> resultat.message
        is ResultatSync.Impossible -> resultat.message
    }

    fun rechercherArticles(query: String) {
        derniereRecherche = query
        if (query.length < 2) {
            _searchResults.value = emptyList()
            _filtreEnStock.value = _filtreEnStock.value?.copy(masques = 0)
            return
        }
        viewModelScope.launch {
            val catalogue = _sessionCourante.value?.catalogue ?: Catalogue.NIRGESCOM
            // « En stock ici » (TASK-33.4) : Odoo seulement, et seulement si le catalogue porte
            // le stock de l'emplacement ; sinon il cacherait tout.
            val filtrable = catalogue == Catalogue.ODOO && repository.stockOdooConnu()
            val actif = filtrable && preferencesSaisie.filtreEnStock
            val articles = repository.rechercherArticles(query, catalogue, enStockSeulement = actif)
            val masques = if (actif) repository.compterHorsStockOdoo(query) else 0
            stocksRecherche = if (catalogue == Catalogue.ODOO) emptyMap()
            else stockService.infos(articles.map { it.codeProduit })
            // Une saisie plus récente a pu partir pendant la lecture : ne pas l'écraser.
            if (query != derniereRecherche) return@launch
            _filtreEnStock.value = if (filtrable) FiltreEnStock(actif, masques) else null
            _searchResults.value = articles
        }
    }

    /** Active ou retire « En stock ici », gardé pour les prochaines saisies, et relance la recherche. */
    fun basculerFiltreEnStock(actif: Boolean) {
        preferencesSaisie.filtreEnStock = actif
        _filtreEnStock.value = _filtreEnStock.value?.copy(actif = actif)
        rechercherArticles(derniereRecherche)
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
                        "l'exporter ou l'envoyer à ${Catalogue.label(session?.catalogue ?: parametres.systemeServeur)}."
                )
            }
        }
    }

    /**
     * Abandonne le brouillon en cours (TASK-31) : il passe `ABANDONNEE`, garde ses lignes comme
     * trace, et le ViewModel l'oublie — une Nouvelle session qui suivrait ne le reprend pas
     * (les requêtes de reprise ne lisent que les `BROUILLON`).
     */
    fun abandonner() {
        val id = _idSessionCourante
        if (id < 0) return
        viewModelScope.launch {
            verrouScans.withLock {
                val session = repository.getById(id)
                if (session != null && !InventairePartage.abandonnable(session, repository.getLignesSync(id))) {
                    _uiState.value = SaisieUiState.AbandonImpossible(
                        "Cet inventaire a déjà été envoyé à Odoo : ses comptages sont dans le document " +
                            "partagé, l'abandonner sur la tablette ne les en retirerait pas. Corrigez " +
                            "les quantités et renvoyez, ou faites annuler l'inventaire dans Odoo."
                    )
                    return@withLock
                }
                if (repository.abandonner(id)) {
                    oublierSession()
                    _uiState.value = SaisieUiState.SessionAbandonnee
                } else {
                    // UPDATE gardé sur BROUILLON : 0 ligne = déjà clôturée, exportée ou abandonnée.
                    chargerSession(id)
                    _uiState.value = SaisieUiState.AbandonImpossible(
                        "Cette session n'est plus un brouillon : elle ne peut pas être abandonnée. " +
                            "Retrouvez-la dans Sessions."
                    )
                }
            }
        }
    }

    /** Plus de session courante : lignes, retours et feuille oubliés. */
    private fun oublierSession() {
        lignesJob?.cancel()
        lignesJob = null
        changerDeSession(-1L)
        _sessionCourante.value = null
        _resteACompter.value = null
        catalogueEnStock = null
        idsStockCatalogue = emptySet()
        _stockCatalogueOdoo.value = StockCatalogueOdoo()
        _lignes.value = emptyList()
        _lignesOdoo.value = emptyList()
        _listeInventaire.value = null
        catalogueListe = emptyMap()
        idsCatalogueListe = emptySet()
        _stockLignes.value = emptyMap()
        _dateStockLignes.value = null
        codesStockCalcules = emptySet()
    }

    fun getIdSessionCourante(): Long = _idSessionCourante

    /** Le message d'origine, sur une ligne à part, pour que la consigne reste lisible en premier. */
    private fun detailTechnique(e: Exception): String =
        e.message?.takeIf { it.isNotBlank() }?.let { "\n\n$it" }.orEmpty()

    fun resetState() { _uiState.value = SaisieUiState.Idle }
}

/** Retrait refusé d'une ligne déjà reçue par l'inventaire Odoo partagé (TASK-34.2). */
const val MESSAGE_LIGNE_ENVOYEE =
    "Cet article a déjà été envoyé à Odoo : il ne se retire plus de la session, pour garder la " +
        "trace de ce qui a été compté. Corrigez sa quantité, au besoin à 0, puis renvoyez."

/** La pré-commande est un document Nirgescom : odoo-api ne la reçoit pas (TASK-32). */
const val REFUS_COMMANDE_ODOO =
    "La pré-commande n'existe que pour Nirgescom : le serveur réglé est Odoo. Réglez la " +
        "connexion Nirgescom dans Réglages pour en créer une."

