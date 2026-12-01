package com.jdcosmetics.stockcollect.ui.recettes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.domain.service.CaisseMontant
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.DureeMaxRecettes
import com.jdcosmetics.stockcollect.domain.service.FiltresRecettes
import com.jdcosmetics.stockcollect.domain.service.JourneeRecettes
import com.jdcosmetics.stockcollect.domain.service.Montants
import com.jdcosmetics.stockcollect.domain.service.MoyenPaiement
import com.jdcosmetics.stockcollect.domain.service.PeriodeRapide
import com.jdcosmetics.stockcollect.domain.service.RecetteCaisse
import com.jdcosmetics.stockcollect.domain.service.RecettesConsultees
import com.jdcosmetics.stockcollect.domain.service.RecettesEnLigne
import com.jdcosmetics.stockcollect.domain.service.ResultatRecettes
import com.jdcosmetics.stockcollect.domain.service.SelectionRecettes
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauDefaults
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.composants.rememberRepliBandeau
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.FormatUtils
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Tags de test de l'écran Recettes. */
object TagsRecettes {
    // Période
    const val PERIODE_PRECEDENTE = "recettes_periode_precedente"
    const val PERIODE_SUIVANTE = "recettes_periode_suivante"
    const val PERIODE_LIBELLE = "recettes_periode_libelle"
    const val HORS_LIMITE = "recettes_hors_limite"
    const val FEUILLE_PERIODE = "recettes_feuille_periode"
    const val RACCOURCI_PREFIXE = "recettes_raccourci_"
    const val CHAMP_DU = "recettes_champ_du"
    const val CHAMP_AU = "recettes_champ_au"
    const val ERREUR_DATES = "recettes_erreur_dates"
    const val APPLIQUER = "recettes_appliquer"

    // Caisse
    const val CHAMP_CAISSE = "recettes_champ_caisse"
    const val CAISSE_TOUTES = "recettes_caisse_toutes"
    const val CAISSE_PREFIXE = "recettes_caisse_"
    const val RECENTE_PREFIXE = "recettes_caisse_recente_"
    const val TITRE_RECENTES = "recettes_titre_recentes"
    const val AUCUNE_CAISSE = "recettes_aucune_caisse"

    // Contenu
    const val CHIFFRE_TOTAL = "recettes_chiffre_total"
    const val TOTAUX = "recettes_totaux"
    const val JOUR = "recettes_jour"
    const val LIGNE = "recettes_ligne"
    const val VIDE = "recettes_vide"
    const val CHARGEMENT = "recettes_chargement"
    const val LISTE = "recettes_liste"
    const val NON_CONFIGURE = "recettes_non_configure"

    fun raccourci(rapide: PeriodeRapide) = RACCOURCI_PREFIXE + rapide.name
    fun caisse(code: String) = CAISSE_PREFIXE + code
    fun recente(code: String) = RECENTE_PREFIXE + code
}

/** Largeur de lecture de la liste sur téléphone (sur tablette : 40 % filtres et totaux, 60 % liste). */
private val LARGEUR_LISTE = 720.dp

/** Hauteur du menu des caisses : un peu moins de six lignes, le reste défile. */
private val HAUTEUR_MENU_CAISSES = 360.dp

/**
 * Recettes des caisses (TASK-26) : consultation **en ligne** de `GET /recettes`, rien n'est gardé.
 * Sous le bandeau, deux filtres compacts (TASK-27) : la période (‹ libellé ›, feuille de
 * raccourcis et de dates précises) et la caisse (liste déroulante avec recherche, filtre local) ;
 * puis les totaux par moyen de paiement et la liste jour par jour.
 */
@Composable
fun EcranRecettes(
    onRetour: () -> Unit,
    onConnexion: () -> Unit,
    vm: RecettesViewModel = hiltViewModel(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.rafraichir() }
    val etat by vm.etat.observeAsState(vm.etat.value!!)
    ContenuRecettes(
        etat = etat,
        onRetour = onRetour,
        onConnexion = onConnexion,
        onPeriodeRapide = vm::choisirPeriodeRapide,
        onPeriode = vm::choisirPeriode,
        onDecaler = vm::decaler,
        onCaisse = vm::choisirCaisse,
        onActualiser = vm::actualiser,
        onOublierRefusPeriode = vm::oublierRefusPeriode,
    )
}

