package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.BuildConfig
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.data.prefs.ModeTheme
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.IconesStockCollect
import com.jdcosmetics.stockcollect.ui.composants.Pastille
import com.jdcosmetics.stockcollect.ui.theme.LogoApp
import com.jdcosmetics.stockcollect.ui.theme.OutilsCouleur
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.DateUtils

/**
 * Réglages (onglet principal) : quatre sections qui résument leur état et ouvrent leur écran —
 * Connexion (réglée ou non, dépôt, tablette), Import du catalogue (articles, dernier import),
 * Apparence (thème et couleur en vigueur) et À propos (version).
 */
@Composable
fun EcranReglages(
    onImport: () -> Unit,
    onConnexion: () -> Unit,
    onApparence: () -> Unit,
    vm: ReglagesViewModel = hiltViewModel(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.rafraichir() }
    val resume by vm.resume.observeAsState(ResumeReglages())
    ContenuReglages(
        resume = resume,
        apparence = StockCollectTheme.apparence,
        onImport = onImport,
        onConnexion = onConnexion,
        onApparence = onApparence,
    )
}

@Composable
internal fun ContenuReglages(
    resume: ResumeReglages,
    apparence: Apparence,
    onImport: () -> Unit,
    onConnexion: () -> Unit,
    onApparence: () -> Unit,
) {
    Scaffold(
        topBar = {
            BandeauEntete(
                titre = "Réglages",
                sousTitre = if (resume.depot.isNotBlank()) resume.depot else "Aucun dépôt réglé",
            )
        },
    ) { marges ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(Modifier.largeurContenu().padding(vertical = 8.dp)) {
                SectionReglage(
                    titre = "Connexion à Nirgescom",
                    resume = resumeConnexion(resume),
                    icone = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    etat = {
                        if (resume.connexionReglee) {
                            Pastille("Réglée", StockCollectTheme.couleursStatut.synchronisee)
                        } else {
                            Pastille("À régler", StockCollectTheme.couleursStatut.brouillon)
                        }
                    },
                    onClick = onConnexion,
                )
                SectionReglage(
                    titre = "Import du catalogue",
                    resume = resumeImport(resume),
                    icone = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    onClick = onImport,
                )
                SectionReglage(
                    titre = "Apparence",
                    resume = "Thème ${libelleMode(apparence.mode).lowercase()} · couleur ${nomCouleur(apparence.couleurSource)}",
                    icone = { Icon(IconesStockCollect.Palette, contentDescription = null) },
                    etat = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            LogoApp(taille = 28.dp, description = null)
                            Box(
                                Modifier
                                    .size(24.dp)
                                    .background(Color(apparence.couleurSource), CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                            )
                        }
                    },
                    onClick = onApparence,
                )
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                ListItem(
                    headlineContent = { Text("À propos") },
                    supportingContent = {
                        Text("StockCollect ${BuildConfig.VERSION_NAME} (version ${BuildConfig.VERSION_CODE}) · JD Cosmetics")
                    },
                    leadingContent = { Icon(Icons.Filled.Info, contentDescription = null) },
                )
            }
        }
    }
}

@Composable
private fun SectionReglage(
    titre: String,
    resume: String,
    icone: @Composable () -> Unit,
    onClick: () -> Unit,
    etat: (@Composable () -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(titre) },
        supportingContent = { Text(resume) },
        leadingContent = icone,
        trailingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                etat?.invoke()
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        },
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

/** « Dépôt X · tablette T2 », ou ce qui manque. */
internal fun resumeConnexion(r: ResumeReglages): String = when {
    !r.adresseReglee -> "Adresse du serveur et clé d'API à saisir"
    r.depot.isBlank() -> "Dépôt à choisir"
    else -> buildString {
        append(r.depot)
        append(if (r.tablette.isBlank()) " · tablette non identifiée" else " · tablette ${r.tablette}")
    }
}

/** « 11 042 articles · 266 codes-barres · importé le 17/02/2025 ». */
internal fun resumeImport(r: ResumeReglages): String =
    if (r.nbArticles == 0) {
        "Aucun article : importez le catalogue avant de compter"
    } else {
        buildString {
            append("${r.nbArticles} articles · ${r.nbCodesBarres} codes-barres secondaires")
            r.dernierImport?.let { append(" · importé le ${DateUtils.toDisplayDate(it)}") }
        }
    }

internal fun libelleMode(mode: ModeTheme): String = when (mode) {
    ModeTheme.SYSTEME -> "Système"
    ModeTheme.CLAIR -> "Clair"
    ModeTheme.SOMBRE -> "Sombre"
}

/** Nom d'une couleur de la palette, sinon son code hexadécimal. */
internal fun nomCouleur(argb: Int): String =
    OutilsCouleur.PALETTE_PREDEFINIE.firstOrNull { it.argb == OutilsCouleur.opaque(argb) }?.nom
        ?: OutilsCouleur.versHex(argb)

@ApercusClairSombre
@Composable
private fun ApercuReglages() {
    StockCollectTheme {
        ContenuReglages(
            resume = ResumeReglages(
                connexionReglee = true, adresseReglee = true, depot = "DÉPÔT CENTRAL DÉMO", tablette = "T2",
                nbArticles = 11042, nbCodesBarres = 266, dernierImport = "2026-10-20T08:30:00",
            ),
            apparence = Apparence.PAR_DEFAUT,
            onImport = {}, onConnexion = {}, onApparence = {},
        )
    }
}
