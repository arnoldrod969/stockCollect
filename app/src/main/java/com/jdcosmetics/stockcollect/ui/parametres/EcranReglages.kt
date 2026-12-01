package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.BuildConfig
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.data.prefs.ModeTheme
import com.jdcosmetics.stockcollect.domain.service.DureeMaxRecettes
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.IconesStockCollect
import com.jdcosmetics.stockcollect.ui.composants.Pastille
import com.jdcosmetics.stockcollect.ui.theme.LogoApp
import com.jdcosmetics.stockcollect.ui.theme.OutilsCouleur
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.DateUtils

/** Tags de test de l'écran Réglages. */
object TagsReglages {
    const val SECTION_RECETTES = "reglages_section_recettes"
    const val DIALOGUE_DUREE = "reglages_dialogue_duree"
    const val DUREE_PREFIXE = "reglages_duree_"
    const val SECTION_COMPTE_ODOO = "reglages_section_compte_odoo"
    const val SECTION_EMPLACEMENT = "reglages_section_emplacement"
    const val DIALOGUE_DECONNEXION = "reglages_dialogue_deconnexion"

    fun duree(duree: DureeMaxRecettes) = DUREE_PREFIXE + duree.name
}

/**
 * Réglages (onglet principal) : des sections qui résument leur état — Connexion (réglée ou non,
 * dépôt, tablette), Import du catalogue (articles, dernier import), Apparence (thème et couleur en
 * vigueur), qui ouvrent leur écran ; Recettes (durée maximale d'une consultation), qui se règle
 * dans un dialogue ; À propos (version).
 *
 * En mode Odoo (TASK-33.2), Compte Odoo (déconnexion, après confirmation) et Emplacement (qui
 * rouvre son choix) remplacent la connexion à Nirgescom.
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
        onDureeMaxRecettes = vm::definirDureeMaxRecettes,
        onChangerEmplacement = vm::changerEmplacementOdoo,
        onDeconnecter = vm::deconnecterOdoo,
    )
}

@Composable
internal fun ContenuReglages(
    resume: ResumeReglages,
    apparence: Apparence,
    onImport: () -> Unit,
    onConnexion: () -> Unit,
    onApparence: () -> Unit,
    onDureeMaxRecettes: (DureeMaxRecettes) -> Unit = {},
    onChangerEmplacement: () -> Unit = {},
    onDeconnecter: () -> Unit = {},
) {
    var choixDuree by rememberSaveable { mutableStateOf(false) }
    var confirmationDeconnexion by rememberSaveable { mutableStateOf(false) }
    if (confirmationDeconnexion) {
        DialogueDeconnexion(
            utilisateur = resume.utilisateurOdoo,
            onConfirmer = {
                confirmationDeconnexion = false
                onDeconnecter()
            },
            onFermer = { confirmationDeconnexion = false },
        )
    }
    if (choixDuree) {
        DialogueDureeMaxRecettes(
            choisie = resume.dureeMaxRecettes,
            onChoisir = {
                choixDuree = false
                onDureeMaxRecettes(it)
            },
            onFermer = { choixDuree = false },
        )
    }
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
                if (resume.modeOdoo) {
                    SectionReglage(
                        titre = "Compte Odoo",
                        resume = resumeCompteOdoo(resume),
                        icone = { Icon(Icons.Filled.Person, contentDescription = null) },
                        etat = { Pastille("Connecté", StockCollectTheme.couleursStatut.synchronisee) },
                        onClick = { confirmationDeconnexion = true },
                        chevron = false,
                        modifier = Modifier.testTag(TagsReglages.SECTION_COMPTE_ODOO),
                    )
                    SectionReglage(
                        titre = "Emplacement",
                        resume = resumeEmplacementOdoo(resume),
                        icone = { Icon(Icons.Filled.Place, contentDescription = null) },
                        onClick = onChangerEmplacement,
                        modifier = Modifier.testTag(TagsReglages.SECTION_EMPLACEMENT),
                    )
                } else SectionReglage(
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
                    titre = if (resume.modeOdoo) "Catalogue Odoo" else "Import du catalogue",
                    resume = if (resume.modeOdoo) resumeCatalogueOdoo(resume) else resumeImport(resume),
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
                // Les recettes des caisses sont propres à Nirgescom (TASK-33.3).
                if (!resume.modeOdoo) {
                    SectionReglage(
                        titre = "Recettes",
                        resume = resumeRecettes(resume.dureeMaxRecettes),
                        icone = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                        onClick = { choixDuree = true },
                        // Un dialogue s'ouvre sur place : pas de chevron, réservé aux écrans.
                        chevron = false,
                        modifier = Modifier.testTag(TagsReglages.SECTION_RECETTES),
                    )
                }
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
    chevron: Boolean = true,
    modifier: Modifier = Modifier,
) {
    ListItem(
        headlineContent = { Text(titre) },
        supportingContent = { Text(resume) },
        leadingContent = icone,
        trailingContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                etat?.invoke()
                if (chevron) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        },
        modifier = modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

/**
 * Choix de la durée maximale d'une consultation des recettes : une liste à choix unique, appliquée
 * dès le toucher (comme le choix d'un dépôt) ; seul « Annuler » ferme sans rien changer.
 */
