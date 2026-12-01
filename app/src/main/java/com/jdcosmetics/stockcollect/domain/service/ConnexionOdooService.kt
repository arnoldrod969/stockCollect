package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.remote.EmplacementDistant
import com.jdcosmetics.stockcollect.data.remote.EntrepotDistant
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatConnexion
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.ui.parametres.ValidationConnexion
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Les entrepôts autorisés, ou pourquoi ils n'ont pas pu être lus. */
sealed class ResultatEntrepots {
    data class Ok(val entrepots: List<EntrepotDistant>) : ResultatEntrepots()
    data class Echec(val message: String) : ResultatEntrepots()
}

/**
 * Connexion de la tablette avec le compte Odoo du magasinier (TASK-33.2) : connexion, choix de
 * l'entrepôt et de l'emplacement, déconnexion. L'étape en cours ([etape]) vient des réglages,
 * qu'un `401` du serveur fait aussi revenir à [EtapeConnexion.CONNEXION].
 */
@Singleton
class ConnexionOdooService @Inject constructor(
    private val client: NirgescomClient,
    private val parametres: ParametresSync,
    private val importOdoo: ImportOdooService,
) {

    val etape: StateFlow<EtapeConnexion> = parametres.etapeConnexion

    /** Mode Odoo, observable (TASK-33.3) : ce qui est propre à Nirgescom se masque. */
    val modeOdoo: StateFlow<Boolean> = parametres.modeOdooFlux

    /**
     * Vérifie que [url] est bien odoo-api, puis ouvre la connexion. Retourne le message du refus,
     * `null` si la connexion est ouverte. [motDePasse] ne sort pas de cet appel.
     */
    suspend fun connecter(url: String, login: String, motDePasse: String): String? {
        ValidationConnexion.problemeUrl(url)?.let { return it }
        if (login.isBlank()) return ConnexionOdoo.MESSAGE_LOGIN_VIDE
        if (motDePasse.isEmpty()) return ConnexionOdoo.MESSAGE_MOT_DE_PASSE_VIDE

        ConnexionOdoo.problemeSante(client.tester(url))?.let { return it }
        val resultat = client.connecter(url, login.trim(), motDePasse, parametres.tabletteConnexion)
        if (resultat is ResultatConnexion.Ok) {
            parametres.ouvrirConnexionOdoo(url, resultat.connexion)
            return null
        }
        return ConnexionOdoo.messageConnexion(resultat)
    }

    suspend fun entrepots(): ResultatEntrepots =
        when (val resultat = client.recupererEntrepots()) {
            is ResultatReferentiel.Ok ->
                if (resultat.donnees.isEmpty()) ResultatEntrepots.Echec(ConnexionOdoo.MESSAGE_SANS_ENTREPOT)
                else ResultatEntrepots.Ok(resultat.donnees)
            else -> ResultatEntrepots.Echec(ConnexionOdoo.messageEntrepots(resultat))
        }

    /**
     * Télécharge le catalogue de l'emplacement (ses lots), puis l'enregistre comme emplacement
     * de travail. En cas d'échec rien n'est enregistré : l'écran propose de réessayer ou de
     * [garderEmplacement] sans catalogue à jour.
     */
    suspend fun choisirEmplacement(entrepot: EntrepotDistant, emplacement: EmplacementDistant): ImportCatalogueOdoo {
        val import = importOdoo.importerCatalogue(emplacement.id)
        if (import !is ImportCatalogueOdoo.Echec) garderEmplacement(entrepot, emplacement)
        return import
    }

    fun garderEmplacement(entrepot: EntrepotDistant, emplacement: EmplacementDistant) {
        parametres.choisirEmplacementOdoo(entrepot.code, entrepot.nom, emplacement.id, emplacement.nom)
    }

    fun changerEmplacement() = parametres.demanderChangementEmplacement()

    fun annulerChangement() = parametres.annulerChangementEmplacement()

    /** Le serveur est prévenu au mieux ; la tablette oublie le jeton dans tous les cas. */
    suspend fun deconnecter() {
        client.deconnecter()
        parametres.oublierJeton()
    }

    fun rafraichir() = parametres.publierEtape()

    val urlApi: String get() = parametres.urlApi
    val login: String get() = parametres.utilisateurOdooLogin
    val connexionExpiree: Boolean get() = parametres.connexionExpiree
    val nomUtilisateur: String get() = parametres.utilisateurOdooNom
    val emplacementId: Long? get() = parametres.emplacementOdooId
    val emplacementNom: String get() = parametres.emplacementOdooNom
    val entrepotCode: String get() = parametres.entrepotOdooCode
}
