package com.jdcosmetics.stockcollect.ui.connexion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.remote.EmplacementDistant
import com.jdcosmetics.stockcollect.data.remote.EntrepotDistant
import com.jdcosmetics.stockcollect.domain.service.ConnexionOdooService
import com.jdcosmetics.stockcollect.domain.service.EtapeConnexion
import com.jdcosmetics.stockcollect.domain.service.ImportCatalogueOdoo
import com.jdcosmetics.stockcollect.domain.service.ResultatEntrepots
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Formulaire de connexion. Le mot de passe n'y figure pas : il reste dans le champ de l'écran et
 * ne fait que traverser [ConnexionOdooViewModel.connecter].
 */
data class EtatFormulaireConnexion(
    val url: String = "",
    val login: String = "",
    /** La connexion précédente a expiré (ou été refusée par le serveur) : on le dit. */
    val expiree: Boolean = false,
    val enCours: Boolean = false,
    val erreur: String? = null,
)

/** La liste des entrepôts autorisés au compte. */
sealed interface ChargementEntrepots {
    data object EnCours : ChargementEntrepots
    data class Echec(val message: String) : ChargementEntrepots
    data class Pret(val entrepots: List<EntrepotDistant>) : ChargementEntrepots
}

/** Le téléchargement du catalogue de l'emplacement choisi. */
sealed interface TelechargementCatalogue {
    data object Aucun : TelechargementCatalogue
    data object EnCours : TelechargementCatalogue
    data class Echec(val message: String) : TelechargementCatalogue
}

/**
 * Choix de l'entrepôt et de l'emplacement.
 *
 * @property annulable un emplacement est déjà en vigueur : c'est un changement, qu'on peut annuler.
 */
data class EtatChoixEmplacement(
    val utilisateur: String = "",
    val entrepots: ChargementEntrepots = ChargementEntrepots.EnCours,
    val entrepotCode: String? = null,
    val emplacementId: Long? = null,
    val recherche: String = "",
    val telechargement: TelechargementCatalogue = TelechargementCatalogue.Aucun,
    val annulable: Boolean = false,
) {
    val entrepot: EntrepotDistant?
        get() = (entrepots as? ChargementEntrepots.Pret)?.entrepots?.firstOrNull { it.code == entrepotCode }

    val emplacement: EmplacementDistant?
        get() = entrepot?.emplacements?.firstOrNull { it.id == emplacementId }
}

/**
 * Porte d'entrée en mode Odoo (TASK-33.2) : connexion avec le compte Odoo du magasinier, puis
 * choix de l'emplacement à inventorier. Partagé par la racine de l'interface ([PorteConnexionOdoo]).
 */
