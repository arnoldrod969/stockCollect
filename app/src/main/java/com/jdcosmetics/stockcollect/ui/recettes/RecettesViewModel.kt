package com.jdcosmetics.stockcollect.ui.recettes

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.PeriodeRapide
import com.jdcosmetics.stockcollect.domain.service.PeriodeRecettes
import com.jdcosmetics.stockcollect.domain.service.RecettesEnLigne
import com.jdcosmetics.stockcollect.domain.service.RecettesEnLigneService
import com.jdcosmetics.stockcollect.domain.service.ResultatRecettes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Tout ce que l'écran Recettes affiche.
 *
 * @property rapide le raccourci choisi, `null` pour une période personnalisée.
 * @property caisse la caisse filtrée, `null` pour toutes. Le filtre se fait sur la tablette : il
 *   survit à un changement de période, même si la caisse n'y a pas de recette.
 * @property resultat reste affiché pendant une actualisation ([enCours]) ; `null` : rien encore lu.
 * @property refusPeriode une période personnalisée refusée avant tout appel (trop longue…) ; la
 *   période et le résultat précédents restent en place.
 */
data class EtatRecettes(
    val configure: Boolean,
    val aujourdhui: LocalDate,
    val periode: PeriodeRecettes,
    val rapide: PeriodeRapide?,
    val caisse: CaisseRecettes? = null,
    val enCours: Boolean = false,
    val resultat: ResultatRecettes? = null,
    val refusPeriode: String? = null,
) {
    companion object {
        /** Par défaut : les 7 derniers jours, aujourd'hui compris (jamais d'appel sans période). */
        fun initial(configure: Boolean, aujourdhui: LocalDate) = EtatRecettes(
            configure = configure,
            aujourdhui = aujourdhui,
            periode = PeriodeRapide.SEPT_JOURS.periode(aujourdhui),
            rapide = PeriodeRapide.SEPT_JOURS,
        )
    }
}

/**
 * Recettes des caisses (TASK-26) : consultation **en ligne** de `GET /recettes` par
 * [RecettesEnLigneService], qui n'écrit rien sur la tablette.
 *
 * Une nouvelle consultation annule celle en cours (période changée pendant le chargement).
 */
@HiltViewModel
class RecettesViewModel @Inject constructor(
    private val service: RecettesEnLigneService,
) : ViewModel() {

    private val _etat = MutableLiveData(EtatRecettes.initial(service.estConfigure, LocalDate.now()))
    val etat: LiveData<EtatRecettes> = _etat

    private var travail: Job? = null

    init {
        if (etatCourant().configure) actualiser()
    }

    private fun etatCourant(): EtatRecettes = _etat.value!!

    /** Au retour sur l'écran : la connexion a pu être réglée entre-temps dans Réglages. */
    fun rafraichir() {
        val configure = service.estConfigure
        val etat = etatCourant()
        _etat.value = etat.copy(configure = configure)
        val aRelire = etat.resultat == null || etat.resultat is ResultatRecettes.NonConfigure
        if (configure && aRelire && !etat.enCours) actualiser()
    }

    fun choisirPeriodeRapide(rapide: PeriodeRapide) {
        val aujourdhui = LocalDate.now()
        _etat.value = etatCourant().copy(
            aujourdhui = aujourdhui,
            periode = rapide.periode(aujourdhui),
            rapide = rapide,
            refusPeriode = null,
        )
        actualiser()
    }

    /** Période personnalisée : refusée **avant** tout appel si le serveur ne l'accepterait pas. */
    fun choisirPeriode(du: LocalDate, au: LocalDate) {
        val periode = PeriodeRecettes(du, au)
        val refus = RecettesEnLigne.validerPeriode(periode)
        if (refus != null) {
            _etat.value = etatCourant().copy(refusPeriode = refus)
            return
        }
        _etat.value = etatCourant().copy(
            aujourdhui = LocalDate.now(),
            periode = periode,
            rapide = null,
            refusPeriode = null,
        )
        actualiser()
    }

    fun oublierRefusPeriode() {
        _etat.value = etatCourant().copy(refusPeriode = null)
    }

    /** Filtre local : aucune relecture du serveur. */
    fun choisirCaisse(caisse: CaisseRecettes?) {
        _etat.value = etatCourant().copy(caisse = caisse)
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