/** L'écran sans ViewModel : tout vient de [etat] (aperçus, tests d'interface). */
@Composable
internal fun ContenuRecettes(
    etat: EtatRecettes,
    onRetour: () -> Unit,
    onConnexion: () -> Unit,
    onPeriodeRapide: (PeriodeRapide) -> Unit,
    onPeriode: (du: LocalDate, au: LocalDate) -> Unit,
    onCaisse: (CaisseRecettes?) -> Unit,
    onActualiser: () -> Unit,
    onDecaler: (sens: Int) -> Unit = {},
    onOublierRefusPeriode: () -> Unit = {},
    windowInsetsBandeau: WindowInsets? = null,
) {
    val recettes = (etat.resultat as? ResultatRecettes.Succes)?.recettes
    val selection = remember(recettes, etat.caisse) { recettes?.selection(etat.caisse?.code) }
    val caisses = remember(recettes, etat.caisse) {
        FiltresRecettes.caissesParMontant(recettes?.lignes.orEmpty(), etat.caisse)
    }
    var choixPeriode by rememberSaveable { mutableStateOf(false) }
    if (choixPeriode) {
        FeuillePeriode(
            etat = etat,
            onRaccourci = onPeriodeRapide,
            onDates = onPeriode,
            onFermer = { choixPeriode = false },
        )
    }
    val repli = rememberRepliBandeau()
    Scaffold(
        modifier = Modifier.nestedScroll(repli.nestedScrollConnection),
        topBar = {
            BandeauEntete(
                titre = "Recettes",
                sousTitre = RecettesEnLigne.contexte(etat.periode, etat.caisse, etat.aujourdhui),
                onRetour = onRetour,
                actions = {
                    if (etat.configure) {
                        IconButton(onClick = onActualiser, enabled = !etat.enCours) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Actualiser")
                        }
                    }
                },
                chiffreCle = if (selection != null) {
                    {
                        ChiffreCle(
                            valeur = FormatUtils.formatMontant(selection.totaux.total),
                            libelle = "FCFA",
                            modifier = Modifier.testTag(TagsRecettes.CHIFFRE_TOTAL),
                        )
                    }
                } else {
                    null
                },
                repli = repli,
                windowInsets = windowInsetsBandeau ?: BandeauDefaults.windowInsets,
            )
        },
    ) { marges ->
        BoxWithConstraints(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges),
        ) {
            val filtres: @Composable () -> Unit = {
                FiltresRecettes(
                    etat = etat,
                    caisses = caisses,
                    onOuvrirPeriode = { choixPeriode = true },
                    onDecaler = onDecaler,
                    onCaisse = onCaisse,
                    onOublierRefusPeriode = onOublierRefusPeriode,
                )
            }
            if (!etat.configure) {
                Column(
                    Modifier
                        .widthIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag(TagsRecettes.NON_CONFIGURE),
                ) {
                    EtatVide(
                        icone = Icons.Filled.Lock,
                        titre = "Connexion non réglée",
                        message = RecettesEnLigne.MESSAGE_NON_CONFIGURE,
                        action = {
                            Button(onClick = onConnexion, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Régler la connexion")
                            }
                        },
                    )
                }
            } else if (maxWidth >= 600.dp) {
                // Tablette : ce qui se choisit et se résume à gauche, le détail à droite.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .widthIn(max = 1180.dp)
                        .fillMaxSize(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                    ) {
                        filtres()
                        if (selection != null && !selection.estVide) {
                            CarteTotaux(selection, Modifier.padding(horizontal = 16.dp))
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
                        modifier = Modifier
                            .weight(0.6f)
                            .fillMaxHeight()
                            .testTag(TagsRecettes.LISTE),
                    ) {
                        listeRecettes(etat, selection, onActualiser)
                    }
                }
            } else {
                // Téléphone : les filtres restent sous le bandeau, totaux et journées défilent.
                Column(
                    Modifier
                        .widthIn(max = LARGEUR_LISTE)
                        .fillMaxSize(),
                ) {
                    Column(Modifier.padding(vertical = 8.dp)) { filtres() }
                    HorizontalDivider()
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag(TagsRecettes.LISTE),
                    ) {
                        if (selection != null && !selection.estVide) {
                            item(key = "totaux") {
                                CarteTotaux(selection, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
                            }
                        }
                        listeRecettes(etat, selection, onActualiser)
                    }
                }
            }
        }
    }
}

