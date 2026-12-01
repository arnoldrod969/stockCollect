package com.jdcosmetics.stockcollect.ui.import_catalogue

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.domain.service.AnalyseCatalogue
import com.jdcosmetics.stockcollect.domain.service.ImportResult
import com.jdcosmetics.stockcollect.domain.service.ResolutionConflit
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.parametres.LARGEUR_CONTENU
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.DateUtils
import kotlinx.coroutines.launch

/** Tags de test de l'écran d'import. */
object TagsImport {
    const val LISTE = "import_liste"
    const val TITRE_ECARTES = "import_titre_ecartes"
    const val CARTE_ODOO = "import_carte_odoo"
    const val PROVENANCE_ODOO = "import_provenance_odoo"
}

/**
 * Import du catalogue, en deux étapes visibles :
 *
 * 1. **Catalogue** — fichier CSV (sélecteur de documents) ou Nirgescom quand la connexion est
 *    réglée. Remplacer un catalogue existant se confirme. Les conflits de codes-barres se
 *    tranchent dans un dialogue qui ne se ferme que par un des trois choix ; rien n'est écrit
 *    avant.
 * 2. **Codes-barres secondaires** — CSV ou Nirgescom, inactifs tant qu'aucun article n'est en base.
 *
 * Un seul import à la fois (`ImportCatalogueViewModel.importEnCours`). Chaque import terminé laisse
 * un **rapport complet** dans l'écran, jusqu'à ce qu'on le ferme : résumé, lignes en erreur, et à
 * part les codes-barres écartés, listés en entier avec le conseil (TASK-21).
 */
@Composable
fun EcranImport(
    onRetour: () -> Unit,
    onConnexion: () -> Unit,
    vm: ImportCatalogueViewModel = hiltViewModel(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.rafraichirConfiguration() }

    val nbArticles by vm.nbArticles.observeAsState(0)
    val nbCodesBarres by vm.nbCorrespondances.observeAsState(0)
    val dernierImport by vm.dernierImport.observeAsState()
    val configure by vm.nirgescomConfigure.observeAsState(false)
    val serveurOdoo by vm.serveurOdoo.observeAsState(false)
    val nbArticlesOdoo by vm.nbArticlesOdoo.observeAsState(0)
    val provenanceOdoo by vm.provenanceOdoo.observeAsState()
    val catalogue by vm.catalogueState.observeAsState(ImportUiState.Idle)
    val codesBarres by vm.correspondanceState.observeAsState(ImportUiState.Idle)

    val hote = remember { SnackbarHostState() }
    val portee = rememberCoroutineScope()

    // Fichier choisi en attente de la confirmation « Remplacer le catalogue ? ».
    var fichierAConfirmer by rememberSaveable { mutableStateOf<Uri?>(null) }
    var confirmerNirgescom by rememberSaveable { mutableStateOf(false) }

    val choisirCatalogue = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (nbArticles > 0) fichierAConfirmer = uri else vm.importerCatalogue(uri)
        }
    }
    val choisirCodesBarres = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importerCorrespondance(uri)
    }

    fichierAConfirmer?.let { uri ->
        AlertDialog(
            onDismissRequest = { fichierAConfirmer = null },
            title = { Text("Remplacer le catalogue ?") },
            text = {
                Text("Les $nbArticles articles actuels seront remplacés par ceux du fichier. Les sessions déjà collectées, elles, ne changent pas.")
            },
            confirmButton = {
                TextButton(onClick = {
                    fichierAConfirmer = null
                    vm.importerCatalogue(uri)
                }) { Text("Remplacer le catalogue") }
            },
            dismissButton = { TextButton(onClick = { fichierAConfirmer = null }) { Text("Annuler") } },
        )
    }
    if (confirmerNirgescom) {
        AlertDialog(
            onDismissRequest = { confirmerNirgescom = false },
            title = { Text("Mettre à jour le catalogue ?") },
            text = {
                // Le dépôt est nommé : Nirgescom renvoie l'assortiment du dépôt de la clé.
                Text(
                    "Les articles du dépôt « ${vm.magasinConfigure} » vont être demandés à Nirgescom et " +
                        "remplaceront ceux de la tablette. Les quantités de référence actuelles sont " +
                        "conservées, et les sessions déjà collectées ne changent pas.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmerNirgescom = false
                    vm.importerCatalogueNirgescom()
                }) { Text("Mettre à jour") }
            },
            dismissButton = { TextButton(onClick = { confirmerNirgescom = false }) { Text("Annuler") } },
        )
    }
    (catalogue as? ImportUiState.ConflitsDetectes)?.let { conflits ->
        DialogueConflits(
            analyse = conflits.analyse,
            onResoudre = vm::resoudreConflits,
            onAnnuler = {
                vm.annulerImport()
                portee.launch { hote.showSnackbar("Import annulé : le catalogue n'a pas changé.") }
            },
        )
    }

    ContenuImport(
        nbArticles = nbArticles,
        nbCodesBarres = nbCodesBarres,
        dernierImport = dernierImport,
        nirgescomConfigure = configure,
        catalogue = catalogue,
        codesBarres = codesBarres,
        hote = hote,
        onRetour = onRetour,
        onConnexion = onConnexion,
        onCatalogueFichier = { choisirCatalogue.launch(arrayOf("*/*")) },
        onCatalogueNirgescom = {
            if (nbArticles > 0) confirmerNirgescom = true else vm.importerCatalogueNirgescom()
        },
        // Pas de confirmation, comme avant : l'avertissement de l'étape suffit, et une réponse
        // vide de Nirgescom ne remplace rien.
        onCodesBarresFichier = { choisirCodesBarres.launch(arrayOf("*/*")) },
        onCodesBarresNirgescom = vm::importerCodesBarresNirgescom,
        onFermerRapport = { etape ->
            if (etape == EtapeImport.CATALOGUE) vm.resetCatalogueState() else vm.resetCorrespondanceState()
        },
        serveurOdoo = serveurOdoo,
        nbArticlesOdoo = nbArticlesOdoo,
        onCatalogueOdoo = vm::importerCatalogueOdoo,
        provenanceOdoo = provenanceOdoo,
    )
}

