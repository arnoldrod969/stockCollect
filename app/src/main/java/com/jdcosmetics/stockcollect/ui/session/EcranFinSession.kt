package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.totalIndicatif
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.composants.Pastille
import com.jdcosmetics.stockcollect.ui.composants.PastilleEnvoi
import com.jdcosmetics.stockcollect.ui.composants.PastilleStatut
import com.jdcosmetics.stockcollect.ui.export.ExportUiState
import com.jdcosmetics.stockcollect.ui.export.ExportViewModel
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.util.FormatUtils

/** Tags de test de la fin de clôture. */
object TagsFinSession {
    const val ENVOYER = "fin_envoyer"
    const val EXPORTER = "fin_exporter"
}

/**
 * Fin de clôture : la session est figée, l'envoi à Nirgescom est proposé **sur place**, en un
 * geste, avec son résultat affiché ici (principe : envoyer juste après la clôture). L'export CSV
 * reste à côté comme repli hors réseau, par la boîte « Enregistrer sous » du système.
 *
 * Le retour (flèche ou geste) mène à l'Accueil, comme « Retour à l'accueil » : la saisie est fermée.
 */
@Composable
fun EcranFinSession(
    vmFin: FinSessionViewModel,
    vmExport: ExportViewModel,
    idSession: Long,
    onTerminer: () -> Unit,
) {
    val session by vmFin.session.observeAsState()
    val lignes by vmFin.lignes.observeAsState(emptyList())
    val envoi by vmFin.envoi.observeAsState(EnvoiUiState.Idle)
    val export by vmExport.uiState.observeAsState(ExportUiState.Idle)

    LaunchedEffect(idSession) {
        vmFin.charger(idSession)
        vmExport.charger(idSession)
    }
    // Après un export, la session passe « Exportée » : la pastille suit.
    LaunchedEffect(export) {
        if (export is ExportUiState.Succes) vmFin.rafraichir()
    }

    val lanceurExport = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? -> if (uri != null) vmExport.exporter(uri) }

    BackHandler(onBack = onTerminer)

    val commande = session?.typeOperation == TypeOperation.COMMANDE
    val unites = totalUnites(lignes)
    Scaffold(
        topBar = {
            BandeauEntete(
                titre = "Session clôturée",
                sousTitre = session?.let { s ->
                    listOfNotNull(
                        libelleSession(s),
                        if (commande) s.nomClient else s.lieu?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                },
                onRetour = onTerminer,
                chiffreCle = {
                    ChiffreCle(lignes.size.toString(), if (lignes.size > 1) "articles" else "article")
                },
            )
        },
    ) { marges ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                val s = session
                if (s == null) {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    CarteRecapitulatif(s, nbLignes = lignes.size, unites = unites, total = if (commande) totalIndicatif(lignes) else null)
                    CarteNirgescom(
                        session = s,
                        envoi = envoi,
                        apiConfiguree = vmFin.apiConfiguree,
                        onEnvoyer = vmFin::envoyer,
                    )
                    CarteExport(
                        export = export,
                        onExporter = { lanceurExport.launch(vmExport.getNomFichier()) },
                    )
                }
                // Une seule action pleine sur l'écran : « Envoyer à Nirgescom ». Revenir n'est qu'un lien.
                TextButton(
                    onClick = onTerminer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) { Text("Retour à l'accueil") }
            }
        }
    }
}