@HiltViewModel
class ConnexionOdooViewModel @Inject constructor(
    private val service: ConnexionOdooService,
) : ViewModel() {

    val etape: StateFlow<EtapeConnexion> = service.etape

    /** Mode Odoo (TASK-33.3) : la racine retire l'onglet Stock, propre à Nirgescom. */
    val modeOdoo: StateFlow<Boolean> = service.modeOdoo

    private val _formulaire = MutableStateFlow(formulaireInitial())
    val formulaire: StateFlow<EtatFormulaireConnexion> = _formulaire.asStateFlow()

    private val _choix = MutableStateFlow(EtatChoixEmplacement())
    val choix: StateFlow<EtatChoixEmplacement> = _choix.asStateFlow()

    private var chargement: Job? = null

    /** Au retour au premier plan : le jeton a pu expirer. */
    fun rafraichir() = service.rafraichir()

    /** À l'arrivée sur la connexion (jeton expiré, déconnexion) : adresse et login à jour. */
    fun preparerConnexion() {
        if (!_formulaire.value.enCours) _formulaire.value = formulaireInitial()
    }

    fun modifierUrl(url: String) = _formulaire.update { it.copy(url = url, erreur = null) }

    fun modifierLogin(login: String) = _formulaire.update { it.copy(login = login, erreur = null) }

    /** [motDePasse] n'est ni gardé ici ni écrit nulle part : il part au serveur et c'est tout. */
    fun connecter(motDePasse: String, apresSucces: () -> Unit) {
        val f = _formulaire.value
        if (f.enCours) return
        _formulaire.update { it.copy(enCours = true, erreur = null) }
        viewModelScope.launch {
            val refus = service.connecter(f.url, f.login, motDePasse)
            _formulaire.update { it.copy(enCours = false, erreur = refus) }
            if (refus == null) apresSucces()
        }
    }

    /** À l'arrivée sur le choix de l'emplacement : relit les entrepôts autorisés. */
    fun ouvrirChoix() {
        val dejaChoisi = service.emplacementId
        _choix.value = EtatChoixEmplacement(
            utilisateur = service.nomUtilisateur,
            entrepotCode = service.entrepotCode.takeIf { dejaChoisi != null && it.isNotBlank() },
            emplacementId = dejaChoisi,
            annulable = dejaChoisi != null,
        )
        chargerEntrepots()
    }

    fun chargerEntrepots() {
        chargement?.cancel()
        _choix.update { it.copy(entrepots = ChargementEntrepots.EnCours) }
        chargement = viewModelScope.launch {
            when (val r = service.entrepots()) {
                is ResultatEntrepots.Echec -> _choix.update { it.copy(entrepots = ChargementEntrepots.Echec(r.message)) }
                is ResultatEntrepots.Ok -> _choix.update { etat ->
                    // Un seul entrepôt : il est choisi d'office. Un entrepôt retiré du compte
                    // depuis le dernier choix ne reste pas sélectionné.
                    val code = etat.entrepotCode?.takeIf { c -> r.entrepots.any { it.code == c } }
                        ?: r.entrepots.singleOrNull()?.code
                    val garde = etat.emplacementId?.takeIf { id ->
                        r.entrepots.firstOrNull { it.code == code }?.emplacements?.any { it.id == id } == true
                    }
                    etat.copy(
                        entrepots = ChargementEntrepots.Pret(r.entrepots),
                        entrepotCode = code,
                        emplacementId = garde,
                    )
                }
            }
        }
    }

    fun choisirEntrepot(code: String) = _choix.update {
        if (it.entrepotCode == code) it
        else it.copy(entrepotCode = code, emplacementId = null, recherche = "", telechargement = TelechargementCatalogue.Aucun)
    }

    fun choisirEmplacement(id: Long) =
        _choix.update { it.copy(emplacementId = id, telechargement = TelechargementCatalogue.Aucun) }

    fun rechercher(texte: String) = _choix.update { it.copy(recherche = texte) }

    /**
     * Télécharge le catalogue de l'emplacement choisi puis l'enregistre : la porte s'ouvre d'elle-même.
     * En cas d'échec, l'écran propose de réessayer ou de [continuerSansCatalogue].
     */
    fun valider() {
        val etat = _choix.value
        val entrepot = etat.entrepot ?: return
        val emplacement = etat.emplacement ?: return
        if (etat.telechargement == TelechargementCatalogue.EnCours) return
        _choix.update { it.copy(telechargement = TelechargementCatalogue.EnCours) }
        viewModelScope.launch {
            val import = service.choisirEmplacement(entrepot, emplacement)
            _choix.update {
                it.copy(
                    telechargement = if (import is ImportCatalogueOdoo.Echec) {
                        TelechargementCatalogue.Echec(import.message)
                    } else {
                        TelechargementCatalogue.Aucun
                    },
                )
            }
        }
    }

    fun continuerSansCatalogue() {
        val etat = _choix.value
        val entrepot = etat.entrepot ?: return
        val emplacement = etat.emplacement ?: return
        service.garderEmplacement(entrepot, emplacement)
        _choix.update { it.copy(telechargement = TelechargementCatalogue.Aucun) }
    }

    fun annulerChangement() = service.annulerChangement()

    /** Le compte est gardé dans le formulaire, pour se reconnecter vite. */
    fun deconnecter() {
        viewModelScope.launch { service.deconnecter() }
    }

    private fun formulaireInitial() = EtatFormulaireConnexion(
        url = service.urlApi,
        login = service.login,
        expiree = service.connexionExpiree,
    )
}
