package com.jdcosmetics.stockcollect.ui.detail

import com.jdcosmetics.stockcollect.ui.composants.libelleStatut
import com.jdcosmetics.stockcollect.ui.composants.PastilleSession
import com.jdcosmetics.stockcollect.ui.session.mentionEnvoi
import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.domain.service.LignesOdoo
import com.jdcosmetics.stockcollect.ui.session.ValeursOdooLigne
import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.jdcosmetics.stockcollect.ui.session.formatUnites
import com.jdcosmetics.stockcollect.ui.session.libelleUnites
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.totalIndicatif
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.PastilleEnvoi
import com.jdcosmetics.stockcollect.ui.composants.PastilleStatut
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.ui.composants.libelleStatutSession
import com.jdcosmetics.stockcollect.ui.composants.rememberRepliBandeau
import com.jdcosmetics.stockcollect.ui.detail.PresentationDetail.ActionEnvoi
import com.jdcosmetics.stockcollect.ui.export.ExportUiState
import com.jdcosmetics.stockcollect.ui.export.ExportViewModel
import com.jdcosmetics.stockcollect.ui.historique.PresentationSessions.pluriel
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.util.FormatUtils

/** Tags de test de l'écran Détail. */
object TagsDetail {
    const val ENVOYER = "detail_envoyer"
    const val EXPORTER = "detail_exporter"
    const val ETAT_NIRGESCOM = "detail_etat_nirgescom"
    const val MESSAGE = "detail_message"
    const val ABANDON = "detail_abandon"
    const val INVENTAIRE_FERME = "detail_inventaire_ferme"
}

/**
 * Détail d'une session clôturée ou exportée : en-tête en lecture seule, toutes les lignes, et en
 * bas les actions — envoyer (ou renvoyer) à Nirgescom, consulter l'état côté Nirgescom, exporter
 * en CSV **directement** par le dialogue d'enregistrement du système (l'ancien écran Export
 * intermédiaire n'existe plus dans la navigation).
 *
 * Un brouillon ne s'ouvre pas ici mais dans la Saisie (`PresentationSessions.routeOuverture`) ;
 * s'il y arrive quand même (route périmée), l'écran propose de le reprendre.
 */
@Composable
fun EcranDetail(
    idSession: Long,
    onRetour: () -> Unit,
    onReprendreSaisie: (idSession: Long) -> Unit,
    viewModel: DetailSessionViewModel = hiltViewModel(),
    exportViewModel: ExportViewModel = hiltViewModel(),
) {
    val etat = rememberEtatDetail(idSession, viewModel, exportViewModel)
    val lancerExport = rememberLanceurExportCsv(nomFichier = exportViewModel::getNomFichier) { uri ->
        exportViewModel.exporterSession(idSession, uri)
    }
    DetailSession(
        etat = etat.donnees,
        onRetour = onRetour,
        onEnvoyer = viewModel::synchroniser,
        onConsulterEtat = viewModel::consulterEtat,
        onExporter = lancerExport,
        onFermerErreurExport = exportViewModel::resetState,
        onReprendreSaisie = { onReprendreSaisie(idSession) },
        snackbar = etat.snackbar,
    )
}

/**
 * Le même détail sans bandeau, pour le volet droit de la liste des Sessions sur tablette. Ses
 * ViewModels sont propres à [idSession] (clé), pour qu'un volet ne montre jamais l'état d'envoi
 * d'une autre session.
 */
