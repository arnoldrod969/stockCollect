package com.jdcosmetics.stockcollect.ui.parametres

import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jdcosmetics.stockcollect.data.prefs.ModeTheme
import com.jdcosmetics.stockcollect.data.prefs.PreferencesApparence
import com.jdcosmetics.stockcollect.data.prefs.ResultatLogo
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Ce que l'écran affiche au sujet du logo, sous ses boutons. */
sealed class LogoUiState {
    object Idle : LogoUiState()
    object Loading : LogoUiState()
    object Importe : LogoUiState()
    object ParDefaut : LogoUiState()
    data class Echec(val message: String) : LogoUiState()
}

/**
 * Écran Apparence : écrit dans [PreferencesApparence], que le thème lit déjà en `StateFlow` —
 * toute l'app se recolore aussitôt, cet écran compris. L'état courant (mode, couleur, logo) se lit
 * donc dans le thème (`StockCollectTheme.apparence`), pas ici : une seule source.
 */
@HiltViewModel
class ApparenceViewModel @Inject constructor(
    private val preferences: PreferencesApparence,
) : ViewModel() {

    private val _logo = MutableLiveData<LogoUiState>(LogoUiState.Idle)
    val logo: LiveData<LogoUiState> = _logo

    fun definirMode(mode: ModeTheme) = preferences.definirMode(mode)

    fun definirCouleur(argb: Int) = preferences.definirCouleurSource(argb)

    /** `false` si la saisie n'est pas une couleur : rien n'a changé, l'écran le dit au champ. */
    fun definirCouleurDepuisHex(saisie: String): Boolean = preferences.definirCouleurDepuisHex(saisie)

    fun importerLogo(uri: Uri) {
        if (_logo.value == LogoUiState.Loading) return
        _logo.value = LogoUiState.Loading
        viewModelScope.launch {
            _logo.value = when (val r = preferences.importerLogo(uri)) {
                is ResultatLogo.Importe -> LogoUiState.Importe
                ResultatLogo.Illisible -> LogoUiState.Echec(
                    "Ce fichier n'est pas une image lisible. Choisissez un PNG ou un JPEG."
                )
                is ResultatLogo.Echec -> LogoUiState.Echec("Logo non importé : ${r.message}.")
            }
        }
    }

    fun reinitialiserLogo() {
        if (_logo.value == LogoUiState.Loading) return
        viewModelScope.launch {
            preferences.reinitialiserLogo()
            _logo.value = LogoUiState.ParDefaut
        }
    }

    /** Mode système, bleu JD, logo par défaut. */
    fun reinitialiser() {
        if (_logo.value == LogoUiState.Loading) return
        viewModelScope.launch {
            preferences.reinitialiser()
            _logo.value = LogoUiState.Idle
        }
    }
}
