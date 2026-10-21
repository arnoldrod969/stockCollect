package com.jdcosmetics.stockcollect.ui.recettes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.JourneeRecettes
import com.jdcosmetics.stockcollect.domain.service.Montants
import com.jdcosmetics.stockcollect.domain.service.MoyenPaiement
import com.jdcosmetics.stockcollect.domain.service.PeriodeRapide
import com.jdcosmetics.stockcollect.domain.service.PeriodeRecettes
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
import java.time.LocalDate

/** Tags de test de l'écran Recettes. */
object TagsRecettes {
    const val PUCE_PERIODE_PREFIXE = "recettes_periode_"
    const val PUCE_AUTRE_PERIODE = "recettes_periode_autre"
    const val PUCE_TOUTES_CAISSES = "recettes_caisse_toutes"
    const val PUCE_CAISSE_PREFIXE = "recettes_caisse_"
    const val CHIFFRE_TOTAL = "recettes_chiffre_total"
    const val TOTAUX = "recettes_totaux"
    const val JOUR = "recettes_jour"
    const val LIGNE = "recettes_ligne"
    const val VIDE = "recettes_vide"
    const val CHARGEMENT = "recettes_chargement"
    const val LISTE = "recettes_liste"
    const val NON_CONFIGURE = "recettes_non_configure"

    fun pucePeriode(rapide: PeriodeRapide) = PUCE_PERIODE_PREFIXE + rapide.name
    fun puceCaisse(code: String) = PUCE_CAISSE_PREFIXE + code
}

/** Largeur de lecture de la liste sur téléphone (sur tablette : 40 % filtres et totaux, 60 % liste). */
private val LARGEUR_LISTE = 720.dp

/**
 * Recettes des caisses (TASK-26) : consultation **en ligne** de `GET /recettes`, rien n'est gardé.
 * Période courte par défaut (7 jours), raccourcis et période libre, filtre par caisse local,
 * totaux par moyen de paiement puis la liste jour par jour.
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
    onOublierRefusPeriode: () -> Unit = {},
    windowInsetsBandeau: WindowInsets? = null,
) {
    val recettes = (etat.resultat as? ResultatRecettes.Succes)?.recettes
    val selection = remember(recettes, etat.caisse) { recettes?.selection(etat.caisse?.code) }
    val caisses = remember(recettes, etat.caisse) {
        RecettesEnLigne.caissesProposees(recettes?.caisses.orEmpty(), etat.caisse)
    }
    var choixPeriode by rememberSaveable { mutableStateOf(false) }
    if (choixPeriode) {
        DialogueChoixPeriode(
            periode = etat.periode,
            aujourdhui = etat.aujourdhui,
            onChoisir = { du, au ->
                choixPeriode = false
                onPeriode(du, au)
            },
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
                    onPeriodeRapide = onPeriodeRapide,
                    onAutrePeriode = { choixPeriode = true },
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
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp),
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
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 16.dp),
                    modifier = Modifier
                        .widthIn(max = LARGEUR_LISTE)
                        .fillMaxSize()
                        .testTag(TagsRecettes.LISTE),
                ) {
                    item(key = "filtres") {
                        Column(Modifier.padding(top = 12.dp)) { filtres() }
                    }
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

// ---- Filtres -------------------------------------------------------------------------------

/** Période (raccourcis, période libre) puis caisse (« Toutes » et les caisses de la période). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltresRecettes(
    etat: EtatRecettes,
    caisses: List<CaisseRecettes>,
    onPeriodeRapide: (PeriodeRapide) -> Unit,
    onAutrePeriode: () -> Unit,
    onCaisse: (CaisseRecettes?) -> Unit,
    onOublierRefusPeriode: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        TitreFiltre("Période")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            PeriodeRapide.entries.forEach { rapide ->
                Puce(
                    libelle = rapide.libelle,
                    choisie = etat.rapide == rapide,
                    modifier = Modifier.testTag(TagsRecettes.pucePeriode(rapide)),
                ) { onPeriodeRapide(rapide) }
            }
            val libre = etat.rapide == null
            FilterChip(
                selected = libre,
                onClick = onAutrePeriode,
                label = {
                    Text(
                        if (libre) RecettesEnLigne.descriptionPeriode(etat.periode, etat.aujourdhui) else "Autre période",
                        maxLines = 1,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.DateRange, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                },
                modifier = Modifier.testTag(TagsRecettes.PUCE_AUTRE_PERIODE),
            )
        }
        val refus = etat.refusPeriode
        if (refus != null) {
            MessageErreur(
                titre = "Période refusée",
                message = refus,
                libelleAction = "OK",
                onAction = onOublierRefusPeriode,
                modifier = Modifier.padding(vertical = 4.dp),
            )
        }
        if (caisses.isNotEmpty()) {
            TitreFiltre("Caisse", Modifier.padding(top = 8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Puce(
                    libelle = "Toutes",
                    choisie = etat.caisse == null,
                    modifier = Modifier.testTag(TagsRecettes.PUCE_TOUTES_CAISSES),
                ) { onCaisse(null) }
                caisses.forEach { caisse ->
                    Puce(
                        libelle = caisse.libelle,
                        choisie = etat.caisse?.code == caisse.code,
                        modifier = Modifier.testTag(TagsRecettes.puceCaisse(caisse.code)),
                    ) { onCaisse(caisse) }
                }
            }
        }
    }
}

@Composable
private fun TitreFiltre(texte: String, modifier: Modifier = Modifier) {
    Text(
        text = texte,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun Puce(libelle: String, choisie: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilterChip(
        selected = choisie,
        onClick = onClick,
        label = { Text(libelle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = if (choisie) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
        modifier = modifier,
    )
}

/**
 * Période libre : le `DateRangePicker` Material, jours futurs exclus. Une seule date touchée vaut
 * une journée. L'API expérimentale reste confinée à cette fonction privée.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogueChoixPeriode(
    periode: PeriodeRecettes,
    aujourdhui: LocalDate,
    onChoisir: (du: LocalDate, au: LocalDate) -> Unit,
    onFermer: () -> Unit,
) {
    val limite = RecettesEnLigne.millisUtc(aujourdhui)
    val etat = rememberDateRangePickerState(
        initialSelectedStartDateMillis = RecettesEnLigne.millisUtc(periode.du),
        initialSelectedEndDateMillis = RecettesEnLigne.millisUtc(periode.au),
        initialDisplayedMonthMillis = RecettesEnLigne.millisUtc(periode.au),
        yearRange = ANNEE_MIN..aujourdhui.year,
        selectableDates = remember(limite) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= limite
                override fun isSelectableYear(year: Int): Boolean = year <= aujourdhui.year
            }
        },
    )
    val debut = etat.selectedStartDateMillis
    val fin = etat.selectedEndDateMillis
    DatePickerDialog(
        onDismissRequest = onFermer,
        confirmButton = {
            TextButton(
                enabled = debut != null,
                onClick = {
                    if (debut != null) {
                        onChoisir(RecettesEnLigne.dateUtc(debut), RecettesEnLigne.dateUtc(fin ?: debut))
                    }
                },
            ) { Text("Valider") }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    ) {
        DateRangePicker(
            state = etat,
            title = {
                Text(
                    "Période des recettes",
                    modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                )
            },
            modifier = Modifier.weight(1f),
        )
    }
}

/** Les recettes de Nirgescom commencent en 2023 ; un peu de marge avant. */
private const val ANNEE_MIN = 2020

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