/** L'écran d'import sans ViewModel (aperçus, tests). */
@Composable
fun ContenuImport(
    nbArticles: Int,
    nbCodesBarres: Int,
    dernierImport: String?,
    nirgescomConfigure: Boolean,
    catalogue: ImportUiState,
    codesBarres: ImportUiState,
    hote: SnackbarHostState,
    onRetour: () -> Unit,
    onConnexion: () -> Unit,
    onCatalogueFichier: () -> Unit,
    onCatalogueNirgescom: () -> Unit,
    onCodesBarresFichier: () -> Unit,
    onCodesBarresNirgescom: () -> Unit,
    onFermerRapport: (EtapeImport) -> Unit,
    serveurOdoo: Boolean = false,
    nbArticlesOdoo: Int = 0,
    onCatalogueOdoo: () -> Unit = {},
    provenanceOdoo: String? = null,
) {
    // Un seul import à la fois, quel qu'il soit : même règle que ImportCatalogueViewModel.importEnCours,
    // relue ici depuis les états observés pour que les boutons suivent.
    val enCours = catalogue is ImportUiState.Loading || codesBarres is ImportUiState.Loading ||
        catalogue is ImportUiState.ConflitsDetectes
    val rapportCatalogue = remember(catalogue) { RapportImport.depuis(catalogue, EtapeImport.CATALOGUE) }
    val rapportCodesBarres = remember(codesBarres) { RapportImport.depuis(codesBarres, EtapeImport.CODES_BARRES) }
    val elementsCatalogue = remember(rapportCatalogue) { rapportCatalogue?.elements().orEmpty() }
    val elementsCodesBarres = remember(rapportCodesBarres) { rapportCodesBarres?.elements().orEmpty() }

    // Un rapport qui arrive est amené à l'écran : sur téléphone, il naît sous les deux étapes.
    val liste = rememberLazyListState()
    // En mode Odoo, seule la carte du catalogue Odoo : ni fichier CSV ni Nirgescom (TASK-33.3).
    val nbEtapes = if (serveurOdoo) 1 else NB_ETAPES
    LaunchedEffect(rapportCatalogue) {
        if (rapportCatalogue != null) liste.animateScrollToItem(nbEtapes)
    }
    LaunchedEffect(rapportCodesBarres) {
        if (rapportCodesBarres != null) liste.animateScrollToItem(nbEtapes + elementsCatalogue.size)
    }

    Scaffold(
        topBar = {
            BandeauEntete(
                titre = if (serveurOdoo) "Catalogue Odoo" else "Import du catalogue",
                sousTitre = "Réglages",
                onRetour = onRetour,
                chiffreCle = {
                    val nb = if (serveurOdoo) nbArticlesOdoo else nbArticles
                    ChiffreCle("$nb", if (nb > 1) "articles" else "article")
                },
            )
        },
        snackbarHost = { SnackbarHost(hote) },
    ) { marges ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges),
        ) {
            LazyColumn(
                state = liste,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = LARGEUR_CONTENU)
                    .fillMaxSize()
                    .testTag(TagsImport.LISTE),
            ) {
                if (serveurOdoo) {
                    item(key = "etape_odoo") {
                        CarteCatalogueOdoo(
                            nbArticlesOdoo = nbArticlesOdoo,
                            provenance = provenanceOdoo,
                            enCours = catalogue is ImportUiState.Loading,
                            actif = !enCours,
                            onOdoo = onCatalogueOdoo,
                        )
                    }
                } else {
                    etapesNirgescom(
                        nbArticles, nbCodesBarres, dernierImport, nirgescomConfigure, catalogue, codesBarres,
                        enCours, onConnexion, onCatalogueFichier, onCatalogueNirgescom, onCodesBarresFichier,
                        onCodesBarresNirgescom,
                    )
                }
                elementsRapport(elementsCatalogue, onFermerRapport)
                elementsRapport(elementsCodesBarres, onFermerRapport)
            }
        }
    }
}