@Composable
internal fun DialogueDureeMaxRecettes(
    choisie: DureeMaxRecettes,
    onChoisir: (DureeMaxRecettes) -> Unit,
    onFermer: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Durée maximale des recettes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Une période plus longue est refusée avant toute requête. Sans limite, une " +
                        "longue période peut être lente à charger.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(Modifier.selectableGroup()) {
                    DureeMaxRecettes.entries.forEach { duree ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = duree == choisie,
                                    role = Role.RadioButton,
                                    onClick = { onChoisir(duree) },
                                )
                                .testTag(TagsReglages.duree(duree)),
                        ) {
                            RadioButton(selected = duree == choisie, onClick = null)
                            Text(duree.libelle, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
        modifier = Modifier.testTag(TagsReglages.DIALOGUE_DUREE),
    )
}

/**
 * Confirmation de la déconnexion du compte Odoo. Rien n'est effacé : les sessions non envoyées
 * restent sur la tablette et partiront après la reconnexion.
 */
@Composable
internal fun DialogueDeconnexion(utilisateur: String, onConfirmer: () -> Unit, onFermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Se déconnecter ?") },
        text = {
            Text(
                buildString {
                    if (utilisateur.isNotBlank()) append("Le compte de $utilisateur sera déconnecté de la tablette. ")
                    append(
                        "Les sessions non envoyées restent sur la tablette : elles pourront être " +
                            "envoyées après une nouvelle connexion."
                    )
                },
            )
        },
        confirmButton = { TextButton(onClick = onConfirmer) { Text("Se déconnecter") } },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
        modifier = Modifier.testTag(TagsReglages.DIALOGUE_DECONNEXION),
    )
}

/** « Awa Diallo · awa.diallo » : le compte connecté. */
internal fun resumeCompteOdoo(r: ResumeReglages): String =
    listOf(r.utilisateurOdoo, r.loginOdoo).filter { it.isNotBlank() }.distinct().joinToString(" · ")
        .ifBlank { "Compte connecté" }

/** « WH/MAGASIN CENTRAL PF · entrepôt Magasin central ». */
internal fun resumeEmplacementOdoo(r: ResumeReglages): String = when {
    r.depot.isBlank() -> "Emplacement à choisir"
    r.entrepotOdoo.isBlank() -> r.depot
    else -> "${r.depot} · entrepôt ${r.entrepotOdoo}"
}

/** « Durée maximale d'une consultation : 3 mois », ou « sans limite ». */
internal fun resumeRecettes(duree: DureeMaxRecettes): String =
    "Durée maximale d'une consultation : ${duree.libelle.lowercase()}"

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

/** « 6325 articles · téléchargé le 16/11/2026 » : le catalogue Odoo de l'emplacement. */
internal fun resumeCatalogueOdoo(r: ResumeReglages): String =
    if (r.nbArticlesOdoo == 0) {
        "Aucun article : téléchargez le catalogue avant de compter"
    } else {
        buildString {
            append("${r.nbArticlesOdoo} articles")
            r.dernierImportOdoo?.let { append(" · téléchargé le ${DateUtils.toDisplayDate(it)}") }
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

@ApercusClairSombre
@Composable
private fun ApercuDialogueDureeMaxRecettes() {
    StockCollectTheme {
        DialogueDureeMaxRecettes(choisie = DureeMaxRecettes.TROIS_MOIS, onChoisir = {}, onFermer = {})
    }
}