@Composable
private fun TitreCarte(texte: String) {
    Text(texte, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
}

@Composable
private fun CarteRecapitulatif(session: SessionEntity, nbLignes: Int, unites: Double, total: Double?) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { TitreCarte("Récapitulatif") }
                // Tampon « Clôturée » dans le bleu de la clôture, coche en plus : le vert reste
                // réservé à « Envoyée à Nirgescom », que cet écran sert justement à obtenir.
                // « Exportée » s'y ajoute après un export CSV.
                Pastille("Clôturée", StockCollectTheme.couleursStatut.cloturee, icone = Icons.Filled.Check)
                if (session.statut == StatutSession.EXPORTEE) PastilleStatut(session.statut)
            }
            Text(
                "${pluriel(nbLignes, "article")} · ${formatUnites(unites)} ${libelleUnites(unites)}",
                style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
            )
            if (total != null) {
                Text(
                    "Total indicatif : ${FormatUtils.formatPrix(total)}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
            session.numDocument?.let {
                Text("N° $it", style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
            }
            session.dateHeureCloture?.let {
                Text(
                    "Clôturée le ${DateUtils.toDisplay(it)} · plus de modification possible",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * L'envoi à Nirgescom : pastille de l'état d'envoi, bouton, résultat **en place** (succès,
 * erreur avec ce qu'il faut faire). Tablette non reliée : pas de bouton qui échouerait, une
 * explication et le renvoi vers Réglages ; l'export CSV reste possible.
 */
@Composable
private fun CarteNirgescom(
    session: SessionEntity,
    envoi: EnvoiUiState,
    apiConfiguree: Boolean,
    onEnvoyer: () -> Unit,
) {
    val dejaEnvoyee = session.statutSync == StatutSync.SYNCHRONISEE
    // primaryContainer : l'étape suivante de l'écran, détachée du récapitulatif et du repli CSV.
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TitreCarte(Catalogue.label(session.catalogue)) }
                PastilleEnvoi(session.statutSync, catalogue = session.catalogue)
            }
            when {
                !apiConfiguree -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.Info, contentDescription = null)
                    Text(
                        if (session.catalogue == Catalogue.ODOO) {
                            "La tablette n'est pas connectée à Odoo : connectez-vous avec votre " +
                                "compte Odoo. En attendant, exportez la session en CSV."
                        } else {
                            "La tablette n'est pas encore reliée à Nirgescom : réglez l'adresse du " +
                                "serveur, la clé d'API et le dépôt dans Réglages. En attendant, " +
                                "exportez la session en CSV."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                envoi is EnvoiUiState.Loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    CircularProgressIndicator(strokeWidth = 3.dp, modifier = Modifier.size(24.dp))
                    Text("Envoi en cours…", style = MaterialTheme.typography.bodyLarge)
                }
                envoi is EnvoiUiState.Succes -> {
                    MessageSucces(envoi.message)
                    BoutonRenvoyer(onEnvoyer)
                }
                envoi is EnvoiUiState.Echec -> MessageErreur(
                    titre = if (envoi.reessayable) "Envoi interrompu" else "Envoi refusé",
                    message = envoi.message,
                    libelleAction = "Réessayer",
                    onAction = onEnvoyer,
                )
                dejaEnvoyee -> {
                    MessageSucces(
                        "Cette session a déjà été envoyée" +
                            (session.dateDerniereTentative?.let { " (le ${DateUtils.toDisplay(it)})" } ?: "") +
                            ". Un renvoi ne crée pas de doublon : ${Catalogue.label(session.catalogue)} ignore les lignes déjà reçues."
                    )
                    BoutonRenvoyer(onEnvoyer)
                }
                else -> {
                    if (session.statutSync == StatutSync.ECHEC_SYNC && !session.messageErreurSync.isNullOrBlank()) {
                        MessageErreur(titre = "Dernier envoi échoué", message = session.messageErreurSync.orEmpty())
                    }
                    Button(
                        onClick = onEnvoyer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag(TagsFinSession.ENVOYER),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("Envoyer à ${Catalogue.label(session?.catalogue ?: Catalogue.NIRGESCOM)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageSucces(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(12.dp)) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun BoutonRenvoyer(onEnvoyer: () -> Unit) {
    OutlinedButton(
        onClick = onEnvoyer,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(TagsFinSession.ENVOYER),
    ) {
        Icon(Icons.Filled.Refresh, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text("Renvoyer")
    }
}

@Composable
private fun CarteExport(export: ExportUiState, onExporter: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TitreCarte("Fichier CSV")
            Text(
                "Repli sans réseau : enregistrez la session dans un fichier, à l'endroit de votre choix.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when (export) {
                is ExportUiState.Succes -> MessageSucces(
                    "Fichier « ${export.nomFichier} » enregistré (${pluriel(export.nbLignes, "ligne")})."
                )
                is ExportUiState.Erreur -> MessageErreur(titre = "Export non abouti", message = export.message)
                else -> Unit
            }
            OutlinedButton(
                onClick = onExporter,
                enabled = export !is ExportUiState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(TagsFinSession.EXPORTER),
            ) {
                if (export is ExportUiState.Loading) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("Export en cours…")
                } else {
                    Text(if (export is ExportUiState.Succes) "Exporter à nouveau" else "Exporter en CSV")
                }
            }
        }
    }
}