// ---- Filtres -------------------------------------------------------------------------------

/** La barre de filtres : sélecteur de période, refus éventuel, champ « Caisse ». */
@Composable
private fun FiltresRecettes(
    etat: EtatRecettes,
    caisses: List<CaisseMontant>,
    onOuvrirPeriode: () -> Unit,
    onDecaler: (Int) -> Unit,
    onCaisse: (CaisseRecettes?) -> Unit,
    onOublierRefusPeriode: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        SelecteurPeriode(etat, onOuvrirPeriode, onDecaler)
        val horsLimite = etat.horsLimite
        if (horsLimite != null) {
            Text(
                horsLimite,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .testTag(TagsRecettes.HORS_LIMITE),
            )
        }
        val refus = etat.refusPeriode
        if (refus != null) {
            MessageErreur(
                titre = "Période refusée",
                message = refus,
                libelleAction = "OK",
                onAction = onOublierRefusPeriode,
            )
        }
        ChampCaisse(
            choisie = etat.caisse,
            caisses = caisses,
            recentes = remember(etat.caissesRecentes, caisses) {
                FiltresRecettes.recentes(etat.caissesRecentes, caisses)
            },
            onCaisse = onCaisse,
        )
    }
}

/** `‹  15 – 21 oct.  ›` : les flèches décalent la période, le libellé ouvre la feuille « Période ». */
@Composable
private fun SelecteurPeriode(etat: EtatRecettes, onOuvrir: () -> Unit, onDecaler: (Int) -> Unit) {
    val libelle = FiltresRecettes.libellePeriode(etat.periode, etat.aujourdhui)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(
            onClick = { onDecaler(-1) },
            enabled = etat.precedente != null,
            modifier = Modifier.testTag(TagsRecettes.PERIODE_PRECEDENTE),
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Période précédente")
        }
        Surface(
            onClick = onOuvrir,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Période : $libelle. Changer la période" }
                .testTag(TagsRecettes.PERIODE_LIBELLE),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            ) {
                Icon(
                    Icons.Filled.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    libelle,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .weight(1f, fill = false),
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(20.dp))
            }
        }
        IconButton(
            onClick = { onDecaler(1) },
            enabled = etat.suivante != null,
            modifier = Modifier.testTag(TagsRecettes.PERIODE_SUIVANTE),
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Période suivante")
        }
    }
}

