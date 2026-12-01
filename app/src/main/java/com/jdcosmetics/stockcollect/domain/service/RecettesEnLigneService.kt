package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.prefs.PreferencesRecettes
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Consultation des recettes des caisses **en ligne**, sans rien garder (TASK-26, SPEC §4.7) :
 * `GET /recettes?du=&au=[&caisse=]`.
 *
 * Relie le client et les décisions pures de [RecettesEnLigne] ; n'écrit **rien**, ni dans Room ni
 * dans [ParametresSync]. Exige l'adresse du serveur et la clé d'API, pas le dépôt réglé : toute
 * clé voit toutes les caisses. La période est contrôlée **avant** l'appel : jamais de requête
 * sans `du`/`au`, ni pour une période plus longue que la durée maximale réglée sur la tablette
 * ([PreferencesRecettes.dureeMax], sans limite par défaut). Une longue période reste une seule
 * requête `du`/`au`, rien de plus.
 */
@Singleton
class RecettesEnLigneService @Inject constructor(
    private val client: NirgescomClient,
    private val parametres: ParametresSync,
    private val preferences: PreferencesRecettes,
) {

    /** Adresse et clé réglées : la consultation est possible (réseau mis à part). */
    val estConfigure: Boolean
        get() = parametres.urlApi.isNotBlank() && parametres.cleApi.isNotBlank()

    /**
     * Les recettes de [periode]. [caisse] (code `caCode`) restreint la requête à une caisse ;
     * l'écran ne s'en sert pas et filtre lui-même, pour garder la liste des caisses complète.
     */
    suspend fun consulter(periode: PeriodeRecettes, caisse: String? = null): ResultatRecettes {
        if (!estConfigure) return ResultatRecettes.NonConfigure(RecettesEnLigne.MESSAGE_NON_CONFIGURE)
        RecettesEnLigne.validerPeriode(periode, preferences.dureeMax())?.let { refus ->
            return ResultatRecettes.Echec("Période refusée", refus, reessayable = false)
        }
        return when (val reponse = client.consulterRecettes(periode.du, periode.au, caisse)) {
            is ResultatReferentiel.Ok -> ResultatRecettes.Succes(RecettesEnLigne.convertir(periode, reponse.donnees))
            else -> RecettesEnLigne.echec(reponse)
        }
    }
}