/** Les deux étapes du catalogue Nirgescom : fichier CSV ou mise à jour depuis le serveur. */
private fun androidx.compose.foundation.lazy.LazyListScope.etapesNirgescom(
    nbArticles: Int,
    nbCodesBarres: Int,
    dernierImport: String?,
    nirgescomConfigure: Boolean,
    catalogue: ImportUiState,
    codesBarres: ImportUiState,
    enCours: Boolean,
    onConnexion: () -> Unit,
    onCatalogueFichier: () -> Unit,
    onCatalogueNirgescom: () -> Unit,
    onCodesBarresFichier: () -> Unit,
    onCodesBarresNirgescom: () -> Unit,
) {
                item(key = "etape_catalogue") {
                    CarteEtape(
                        titre = "Étape 1 · Catalogue",
                        etat = if (nbArticles == 0) "Aucun article sur la tablette" else buildString {
                            append("$nbArticles articles")
                            dernierImport?.let { append(" · importé le ${DateUtils.toDisplayDate(it)}") }
                        },
                        explication = "Fichier CSV sans ligne d'en-tête (code produit, code-barres, …, nom, quantité, prix), " +
                            "ou les articles de votre dépôt dans Nirgescom.",
                        enCours = catalogue is ImportUiState.Loading,
                        libelleEnCours = "Lecture et vérification du catalogue…",
                        actif = !enCours,
                        nirgescomConfigure = nirgescomConfigure,
                        onFichier = onCatalogueFichier,
                        onNirgescom = onCatalogueNirgescom,
                        onConnexion = onConnexion,
                    )
                }
                item(key = "etape_codes_barres") {
                    CarteEtape(
                        titre = "Étape 2 · Codes-barres secondaires",
                        etat = "$nbCodesBarres codes-barres secondaires",
                        explication = if (nbArticles > 0) {
                            "Fichier CSV (code-barres, code produit) ou Nirgescom. L'import remplace toutes les correspondances existantes."
                        } else {
                            "Importez d'abord le catalogue : les codes-barres se rattachent à des articles, il en faut sur la tablette."
                        },
                        enCours = codesBarres is ImportUiState.Loading,
                        libelleEnCours = "Import des codes-barres…",
                        actif = !enCours && nbArticles > 0,
                        nirgescomConfigure = nirgescomConfigure,
                        onFichier = onCodesBarresFichier,
                        onNirgescom = onCodesBarresNirgescom,
                        onConnexion = onConnexion,
                    )
                }
}