/**
 * Feuille « Période » : les raccourcis (le courant coché), puis des dates précises « Du » / « Au ».
 * L'API expérimentale de la feuille reste confinée à cette fonction privée.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeuillePeriode(
    etat: EtatRecettes,
    onRaccourci: (PeriodeRapide) -> Unit,
    onDates: (du: LocalDate, au: LocalDate) -> Unit,
    onFermer: () -> Unit,
) {
    val etatFeuille = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var du by rememberSaveable { mutableLongStateOf(etat.periode.du.toEpochDay()) }
    var au by rememberSaveable { mutableLongStateOf(etat.periode.au.toEpochDay()) }
    // Ferme la feuille puis applique le choix (sans attendre, un double appui appliquerait deux fois).
    var choisi by remember { mutableStateOf(false) }
    fun fermerPuis(action: () -> Unit) {
        if (choisi) return
        choisi = true
        scope.launch { etatFeuille.hide() }.invokeOnCompletion {
            onFermer()
            action()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = etatFeuille,
        modifier = Modifier.testTag(TagsRecettes.FEUILLE_PERIODE),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Text(
                "Période",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 8.dp)
                    .semantics { heading() },
            )
            val courant = etat.rapide
            PeriodeRapide.entries.forEach { rapide ->
                val choisie = rapide == courant
                // Un raccourci plus long que la limite réglée reste visible, désactivé, et dit pourquoi.
                val refus = FiltresRecettes.refusRaccourci(rapide, etat.aujourdhui, etat.dureeMax)
                val dates = FiltresRecettes.libellePeriode(rapide.periode(etat.aujourdhui), etat.aujourdhui, relatif = false)
                val attenue = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                ListItem(
                    headlineContent = {
                        Text(rapide.libelle, color = if (refus == null) Color.Unspecified else attenue)
                    },
                    supportingContent = {
                        Text(
                            if (refus == null) dates else "$dates · $refus",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = if (refus == null) Color.Unspecified else attenue,
                        )
                    },
                    trailingContent = if (choisie) {
                        { Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .selectable(selected = choisie, enabled = refus == null, role = Role.RadioButton) {
                            fermerPuis { onRaccourci(rapide) }
                        }
                        .padding(horizontal = 8.dp)
                        .testTag(TagsRecettes.raccourci(rapide)),
                )
            }
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            DatesPrecises(
                du = LocalDate.ofEpochDay(du),
                au = LocalDate.ofEpochDay(au),
                aujourdhui = etat.aujourdhui,
                dureeMax = etat.dureeMax,
                onDu = { du = it.toEpochDay() },
                onAu = { au = it.toEpochDay() },
                onAppliquer = {
                    val debut = LocalDate.ofEpochDay(du)
                    val fin = LocalDate.ofEpochDay(au)
                    fermerPuis { onDates(debut, fin) }
                },
                modifier = Modifier.padding(horizontal = 24.dp),
            )
        }
    }
}

/**
 * « Dates précises » : deux champs « Du » et « Au » qui ouvrent chacun un calendrier (jours futurs
 * exclus), le refus éventuel sous les champs, et « Appliquer », seul bouton plein de la feuille.
 */
@Composable
internal fun DatesPrecises(
    du: LocalDate,
    au: LocalDate,
    aujourdhui: LocalDate,
    dureeMax: DureeMaxRecettes,
    onDu: (LocalDate) -> Unit,
    onAu: (LocalDate) -> Unit,
    onAppliquer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var calendrier by rememberSaveable { mutableStateOf<String?>(null) }
    when (calendrier) {
        "du" -> DialogueDate("Du", du, aujourdhui, onChoisir = { onDu(it); calendrier = null }, onFermer = { calendrier = null })
        "au" -> DialogueDate("Au", au, aujourdhui, onChoisir = { onAu(it); calendrier = null }, onFermer = { calendrier = null })
    }
    val probleme = FiltresRecettes.validerDates(du, au, aujourdhui, dureeMax)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        Text(
            "Dates précises",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            ChampDate("Du", du, TagsRecettes.CHAMP_DU, Modifier.weight(1f)) { calendrier = "du" }
            ChampDate("Au", au, TagsRecettes.CHAMP_AU, Modifier.weight(1f)) { calendrier = "au" }
        }
        if (probleme != null) {
            Text(
                probleme,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag(TagsRecettes.ERREUR_DATES),
            )
        }
        Button(
            onClick = onAppliquer,
            enabled = probleme == null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(TagsRecettes.APPLIQUER),
        ) { Text("Appliquer") }
    }
}

/** Un champ de date en lecture seule, à l'allure d'un champ de saisie : un appui ouvre le calendrier. */
@Composable
private fun ChampDate(libelle: String, date: LocalDate, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val texte = FiltresRecettes.libelleChamp(date)
    Box(modifier) {
        OutlinedTextField(
            value = texte,
            onValueChange = {},
            enabled = false,
            singleLine = true,
            label = { Text(libelle) },
            trailingIcon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
        )
        Box(
            Modifier
                .matchParentSize()
                .padding(top = 8.dp)
                .clickable(onClickLabel = "Choisir la date", role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "$libelle : $texte" }
                .testTag(tag),
        )
    }
}