@Composable
fun PanneauDetail(
    idSession: Long,
    onReprendreSaisie: (idSession: Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: DetailSessionViewModel = hiltViewModel(key = "detail_$idSession")
    val exportViewModel: ExportViewModel = hiltViewModel(key = "export_$idSession")
    val etat = rememberEtatDetail(idSession, viewModel, exportViewModel)
    val lancerExport = rememberLanceurExportCsv(nomFichier = exportViewModel::getNomFichier) { uri ->
        exportViewModel.exporterSession(idSession, uri)
    }
    Box(modifier) {
        Column(Modifier.fillMaxSize()) {
            etat.donnees.session?.let { EnTetePanneau(it) }
            CorpsEtActions(
                etat = etat.donnees,
                onEnvoyer = viewModel::synchroniser,
                onConsulterEtat = viewModel::consulterEtat,
                onExporter = lancerExport,
                onFermerErreurExport = exportViewModel::resetState,
                onReprendreSaisie = { onReprendreSaisie(idSession) },
                onRetour = null,
                margesContenu = PaddingValues(0.dp),
                insetsActions = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End),
                modifier = Modifier.weight(1f),
            )
        }
        SnackbarHost(etat.snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Tout ce que l'écran affiche, lu des deux ViewModels. */
data class DonneesDetail(
    val session: SessionEntity?,
    val introuvable: Boolean,
    val lignes: List<LigneCollecteEntity>,
    val syncState: SyncUiState,
    val exportState: ExportUiState,
    /** Lignes du document Odoo d'un inventaire partagé (TASK-34.4) ; vide sinon. */
    val lignesOdoo: List<LigneOdooEntity> = emptyList(),
)

private class EtatDetail(val donnees: DonneesDetail, val snackbar: SnackbarHostState)

@Composable
private fun rememberEtatDetail(
    idSession: Long,
    viewModel: DetailSessionViewModel,
    exportViewModel: ExportViewModel,
): EtatDetail {
    LaunchedEffect(viewModel, idSession) { viewModel.charger(idSession) }
    val session by viewModel.session.observeAsState()
    val introuvable by viewModel.sessionIntrouvable.observeAsState(false)
    val lignes by viewModel.lignes.observeAsState(emptyList())
    val lignesOdoo by viewModel.lignesOdoo.observeAsState(emptyList())
    val syncState by viewModel.syncState.observeAsState(SyncUiState.Idle)
    val exportState by exportViewModel.uiState.observeAsState(ExportUiState.Idle)
    val snackbar = remember { SnackbarHostState() }

    // Export réussi : la session est désormais « Exportée », on la relit ; le succès est
    // passager (Snackbar), une erreur reste affichée dans la zone d'actions jusqu'à « OK ».
    LaunchedEffect(exportState) {
        val succes = exportState as? ExportUiState.Succes ?: return@LaunchedEffect
        viewModel.rafraichirSession()
        exportViewModel.resetState()
        snackbar.showSnackbar("Fichier CSV enregistré : ${pluriel(succes.nbLignes, "ligne")}.")
    }
    return EtatDetail(DonneesDetail(session, introuvable, lignes, syncState, exportState, lignesOdoo), snackbar)
}

/**
 * Lanceur du dialogue d'enregistrement du système pour un CSV : renvoie l'action à brancher sur
 * « Exporter en CSV ». [nomFichier] est lu au moment du geste (`STOCK_ddMMyyyy_HHmm.csv`, l'heure
 * de l'export) ; [onFichierChoisi] reçoit le fichier choisi, rien si l'utilisateur annule.
 */
@Composable
fun rememberLanceurExportCsv(nomFichier: () -> String, onFichierChoisi: (Uri) -> Unit): () -> Unit {
    val rappel by rememberUpdatedState(onFichierChoisi)
    val lanceur = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) rappel(uri)
    }
    return { lanceur.launch(nomFichier()) }
}

/**
 * L'écran sans ViewModel (aperçus, tests) : bandeau, contenu, actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailSession(
    etat: DonneesDetail,
    onRetour: () -> Unit,
    onEnvoyer: () -> Unit,
    onConsulterEtat: () -> Unit,
    onExporter: () -> Unit,
    onFermerErreurExport: () -> Unit,
    onReprendreSaisie: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val session = etat.session
    val repli = rememberRepliBandeau()
    Scaffold(
        modifier = Modifier.nestedScroll(repli.nestedScrollConnection),
        topBar = {
            BandeauEntete(
                titre = session?.let { libelleSession(it) } ?: "Session",
                sousTitre = session?.let {
                    "${DateUtils.toDisplay(it.dateHeureDebut)} · ${libelleStatut(it)}"
                },
                onRetour = onRetour,
                chiffreCle = if (session != null && session.statut != StatutSession.BROUILLON) {
                    {
                        // Même lecture que le bandeau de la Saisie : articles, puis unités.
                        val unites = PresentationDetail.totalUnites(etat.lignes)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ChiffreCle(etat.lignes.size.toString(), if (etat.lignes.size > 1) "articles" else "article")
                            ChiffreCle(formatUnites(unites), libelleUnites(unites))
                        }
                    }
                } else null,
                repli = repli,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // Les actions du bas posent elles-mêmes la marge de la barre de navigation système.
        contentWindowInsets = WindowInsets(0),
    ) { marges ->
        CorpsEtActions(
            etat = etat,
            onEnvoyer = onEnvoyer,
            onConsulterEtat = onConsulterEtat,
            onExporter = onExporter,
            onFermerErreurExport = onFermerErreurExport,
            onReprendreSaisie = onReprendreSaisie,
            onRetour = onRetour,
            margesContenu = PaddingValues(0.dp),
            insetsActions = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            modifier = Modifier.padding(marges),
        )
    }
}

@Composable
private fun CorpsEtActions(
    etat: DonneesDetail,
    onEnvoyer: () -> Unit,
    onConsulterEtat: () -> Unit,
    onExporter: () -> Unit,
    onFermerErreurExport: () -> Unit,
    onReprendreSaisie: () -> Unit,
    onRetour: (() -> Unit)?,
    margesContenu: PaddingValues,
    insetsActions: WindowInsets,
    modifier: Modifier = Modifier,
) {
    val session = etat.session
    Column(modifier.fillMaxSize()) {
        when {
            etat.introuvable -> Box(Modifier.weight(1f).fillMaxWidth()) {
                EtatVide(
                    icone = Icons.Filled.Search,
                    titre = "Session introuvable",
                    message = "Cette session n'existe plus sur la tablette.",
                    action = onRetour?.let { { Button(onClick = it) { Text("Retour aux sessions") } } },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            session == null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            session.statut == StatutSession.BROUILLON -> Box(Modifier.weight(1f).fillMaxWidth()) {
                val partage = InventairePartage.concerne(session)
                EtatVide(
                    icone = Icons.Filled.Edit,
                    titre = if (partage) "Inventaire en cours" else "Session en cours",
                    message = if (partage) {
                        "${InventairePartage.libelleEtat(session)} : l'inventaire se poursuit dans la " +
                            "saisie, d'où vous envoyez vos comptages autant de fois que nécessaire."
                    } else {
                        "Ce brouillon n'est pas clôturé : il se poursuit dans la saisie."
                    },
                    action = { Button(onClick = onReprendreSaisie) { Text("Reprendre la saisie") } },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            PresentationDetail.estAbandonnee(session) -> {
                // Trace en lecture seule (TASK-31) : les articles, et pourquoi rien ne s'offre.
                ListeDetail(
                    session, etat.lignes, margesContenu,
                    Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                )
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .windowInsetsPadding(insetsActions)
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .semantics(mergeDescendants = true) {}
                            .testTag(TagsDetail.ABANDON),
                    ) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            PresentationDetail.MESSAGE_ABANDON,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            else -> {
                ListeDetail(
                    session, etat.lignes, margesContenu,
                    Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                    lignesOdoo = etat.lignesOdoo,
                )
                ZoneActions(
                    session = session,
                    syncState = etat.syncState,
                    exportState = etat.exportState,
                    onEnvoyer = onEnvoyer,
                    onConsulterEtat = onConsulterEtat,
                    onExporter = onExporter,
                    onFermerErreurExport = onFermerErreurExport,
                    insets = insetsActions,
                    nonTransmises = InventairePartage.nombreNonTransmises(etat.lignes),
                )
            }
        }
    }
}

// ---- En-tête du volet (tablette) -----------------------------------------------------------

@Composable
private fun EnTetePanneau(session: SessionEntity) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                libelleSession(session),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f, fill = false).semantics { heading() },
            )
            PastilleSession(session)
        }
        Text(
            DateUtils.toDisplay(session.dateHeureDebut),
            style = MaterialTheme.typography.bodyMedium.chiffres(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    HorizontalDivider()
}

// ---- Contenu défilant ---------------------------------------------------------------------

@Composable
private fun ListeDetail(
    session: SessionEntity,
    lignes: List<LigneCollecteEntity>,
    marges: PaddingValues,
    modifier: Modifier = Modifier,
    lignesOdoo: List<LigneOdooEntity> = emptyList(),
) {
    val commande = PresentationDetail.estCommande(session)
    val partage = InventairePartage.concerne(session)
    val odooParCle = remember(session, lignesOdoo) { if (partage) LignesOdoo.parCle(session, lignesOdoo) else emptyMap() }
    LazyColumn(modifier = modifier.fillMaxWidth(), contentPadding = marges) {
        item(key = "infos") { BlocInfos(session, lignes) }
        item(key = "titre_lignes") {
            Text(
                text = "Articles (${lignes.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
                    .semantics { heading() },
            )
        }
        if (lignes.isEmpty()) {
            item(key = "vide") {
                EtatVide(
                    icone = Icons.AutoMirrored.Filled.List,
                    titre = "Aucun article",
                    message = PresentationDetail.messageAucunArticle(session),
                )
            }
        }
        if (partage && lignesOdoo.isNotEmpty()) {
            LignesOdoo.provenance(session)?.let { texte ->
                item(key = "provenance_odoo") {
                    Text(
                        texte,
                        style = MaterialTheme.typography.labelMedium.chiffres(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                    )
                }
            }
        }
        items(lignes, key = { it.idLigne }) { ligne ->
            LigneDetail(ligne, commande, mentionEnvoi(ligne, partage))
            if (partage && (odooParCle[ligne.cle] != null || ligne.quantiteEnvoyee != null)) {
                // Lecture seule : un conflit se règle depuis la saisie, tant que l'inventaire est ouvert.
                ValeursOdooLigne(ligne, odooParCle[ligne.cle], onChoisir = null)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp))
        }
    }
}

@Composable
private fun BlocInfos(session: SessionEntity, lignes: List<LigneCollecteEntity>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
    ) {
        LigneInfo(
            if (session.catalogue == Catalogue.ODOO) "Emplacement" else "Dépôt",
            session.lieu?.takeIf { it.isNotBlank() } ?: "Non renseigné (session d'avant le réglage du dépôt)",
        )
        if (PresentationDetail.estCommande(session)) {
            LigneInfo("Client", session.nomClient.orEmpty())
            LigneInfo("N° pré-commande", session.numDocument.orEmpty(), selectionnable = true, chiffres = true)
        }
        LigneInfo("Ouverte le", DateUtils.toDisplay(session.dateHeureDebut), chiffres = true)
        session.dateHeureCloture?.let { LigneInfo(PresentationDetail.libelleDateFin(session), DateUtils.toDisplay(it), chiffres = true) }
        session.observations?.takeIf { it.isNotBlank() }?.let { LigneInfo("Observations", it) }
        if (PresentationDetail.estCommande(session)) {
            val total = totalIndicatif(lignes)
            LigneInfo(
                libelle = "Total indicatif",
                valeur = total?.let(FormatUtils::formatPrix) ?: "Aucun prix",
                chiffres = true,
                accent = true,
            )
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp))
        if (InventairePartage.concerne(session)) {
            // Inventaire partagé : l'état du document Odoo, aligné comme les autres informations.
            LigneInfo(Catalogue.label(session.catalogue), InventairePartage.libelleEtat(session))
        } else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                Catalogue.label(session.catalogue),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(LARGEUR_LIBELLE),
            )
            // Un brouillon abandonné ne partira jamais : « Pas encore envoyée » laisserait croire l'inverse.
            if (!PresentationDetail.estAbandonnee(session) &&
                PresentationDetail.actionEnvoi(session).let { it == ActionEnvoi.Envoyer || it == ActionEnvoi.Renvoyer }
            ) {
                PastilleEnvoi(session.statutSync, catalogue = session.catalogue)
            } else {
                Text("Ne s'envoie pas", style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (InventairePartage.concerne(session)) {
            val nonTransmises = InventairePartage.nombreNonTransmises(lignes)
            if (nonTransmises > 0) {
                LigneInfo("Non transmis", pluriel(nonTransmises, "comptage"), chiffres = true)
            }
            session.etatOdooLuLe?.let { LigneInfo("État lu le", DateUtils.toDisplay(it), chiffres = true) }
        }
        session.dateDerniereTentative?.let { date ->
            LigneInfo(
                "Dernier essai",
                "${DateUtils.toDisplay(date)} · ${pluriel(session.nbTentatives, "tentative")}",
                chiffres = true,
            )
        }
    }
}

/** Assez large pour « N° pré-commande » sur une ligne, téléphone comme tablette. */
private val LARGEUR_LIBELLE = 164.dp

@Composable
private fun LigneInfo(
    libelle: String,
    valeur: String,
    selectionnable: Boolean = false,
    chiffres: Boolean = false,
    accent: Boolean = false,
) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = !selectionnable) {}) {
        Text(
            libelle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(LARGEUR_LIBELLE).padding(top = 2.dp, end = 8.dp),
        )
        val style = (if (accent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
            .let { if (chiffres) it.chiffres() else it }
        if (selectionnable) {
            SelectionContainer(Modifier.weight(1f)) { Text(valeur, style = style) }
        } else {
            Text(valeur, style = style, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun LigneDetail(ligne: LigneCollecteEntity, commande: Boolean, mentionEnvoi: String? = null) {
    val sousTitre = buildString {
        append(ligne.codeProduit)
        ligne.lot?.let { append(" · lot $it") }
        append(" · ")
        append(ligne.codeBarreScanne ?: "ajouté par recherche")
        if (commande) ligne.prixVenteSnap?.let { append(" · ${FormatUtils.formatPrix(it)} l'unité") }
        mentionEnvoi?.let { append(" · $it") }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                ligne.nomProduitSnap,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                sousTitre,
                style = MaterialTheme.typography.bodyMedium.chiffres(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                FormatUtils.formatQuantiteAffichage(ligne.quantite),
                style = MaterialTheme.typography.titleMedium.chiffres(),
            )
            if (commande) {
                val total = PresentationDetail.totalLigne(ligne)
                Text(
                    total?.let(FormatUtils::formatPrix) ?: "prix absent",
                    style = MaterialTheme.typography.bodySmall.chiffres(),
                    color = if (total == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---- Zone d'actions -----------------------------------------------------------------------

@Composable
private fun ZoneActions(
    session: SessionEntity,
    syncState: SyncUiState,
    exportState: ExportUiState,
    onEnvoyer: () -> Unit,
    onConsulterEtat: () -> Unit,
    onExporter: () -> Unit,
    onFermerErreurExport: () -> Unit,
    insets: WindowInsets,
    nonTransmises: Int = 0,
) {
    val action = PresentationDetail.actionEnvoi(session)
    val envoiEnCours = syncState is SyncUiState.Loading
    val exportEnCours = exportState is ExportUiState.Loading
    val reduites = animationsReduites

    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .windowInsetsPadding(insets)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            if (envoiEnCours) {
                LinearProgressIndicator(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
            }
            val message = messageAAfficher(session, syncState, exportState)
            AnimatedVisibility(
                visible = message != null,
                enter = if (reduites) fadeIn(MouvementStockCollect.ressortOuCoupe(true))
                else expandVertically(MouvementStockCollect.ressort()) + fadeIn(MouvementStockCollect.ressort()),
                exit = if (reduites) fadeOut(MouvementStockCollect.ressortOuCoupe(true))
                else shrinkVertically(MouvementStockCollect.ressort()) + fadeOut(MouvementStockCollect.ressort()),
            ) {
                // Gardé pendant la sortie : AnimatedVisibility recompose avec le dernier message.
                val dernier = remember { DernierMessage() }
                if (message != null) dernier.valeur = message
                dernier.valeur?.let { m ->
                    Box(
                        Modifier
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                            .testTag(TagsDetail.MESSAGE),
                    ) {
                        when (m) {
                            is Message.Reussite -> MessageReussite(m.texte)
                            is Message.Erreur -> MessageErreur(
                                titre = m.titre,
                                message = m.texte,
                                libelleAction = "OK",
                                onAction = if (m.depuisExport) onFermerErreurExport else null,
                            )
                        }
                    }
                }
            }

            when (action) {
                ActionEnvoi.Envoyer, ActionEnvoi.Renvoyer -> {
                    val systeme = Catalogue.label(session.catalogue)
                    val libelle = if (action == ActionEnvoi.Renvoyer) "Renvoyer à $systeme" else "Envoyer à $systeme"
                    val contenu: @Composable () -> Unit = {
                        Icon(
                            if (action == ActionEnvoi.Renvoyer) Icons.Filled.Refresh else Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize),
                        )
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(if (envoiEnCours) "Envoi en cours…" else libelle)
                    }
                    val modif = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(TagsDetail.ENVOYER)
                    // Une fois arrivée, le renvoi n'est plus l'action principale : bouton tonal.
                    if (action == ActionEnvoi.Renvoyer) {
                        FilledTonalButton(onClick = onEnvoyer, enabled = !envoiEnCours, modifier = modif) { contenu() }
                    } else {
                        Button(onClick = onEnvoyer, enabled = !envoiEnCours, modifier = modif) { contenu() }
                    }
                }
                ActionEnvoi.InventaireFerme -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp).testTag(TagsDetail.INVENTAIRE_FERME),
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        PresentationDetail.messageInventaireFerme(session, nonTransmises),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ActionEnvoi.TypeNonAccepte, ActionEnvoi.SansDepot -> Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(vertical = 4.dp),
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        if (action == ActionEnvoi.TypeNonAccepte)
                            "${Catalogue.label(session.catalogue)} n'accepte que les inventaires et les pré-commandes : cette " +
                                "session « ${TypeOperation.label(session.typeOperation)} » se transmet en CSV."
                        else "Collectée avant le réglage du dépôt, cette session ne peut pas aller " +
                            "chez ${Catalogue.label(session.catalogue)} : elle se transmet en CSV.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                val boutonExport: @Composable (Modifier) -> Unit = { m ->
                    val contenu: @Composable () -> Unit = {
                        if (exportEnCours) {
                            CircularProgressIndicator(Modifier.size(ButtonDefaults.IconSize), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                        }
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text("Exporter en CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    val modif = m.heightIn(min = 48.dp).testTag(TagsDetail.EXPORTER)
                    val actif = PresentationDetail.peutExporter(session) && !exportEnCours
                    // Sans envoi possible, l'export devient l'action principale de l'écran.
                    if (action == ActionEnvoi.TypeNonAccepte || action == ActionEnvoi.SansDepot || action == ActionEnvoi.InventaireFerme) {
                        Button(onClick = onExporter, enabled = actif, modifier = modif) { contenu() }
                    } else {
                        OutlinedButton(onClick = onExporter, enabled = actif, modifier = modif) { contenu() }
                    }
                }
                if (PresentationDetail.peutConsulterEtat(session)) {
                    boutonExport(Modifier.weight(1f))
                    OutlinedButton(
                        onClick = onConsulterEtat,
                        enabled = !envoiEnCours,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(TagsDetail.ETAT_NIRGESCOM),
                    ) {
                        Text("État côté ${Catalogue.label(session.catalogue)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                } else {
                    boutonExport(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

private class DernierMessage { var valeur: Message? = null }

private sealed class Message {
    data class Reussite(val texte: String) : Message()
    data class Erreur(val titre: String?, val texte: String, val depuisExport: Boolean = false) : Message()
}

/**
 * Un seul message à la fois, par ordre d'actualité : l'erreur d'export (le dernier geste), le
 * résultat de l'envoi ou de la consultation en cours, sinon l'erreur stockée du dernier envoi
 * échoué. Un `201` est toujours un succès, même quand Nirgescom avait déjà tout reçu.
 */
private fun messageAAfficher(session: SessionEntity, sync: SyncUiState, export: ExportUiState): Message? = when {
    export is ExportUiState.Erreur -> Message.Erreur("Export CSV impossible", export.message, depuisExport = true)
    sync is SyncUiState.Succes -> Message.Reussite(sync.message)
    sync is SyncUiState.Echec -> Message.Erreur(null, sync.message)
    sync is SyncUiState.Idle -> PresentationDetail.erreurStockee(session)?.let { erreur ->
        val quand = session.dateDerniereTentative?.let { " le ${DateUtils.toDisplay(it)}" }.orEmpty()
        Message.Erreur("Dernier envoi échoué$quand", erreur)
    }
    else -> null
}

@Composable
private fun MessageReussite(texte: String) {
    val couleur = StockCollectTheme.couleursStatut.synchronisee
    Surface(
        color = couleur.conteneur,
        contentColor = couleur.surConteneur,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null)
            Text(texte, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Chiffres tabulaires : les colonnes de quantités et de prix s'alignent. */
private fun TextStyle.chiffres(): TextStyle = copy(fontFeatureSettings = "tnum")

// ---- Aperçus -------------------------------------------------------------------------------

internal fun sessionApercu(
    type: String = TypeOperation.COMMANDE,
    statut: String = StatutSession.CLOTUREE,
    statutSync: String = StatutSync.ECHEC_SYNC,
) = SessionEntity(
    idSession = 4,
    typeOperation = type,
    dateHeureDebut = "2026-10-20T14:02:00",
    dateHeureCloture = "2026-10-20T14:32:00",
    statut = statut,
    lieu = "DEPOT CENTRAL DEMO",
    nbLignes = 2,
    uuidSession = "0b8e5a7e-5d1f-4c3a-9a51-2f6c1d1f0a11",
    statutSync = statutSync,
    dateDerniereTentative = "2026-10-20T14:33:00",
    nbTentatives = 1,
    messageErreurSync = if (statutSync == StatutSync.ECHEC_SYNC)
        "Serveur injoignable. Vérifiez que la tablette est sur le WiFi de l'entrepôt, puis réessayez." else null,
    nomClient = if (type == TypeOperation.COMMANDE) "Mme A. Diallo" else null,
    numDocument = if (type == TypeOperation.COMMANDE) "CMD-DEMO01-T1-20261020-0003" else null,
)

internal val lignesApercu = listOf(
    LigneCollecteEntity(
        idLigne = 1, idSession = 4, codeProduit = "1001010033", codeBarreScanne = "6970000000011",
        nomProduitSnap = "SÉRUM ÉCLAT VITAMINE C 30ML", quantite = 2.0, dateSaisie = "2026-10-20T14:05:00",
        prixVenteSnap = 4500.0,
    ),
    LigneCollecteEntity(
        idLigne = 2, idSession = 4, codeProduit = "1001050003", codeBarreScanne = null,
        nomProduitSnap = "LAIT CORPOREL KARITÉ 400ML", quantite = 1.0, dateSaisie = "2026-10-20T14:08:00",
        prixVenteSnap = 3200.0,
    ),
)

@ApercusClairSombre
@Composable
private fun ApercuDetailCommande() {
    StockCollectTheme {
        DetailSession(
            etat = DonneesDetail(sessionApercu(), false, lignesApercu, SyncUiState.Idle, ExportUiState.Idle),
            onRetour = {}, onEnvoyer = {}, onConsulterEtat = {}, onExporter = {},
            onFermerErreurExport = {}, onReprendreSaisie = {},
        )
    }
}

@ApercusClairSombre
@Composable
private fun ApercuDetailAncienType() {
    StockCollectTheme {
        DetailSession(
            etat = DonneesDetail(
                sessionApercu(type = TypeOperation.SORTIE, statut = StatutSession.EXPORTEE, statutSync = StatutSync.NON_SYNCHRONISEE),
                false, lignesApercu.map { it.copy(prixVenteSnap = null) }, SyncUiState.Idle, ExportUiState.Idle,
            ),
            onRetour = {}, onEnvoyer = {}, onConsulterEtat = {}, onExporter = {},
            onFermerErreurExport = {}, onReprendreSaisie = {},
        )
    }
}

@ApercusClairSombre
@Composable
private fun ApercuDetailEnvoyee() {
    StockCollectTheme {
        DetailSession(
            etat = DonneesDetail(
                sessionApercu(type = TypeOperation.INVENTAIRE, statutSync = StatutSync.SYNCHRONISEE),
                false, lignesApercu.map { it.copy(prixVenteSnap = null) },
                SyncUiState.Succes("Nirgescom avait déjà reçu cette session : 2 lignes y sont déjà. Rien à refaire."),
                ExportUiState.Idle,
            ),
            onRetour = {}, onEnvoyer = {}, onConsulterEtat = {}, onExporter = {},
            onFermerErreurExport = {}, onReprendreSaisie = {},
        )
    }
}
