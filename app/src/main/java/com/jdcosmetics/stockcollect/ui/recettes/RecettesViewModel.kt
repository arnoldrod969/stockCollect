package com.jdcosmetics.stockcollect.ui.recettes

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.prefs.PreferencesRecettes
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.DureeMaxRecettes
import com.jdcosmetics.stockcollect.domain.service.FiltresRecettes
import com.jdcosmetics.stockcollect.domain.service.PeriodeRapide
import com.jdcosmetics.stockcollect.domain.service.PeriodeRecettes
import com.jdcosmetics.stockcollect.domain.service.RecettesEnLigne
import com.jdcosmetics.stockcollect.domain.service.RecettesEnLigneService
import com.jdcosmetics.stockcollect.domain.service.ResultatRecettes
import com.jdcosmetics.stockcollect.domain.service.UnitePeriode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Tout ce que l'écran Recettes affiche.
 *
 * @property unite ce que décalent les flèches ‹ › (jours, semaine, mois civil).
 * @property caisse la caisse filtrée, `null` pour toutes. Le filtre se fait sur la tablette : il
 *   survit à un changement de période, même si la caisse n'y a pas de recette.
 * @property caissesRecentes les dernières caisses choisies sur cette tablette, la plus récente
 *   d'abord.
 * @property resultat reste affiché pendant une actualisation ([enCours]) ; `null` : rien encore lu.
 * @property refusPeriode une période personnalisée refusée avant tout appel (trop longue…) ; la
 *   période et le résultat précédents restent en place.
 * @property dureeMax la durée maximale réglée dans Réglages › Recettes (relue au retour sur
 *   l'écran) : bride les flèches, les raccourcis et les dates précises.
 */
data class EtatRecettes(
    val configure: Boolean,
    val aujourdhui: LocalDate,
    val periode: PeriodeRecettes,
    val unite: UnitePeriode,
    val caisse: CaisseRecettes? = null,
    val caissesRecentes: List<CaisseRecettes> = emptyList(),
    val enCours: Boolean = false,
    val resultat: ResultatRecettes? = null,
    val refusPeriode: String? = null,
    val dureeMax: DureeMaxRecettes = DureeMaxRecettes.PAR_DEFAUT,
) {
    /** Le raccourci qui correspond exactement à la période, `null` pour des dates précises. */
    val rapide: PeriodeRapide? get() = FiltresRecettes.raccourci(periode, unite, aujourdhui)

    /** La période précédente / suivante des flèches, `null` si la flèche est inactive. */
    val precedente: PeriodeRecettes? get() = FiltresRecettes.decaler(periode, unite, -1, aujourdhui, dureeMax)
    val suivante: PeriodeRecettes? get() = FiltresRecettes.decaler(periode, unite, 1, aujourdhui, dureeMax)

    /** La période affichée dépasse la limite (abaissée depuis) : pourquoi les flèches sont inactives. */
    val horsLimite: String? get() = FiltresRecettes.horsLimite(periode, dureeMax)

    companion object {
        /** Par défaut : les 7 derniers jours, aujourd'hui compris (jamais d'appel sans période). */
        fun initial(
            configure: Boolean,
            aujourdhui: LocalDate,
            dureeMax: DureeMaxRecettes = DureeMaxRecettes.PAR_DEFAUT,
        ) = EtatRecettes(
            configure = configure,
            aujourdhui = aujourdhui,
            periode = PeriodeRapide.SEPT_JOURS.periode(aujourdhui),
            unite = PeriodeRapide.SEPT_JOURS.unite,
            dureeMax = dureeMax,
        )
    }
}

/**
 * Recettes des caisses (TASK-26) : consultation **en ligne** de `GET /recettes` par
 * [RecettesEnLigneService], qui n'écrit rien sur la tablette (seules les caisses récentes,
 * confort propre à la tablette, sont retenues dans [PreferencesRecettes]).
 *
 * Une nouvelle consultation annule celle en cours (période changée pendant le chargement).
 */
@HiltViewModel
class RecettesViewModel @Inject constructor(
    private val service: RecettesEnLigneService,
    private val preferences: PreferencesRecettes,
) : ViewModel() {

    private val _etat = MutableLiveData(
        EtatRecettes.initial(service.estConfigure, LocalDate.now(), preferences.dureeMax())
            .copy(caissesRecentes = preferences.caissesRecentes()),
    )
    val etat: LiveData<EtatRecettes> = _etat

    private var travail: Job? = null

    init {
        if (etatCourant().configure) actualiser()
    }

    private fun etatCourant(): EtatRecettes = _etat.value!!

    /**
     * Au retour sur l'écran : la connexion ou la durée maximale ont pu être réglées entre-temps
     * dans Réglages. Une période devenue trop longue reste affichée, flèches inactives
     * ([EtatRecettes.horsLimite] dit pourquoi).
     */
    fun rafraichir() {
        val configure = service.estConfigure
        val etat = etatCourant()
        _etat.value = etat.copy(configure = configure, dureeMax = preferences.dureeMax())
        val aRelire = etat.resultat == null || etat.resultat is ResultatRecettes.NonConfigure
        if (configure && aRelire && !etat.enCours) actualiser()
    }

    fun choisirPeriodeRapide(rapide: PeriodeRapide) {
        val aujourdhui = LocalDate.now()
        appliquer(rapide.periode(aujourdhui), rapide.unite, aujourdhui)
    }

    /** Période choisie par ses dates : refusée **avant** tout appel si le serveur ne l'accepterait pas. */
    fun choisirPeriode(du: LocalDate, au: LocalDate) {
        val aujourdhui = LocalDate.now()
        val refus = FiltresRecettes.validerDates(du, au, aujourdhui, etatCourant().dureeMax)
        if (refus != null) {
            _etat.value = etatCourant().copy(refusPeriode = refus)
            return
        }
        val periode = PeriodeRecettes(du, au)
        appliquer(periode, FiltresRecettes.uniteDe(periode, aujourdhui), aujourdhui)
    }

    /** Flèches ‹ › : [sens] < 0 la période précédente, > 0 la suivante, de la même unité. */
    fun decaler(sens: Int) {
        val aujourdhui = LocalDate.now()
        val etat = etatCourant()
        val periode = FiltresRecettes.decaler(etat.periode, etat.unite, sens, aujourdhui, etat.dureeMax) ?: return
        appliquer(periode, etat.unite, aujourdhui)
    }

    private fun appliquer(periode: PeriodeRecettes, unite: UnitePeriode, aujourdhui: LocalDate) {
        val refus = RecettesEnLigne.validerPeriode(periode, etatCourant().dureeMax)
        if (refus != null) {
            _etat.value = etatCourant().copy(refusPeriode = refus)
            return
        }
        _etat.value = etatCourant().copy(
            aujourdhui = aujourdhui,
            periode = periode,
            unite = unite,
            refusPeriode = null,
        )
        actualiser()
    }

    fun oublierRefusPeriode() {
        _etat.value = etatCourant().copy(refusPeriode = null)
    }

    /** Filtre local : aucune relecture du serveur. Une caisse choisie rejoint les récentes. */
    fun choisirCaisse(caisse: CaisseRecettes?) {
        val recentes = if (caisse != null) preferences.retenir(caisse) else etatCourant().caissesRecentes
        _etat.value = etatCourant().copy(caisse = caisse, caissesRecentes = recentes)
    }

    /** Relit la période courante. */
    fun actualiser() {
        travail?.cancel()
        _etat.value = etatCourant().copy(enCours = true)
        val periode = etatCourant().periode
        travail = viewModelScope.launch {
            val resultat = service.consulter(periode)
            _etat.value = etatCourant().copy(
                enCours = false,
                resultat = resultat,
                configure = resultat !is ResultatRecettes.NonConfigure,
            )
        }
    }
}