/**
 * Le catalogue Odoo (TASK-32), gardé à part du catalogue Nirgescom : ni fichier ni arbitrage, l'id
 * Odoo étant unique ; la mise à jour remplace tout.
 */
@Composable
private fun CarteCatalogueOdoo(
    nbArticlesOdoo: Int,
    provenance: String?,
    enCours: Boolean,
    actif: Boolean,
    onOdoo: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth().testTag(TagsImport.CARTE_ODOO)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Text("Catalogue Odoo", style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(
                if (nbArticlesOdoo == 0) "Aucun article Odoo sur la tablette" else "$nbArticlesOdoo articles Odoo",
                style = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontFeatureSettings = "tnum")),
            )
            // Provenance des lots et du stock (TASK-33.4) : de quand date ce que la tablette sait.
            if (nbArticlesOdoo > 0 && provenance != null) {
                Text(
                    provenance,
                    style = MaterialTheme.typography.bodyMedium.merge(TextStyle(fontFeatureSettings = "tnum")),
                    modifier = Modifier.testTag(TagsImport.PROVENANCE_ODOO),
                )
            }
            Text(
                "Les articles stockables d'Odoo, avec le stock et les lots de votre emplacement tels " +
                    "qu'Odoo les avait au téléchargement. La mise à jour remplace entièrement le " +
                    "catalogue de la tablette ; les sessions déjà collectées ne changent pas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (enCours) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Téléchargement du catalogue Odoo…", style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(
                onClick = onOdoo,
                enabled = actif,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(top = 4.dp),
            ) { Text("Mettre à jour depuis Odoo") }
        }
    }
}

/** Nombre d'éléments de liste avant le premier rapport (les deux cartes d'étape). */
private const val NB_ETAPES = 2

@Composable
private fun CarteEtape(
    titre: String,
    etat: String,
    explication: String,
    enCours: Boolean,
    libelleEnCours: String,
    actif: Boolean,
    nirgescomConfigure: Boolean,
    onFichier: () -> Unit,
    onNirgescom: () -> Unit,
    onConnexion: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
            Text(titre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(
                etat,
                style = MaterialTheme.typography.bodyLarge.merge(TextStyle(fontFeatureSettings = "tnum")),
            )
            Text(explication, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (enCours) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(libelleEnCours, style = MaterialTheme.typography.bodySmall)
                }
            }
            Button(
                onClick = onFichier,
                enabled = actif,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(top = 4.dp),
            ) { Text("Choisir un fichier CSV") }
            if (nirgescomConfigure) {
                FilledTonalButton(
                    onClick = onNirgescom,
                    enabled = actif,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) { Text("Mettre à jour depuis Nirgescom") }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Mise à jour depuis Nirgescom : réglez d'abord la connexion.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onConnexion) { Text("Régler") }
                }
            }
        }
    }
}