/** Le calendrier Material d'une seule date, jours futurs exclus. API expérimentale confinée ici. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogueDate(
    titre: String,
    date: LocalDate,
    aujourdhui: LocalDate,
    onChoisir: (LocalDate) -> Unit,
    onFermer: () -> Unit,
) {
    val limite = RecettesEnLigne.millisUtc(aujourdhui)
    val minimum = RecettesEnLigne.millisUtc(FiltresRecettes.DATE_MIN)
    val etat = rememberDatePickerState(
        initialSelectedDateMillis = RecettesEnLigne.millisUtc(date),
        initialDisplayedMonthMillis = RecettesEnLigne.millisUtc(date),
        yearRange = FiltresRecettes.DATE_MIN.year..aujourdhui.year,
        selectableDates = remember(limite) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis in minimum..limite
                override fun isSelectableYear(year: Int): Boolean = year <= aujourdhui.year
            }
        },
    )
    val choisie = etat.selectedDateMillis
    DatePickerDialog(
        onDismissRequest = onFermer,
        confirmButton = {
            TextButton(
                enabled = choisie != null,
                onClick = { if (choisie != null) onChoisir(RecettesEnLigne.dateUtc(choisie)) },
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    ) {
        DatePicker(
            state = etat,
            title = {
                Text(titre, modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp))
            },
        )
    }
}

/**
 * Le champ « Caisse » : une liste déroulante où l'on tape pour chercher (nom ou code, sans
 * accents ni casse). Menu : « Toutes les caisses », les récentes, puis les caisses de la période
 * de la plus grosse recette à la plus petite. Filtre local, aucun appel au serveur.
 * L'API expérimentale de la liste déroulante reste confinée à cette fonction privée.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChampCaisse(
    choisie: CaisseRecettes?,
    caisses: List<CaisseMontant>,
    recentes: List<CaisseMontant>,
    onCaisse: (CaisseRecettes?) -> Unit,
) {
    val focus = LocalFocusManager.current
    val clavier = LocalSoftwareKeyboardController.current
    var ouvert by remember { mutableStateOf(false) }
    // `null` hors saisie : le champ montre alors la caisse choisie.
    var requete by remember { mutableStateOf<String?>(null) }
    val enRecherche = !requete.isNullOrBlank()
    val trouvees = remember(caisses, recentes, requete) {
        if (enRecherche) FiltresRecettes.rechercher(caisses, recentes, requete.orEmpty()) else caisses
    }
    fun choisir(caisse: CaisseRecettes?) {
        ouvert = false
        requete = null
        focus.clearFocus()
        onCaisse(caisse)
    }
    ExposedDropdownMenuBox(
        expanded = ouvert,
        onExpandedChange = { ouvert = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = requete ?: FiltresRecettes.libelleChoix(choisie),
            onValueChange = {
                requete = it
                ouvert = true
            },
            singleLine = true,
            label = { Text("Caisse") },
            placeholder = { Text("Nom ou code de la caisse", maxLines = 1) },
            trailingIcon = {
                if (enRecherche) {
                    IconButton(onClick = { requete = "" }) {
                        Icon(Icons.Filled.Clear, contentDescription = "Effacer la recherche")
                    }
                } else {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = ouvert)
                }
            },
            keyboardOptions = KeyboardOptions(autoCorrect = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                val seule = trouvees.singleOrNull()
                if (enRecherche && seule != null) choisir(seule.caisse) else clavier?.hide()
            }),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(MenuAnchorType.PrimaryEditable)
                .onFocusChanged { etatFocus ->
                    if (etatFocus.isFocused) {
                        if (requete == null) requete = ""
                    } else {
                        requete = null
                        ouvert = false
                    }
                }
                .testTag(TagsRecettes.CHAMP_CAISSE),
        )
        ExposedDropdownMenu(
            expanded = ouvert,
            onDismissRequest = {
                ouvert = false
                focus.clearFocus()
            },
            modifier = Modifier.heightIn(max = HAUTEUR_MENU_CAISSES),
        ) {
            if (!enRecherche) {
                ElementCaisse(
                    libelle = FiltresRecettes.TOUTES_LES_CAISSES,
                    code = null,
                    montant = null,
                    choisie = choisie == null,
                    tag = TagsRecettes.CAISSE_TOUTES,
                ) { choisir(null) }
                if (recentes.isNotEmpty()) {
                    TitreMenu("Récentes", Modifier.testTag(TagsRecettes.TITRE_RECENTES))
                    recentes.forEach { r ->
                        ElementCaisse(r, choisie, TagsRecettes.recente(r.caisse.code)) { choisir(r.caisse) }
                    }
                    if (trouvees.isNotEmpty()) TitreMenu("Caisses de la période")
                }
            }
            if (trouvees.isEmpty() && enRecherche) {
                Text(
                    "Aucune caisse ne correspond",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag(TagsRecettes.AUCUNE_CAISSE),
                )
            }
            trouvees.forEach { c ->
                ElementCaisse(c, choisie, TagsRecettes.caisse(c.caisse.code)) { choisir(c.caisse) }
            }
        }
    }
}

@Composable
private fun TitreMenu(texte: String, modifier: Modifier = Modifier) {
    Text(
        texte,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
            .semantics { heading() },
    )
}

@Composable
private fun ElementCaisse(c: CaisseMontant, choisie: CaisseRecettes?, tag: String, onClick: () -> Unit) {
    ElementCaisse(
        libelle = c.caisse.libelle,
        code = c.caisse.code.takeIf { it.isNotEmpty() && it != c.caisse.libelle },
        montant = if (c.presente) FormatUtils.formatPrix(c.total) else "Aucune recette",
        choisie = choisie?.code == c.caisse.code,
        tag = tag,
        onClick = onClick,
    )
}

/** Une ligne du menu des caisses : coche, nom et code, total de la période à droite. */
@Composable
private fun ElementCaisse(
    libelle: String,
    code: String?,
    montant: String?,
    choisie: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(libelle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (code != null) {
                    Text(
                        code,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        leadingIcon = {
            if (choisie) {
                Icon(Icons.Filled.Check, contentDescription = "Choisie", tint = MaterialTheme.colorScheme.primary)
            } else {
                Spacer(Modifier.size(24.dp))
            }
        },
        trailingIcon = if (montant != null) {
            {
                Text(
                    montant,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            null
        },
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag),
    )
}

// ---- Totaux --------------------------------------------------------------------------------

/** Totaux de la sélection par moyen de paiement, puis le total et ce qu'il somme. */
@Composable
private fun CarteTotaux(selection: SelectionRecettes, modifier: Modifier = Modifier) {
    val totaux = selection.totaux
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TagsRecettes.TOTAUX),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Par moyen de paiement", style = MaterialTheme.typography.titleMedium)
            MoyenPaiement.entries.forEach { moyen ->
                LigneMontant(moyen.libelle, totaux.de(moyen), MaterialTheme.typography.bodyLarge)
            }
            HorizontalDivider()
            LigneMontant("Total", totaux.total, MaterialTheme.typography.titleMedium)
            Text(
                RecettesEnLigne.resumeSelection(selection),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LigneMontant(libelle: String, montant: Double, style: TextStyle) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Text(libelle, style = style, modifier = Modifier.weight(1f))
        Text(FormatUtils.formatPrix(montant), style = style.merge(TextStyle(fontFeatureSettings = "tnum")))
    }
}

// ---- Liste ---------------------------------------------------------------------------------

/** Chargement, échec, vide, ou les journées avec une ligne par caisse. */
private fun LazyListScope.listeRecettes(
    etat: EtatRecettes,
    selection: SelectionRecettes?,
    onActualiser: () -> Unit,
) {
    if (etat.enCours && etat.resultat != null) {
        item(key = "progression") {
            LinearProgressIndicator(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
    when (val resultat = etat.resultat) {
        null -> item(key = "chargement") { Chargement() }
        is ResultatRecettes.Echec -> item(key = "echec") {
            MessageErreur(
                titre = resultat.titre,
                message = resultat.message,
                onAction = if (resultat.reessayable) onActualiser else null,
                modifier = Modifier.padding(16.dp),
            )
        }
        // Pris en charge plus haut (écran « Connexion non réglée ») ; rien à lister.
        is ResultatRecettes.NonConfigure -> Unit
        is ResultatRecettes.Succes -> {
            if (selection == null || selection.estVide) {
                item(key = "vide") {
                    Column(Modifier.testTag(TagsRecettes.VIDE)) {
                        EtatVide(
                            icone = Icons.Filled.DateRange,
                            titre = RecettesEnLigne.MESSAGE_VIDE,
                            message = messageVide(etat),
                            action = { TextButton(onClick = onActualiser) { Text("Actualiser") } },
                        )
                    }
                }
            } else {
                selection.jours.forEach { jour ->
                    val cleJour = jour.journee?.toString() ?: "brute_${jour.journeeBrute}"
                    item(key = "jour_$cleJour") { EnteteJour(jour, etat.aujourdhui) }
                    // Clé par position : rien ne garantit une seule ligne par caisse et par jour.
                    itemsIndexed(jour.caisses, key = { i, _ -> "ligne_${cleJour}_$i" }) { _, recette ->
                        LigneCaisse(recette)
                    }
                }
            }
        }
    }
}

private fun messageVide(etat: EtatRecettes): String {
    val periode = RecettesEnLigne.descriptionPeriode(etat.periode, etat.aujourdhui)
    val caisse = etat.caisse?.let { " pour ${it.libelle}" }.orEmpty()
    return "Nirgescom n'a aucune recette $periode$caisse. Choisissez une autre période ou une autre caisse."
}

@Composable
private fun Chargement() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp)
            .testTag(TagsRecettes.CHARGEMENT),
    ) {
        CircularProgressIndicator()
        Text(
            "Lecture des recettes dans Nirgescom…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Journée et son total, toutes caisses affichées confondues. */
@Composable
private fun EnteteJour(jour: JourneeRecettes, aujourdhui: LocalDate) {
    Column(Modifier.padding(top = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) { heading() }
                .testTag(TagsRecettes.JOUR),
        ) {
            Text(
                RecettesEnLigne.libelleJour(jour, aujourdhui),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            Text(
                FormatUtils.formatPrix(jour.total.total),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            )
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
    }
}

/** Une caisse dans une journée : nom, code et moyens non nuls, total à droite. */
@Composable
private fun LigneCaisse(recette: RecetteCaisse) {
    val code = recette.codeCaisse.takeIf { it.isNotEmpty() && it != recette.libelleCaisse }
    ListItem(
        headlineContent = { Text(recette.libelleCaisse, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                listOfNotNull(code, RecettesEnLigne.detailMoyens(recette.montants)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            )
        },
        trailingContent = {
            Text(
                FormatUtils.formatPrix(recette.montants.total),
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            )
        },
        modifier = Modifier
            .testTag(TagsRecettes.LIGNE)
            .semantics(mergeDescendants = true) {},
    )
}

// ---- Aperçus -------------------------------------------------------------------------------

/** Une période de démonstration (aperçus, tests d'interface) : deux caisses sur deux journées. */
internal fun recettesDemo(aujourdhui: LocalDate): RecettesConsultees {
    fun ligne(code: String, nom: String, jour: LocalDate, especes: Double, momo: Double, om: Double) =
        RecetteCaisse(code, nom, jour, jour.toString(), Montants(especes, momo, om, 0.0, especes + momo + om))
    val hier = aujourdhui.minusDays(1)
    return RecettesConsultees(
        periode = PeriodeRapide.SEPT_JOURS.periode(aujourdhui),
        lignes = listOf(
            ligne("DEMOC1", "CAISSE DEMO CENTRE", hier, 430_375.0, 0.0, 9_500.0),
            ligne("DEMOC2", "CAISSE DEMO GARE", hier, 212_000.0, 15_000.0, 0.0),
            ligne("DEMOC1", "CAISSE DEMO CENTRE", aujourdhui, 98_250.0, 4_000.0, 0.0),
        ),
    )
}

@ApercusClairSombre
@Composable
private fun ApercuRecettes() {
    val aujourdhui = LocalDate.of(2026, 10, 21)
    StockCollectTheme {
        ContenuRecettes(
            etat = EtatRecettes.initial(configure = true, aujourdhui = aujourdhui)
                .copy(resultat = ResultatRecettes.Succes(recettesDemo(aujourdhui))),
            onRetour = {}, onConnexion = {}, onPeriodeRapide = {}, onPeriode = { _, _ -> },
            onCaisse = {}, onActualiser = {}, windowInsetsBandeau = WindowInsets(0),
        )
    }
}