/** Les éléments d'un rapport mis à plat, dans la liste de l'écran. */
private fun androidx.compose.foundation.lazy.LazyListScope.elementsRapport(
    elements: List<ElementRapport>,
    onFermer: (EtapeImport) -> Unit,
) {
    items(elements, key = { it.cle }) { element ->
        when (element) {
            is ElementRapport.Entete -> EnteteRapport(element.rapport, onFermer = { onFermer(element.rapport.etape) })
            is ElementRapport.TitreErreurs -> TitreRapport("Détail ligne à ligne (${element.nombre})")
            is ElementRapport.TitreEcartes -> Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.testTag(TagsImport.TITRE_ECARTES),
            ) {
                TitreRapport("Codes-barres écartés (${element.nombre})")
                Text(element.conseil, style = MaterialTheme.typography.bodyMedium)
            }
            is ElementRapport.Ligne -> Column {
                Text(
                    element.texte,
                    style = MaterialTheme.typography.bodyMedium.merge(TextStyle(fontFeatureSettings = "tnum")),
                    modifier = Modifier.padding(vertical = 4.dp),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun TitreRapport(texte: String) {
    Text(
        texte,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = 12.dp)
            .semantics { heading() },
    )
}

/**
 * Tête d'un rapport : titre et résumé, en conteneur d'erreur pour un import refusé. Reste affichée
 * jusqu'à « Fermer le rapport » ; annoncée par TalkBack dès son arrivée.
 */
@Composable
private fun EnteteRapport(rapport: RapportImport, onFermer: () -> Unit) {
    val conteneur = if (rapport.reussi) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer
    val contenu = if (rapport.reussi) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
    Surface(
        color = conteneur,
        contentColor = contenu,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(end = 8.dp)) {
                Icon(
                    if (rapport.reussi) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(rapport.titre, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                    Text(rapport.resume, style = MaterialTheme.typography.bodyMedium)
                }
            }
            TextButton(onClick = onFermer, modifier = Modifier.align(Alignment.End)) {
                Text("Fermer le rapport", color = contenu)
            }
        }
    }
}

/**
 * Arbitrage des conflits de codes-barres (règle : un code-barres = un article). Rien n'est
 * encore écrit ; seul un des trois choix ferme le dialogue (ni le retour ni un toucher à côté).
 *
 * Le détail défile **au-dessus** des boutons, toujours visibles : avec les 9 conflits du
 * catalogue réel, l'ancien dialogue chassait ses boutons de l'écran.
 */
@Composable
internal fun DialogueConflits(
    analyse: AnalyseCatalogue,
    onResoudre: (ResolutionConflit) -> Unit,
    onAnnuler: () -> Unit,
) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false, usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 560.dp),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Codes-barres en conflit", style = MaterialTheme.typography.headlineSmall)
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(analyse.resumeConflits().trimEnd(), style = MaterialTheme.typography.bodyMedium)
                    analyse.detailDecisif().forEach { ligne ->
                        Text(ligne, style = MaterialTheme.typography.bodySmall)
                    }
                    analyse.resumeCorrespondancesRetirees()?.let { info ->
                        // Information, pas une question : le catalogue l'emporte quel que soit le choix.
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(info, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (analyse.correspondancesRetirees.size > 1) {
                            analyse.correspondancesRetirees.forEach {
                                Text(it.libelle(), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    Text("Que faire ?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoixConflit(
                        explication = "Les articles écartés restent trouvables par recherche et comptables, sans pouvoir être scannés.",
                    ) {
                        Button(
                            onClick = { onResoudre(ResolutionConflit.IMPORTER_SANS_CODE_BARRE) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Importer sans code-barres") }
                    }
                    ChoixConflit(explication = "Les articles écartés n'entrent pas ; le reste du catalogue passe.") {
                        OutlinedButton(
                            onClick = { onResoudre(ResolutionConflit.IGNORER_ARTICLES) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Ignorer ces articles") }
                    }
                    TextButton(
                        onClick = onAnnuler,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Annuler l'import") }
                }
            }
        }
    }
}

@Composable
private fun ChoixConflit(explication: String, bouton: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        bouton()
        Text(
            explication,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@ApercusClairSombre
@Composable
private fun ApercuImportRapport() {
    StockCollectTheme {
        ContenuImport(
            nbArticles = 11042,
            nbCodesBarres = 266,
            dernierImport = "2026-10-20T08:30:00",
            nirgescomConfigure = true,
            catalogue = ImportUiState.Idle,
            codesBarres = ImportUiState.Message(
                titre = "Codes-barres non mis à jour",
                message = "Trop de lignes refusées.",
                ecartes = listOf(
                    ImportResult.libelleEcarte("6001234567890", "1001010033"),
                    ImportResult.libelleEcarte("6009876543210", "1002000118"),
                ),
                refus = true,
            ),
            hote = remember { SnackbarHostState() },
            onRetour = {}, onConnexion = {},
            onCatalogueFichier = {}, onCatalogueNirgescom = {},
            onCodesBarresFichier = {}, onCodesBarresNirgescom = {},
            onFermerRapport = {},
        )
    }
}
