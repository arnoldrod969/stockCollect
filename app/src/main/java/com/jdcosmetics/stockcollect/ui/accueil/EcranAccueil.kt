package com.jdcosmetics.stockcollect.ui.accueil

import com.jdcosmetics.stockcollect.ui.composants.PastilleSession
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauDefaults
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.PastilleEnvoi
import com.jdcosmetics.stockcollect.ui.composants.PastilleStatut
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.ui.composants.rememberRepliBandeau
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.DateUtils

/** Tags de test de l'Accueil. */
object TagsAccueil {
    const val CHIFFRE_A_ENVOYER = "accueil_chiffre_a_envoyer"
    const val CARTE_A_ENVOYER = "accueil_carte_a_envoyer"
    const val TOUT_ENVOYER = "accueil_tout_envoyer"
    const val SESSION_EN_COURS = "accueil_session_en_cours"
    const val VOIR_A_ENVOYER = "accueil_voir_a_envoyer"
    const val RECETTES = "accueil_recettes"
}

/**
 * Au-delà, la carte « À envoyer » résume (« et 4 autres », lien vers Sessions filtrées) : sur
 * téléphone, Nouvelle session et Consulter un article doivent rester dans le premier écran.
 */
private const val LIGNES_MAX_COMPACT = 2
private const val LIGNES_MAX_LARGE = 8

/**
 * Accueil : ce qui attend une action d'abord (session en cours, sessions à envoyer, avec « Tout
 * envoyer »), puis Nouvelle session et Consulter un article. Relu à chaque retour au premier plan.
 */
@Composable
fun EcranAccueil(
    onNouvelleSession: () -> Unit,
    onReprendreSession: (idSession: Long) -> Unit,
    onConsulterArticle: () -> Unit,
    onImporter: () -> Unit,
    onReglerConnexion: () -> Unit,
    onVoirAEnvoyer: () -> Unit = {},
    onRecettes: () -> Unit = {},
    vm: AccueilViewModel = hiltViewModel(),
) {
    val etat by vm.etat.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.rafraichir() }
    ContenuAccueil(
        etat = etat,
        message = message,
        onMessageAffiche = vm::messageAffiche,
        onToutEnvoyer = vm::toutEnvoyer,
        onNouvelleSession = onNouvelleSession,
        onReprendreSession = onReprendreSession,
        onConsulterArticle = onConsulterArticle,
        onImporter = onImporter,
        onReglerConnexion = onReglerConnexion,
        onVoirAEnvoyer = onVoirAEnvoyer,
        onRecettes = onRecettes,
    )
}

/** L'Accueil sans ViewModel : tout vient de [etat] (aperçus, tests d'interface). */
@Composable
internal fun ContenuAccueil(
    etat: EtatAccueil,
    message: String?,
    onMessageAffiche: () -> Unit,
    onToutEnvoyer: () -> Unit,
    onNouvelleSession: () -> Unit,
    onReprendreSession: (Long) -> Unit,
    onConsulterArticle: () -> Unit,
    onImporter: () -> Unit,
    onReglerConnexion: () -> Unit,
    windowInsetsBandeau: WindowInsets? = null,
    onVoirAEnvoyer: () -> Unit = {},
    onRecettes: () -> Unit = {},
) {
    val repli = rememberRepliBandeau()
    val hote = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (message != null) {
            hote.showSnackbar(message)
            onMessageAffiche()
        }
    }
    val nbAEnvoyer = etat.aEnvoyer.size
    Scaffold(
        modifier = Modifier.nestedScroll(repli.nestedScrollConnection),
        topBar = {
            val chiffre: @Composable () -> Unit = {
                ChiffreCle(
                    valeur = nbAEnvoyer.toString(),
                    libelle = ResumeAccueil.libelleChiffreCle(nbAEnvoyer),
                    modifier = Modifier.testTag(TagsAccueil.CHIFFRE_A_ENVOYER),
                )
            }
            val sousTitre = ResumeAccueil.sousTitre(etat.magasinLibelle, etat.utilisateur)
            BandeauEntete(
                titre = "StockCollect",
                sousTitre = sousTitre,
                logo = true,
                chiffreCle = chiffre,
                repli = repli,
                windowInsets = windowInsetsBandeau ?: BandeauDefaults.windowInsets,
            )
        },
        snackbarHost = { SnackbarHost(hote) },
    ) { marges ->
        BoxWithConstraints(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges),
        ) {
            val large = maxWidth >= 600.dp
            if (large) {
                // Tablette : ce qui se fait ici (session, nouvelles actions) à gauche, ce qui part
                // vers le serveur à droite. Largeur bornée pour garder des lignes lisibles.
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                ) {
                    ColonneDefilante(Modifier.weight(1f)) {
                        PartieCollecte(etat, onNouvelleSession, onReprendreSession, onConsulterArticle, onImporter, onRecettes)
                    }
                    ColonneDefilante(Modifier.weight(1f)) {
                        if (etat.aEnvoyer.isNotEmpty()) {
                            CarteAEnvoyer(etat, LIGNES_MAX_LARGE, onToutEnvoyer, onReglerConnexion, onVoirAEnvoyer)
                        } else if (etat.charge) {
                            RienAEnvoyer(systemeAccueil(etat))
                        }
                    }
                }
            } else {
                ColonneDefilante(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                    PartieCollecte(
                        etat, onNouvelleSession, onReprendreSession, onConsulterArticle, onImporter, onRecettes,
                        carteAEnvoyer = {
                            if (etat.aEnvoyer.isNotEmpty()) {
                                CarteAEnvoyer(etat, LIGNES_MAX_COMPACT, onToutEnvoyer, onReglerConnexion, onVoirAEnvoyer)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColonneDefilante(modifier: Modifier, contenu: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 16.dp),
        content = contenu,
    )
}

/**
 * Session en cours (ou Nouvelle session en action principale), puis, sur téléphone, la carte
 * « À envoyer » ([carteAEnvoyer]), les actions secondaires et le catalogue, discret, en bas.
 */
@Composable
private fun ColumnScope.PartieCollecte(
    etat: EtatAccueil,
    onNouvelleSession: () -> Unit,
    onReprendreSession: (Long) -> Unit,
    onConsulterArticle: () -> Unit,
    onImporter: () -> Unit,
    onRecettes: () -> Unit,
    carteAEnvoyer: @Composable () -> Unit = {},
) {
    val catalogueVide = etat.nbArticlesCatalogue == 0
    val enCours = etat.sessionEnCours
    if (catalogueVide) {
        EtatVide(
            icone = Icons.Filled.Info,
            titre = "Catalogue vide",
            message = if (etat.modeOdoo) {
                "Téléchargez le catalogue Odoo : sans lui, aucun code-barres ne peut être reconnu."
            } else {
                "Importez le catalogue (fichier CSV ou Nirgescom) : sans lui, aucun " +
                    "code-barres ne peut être reconnu."
            },
            action = {
                Button(onClick = onImporter, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (etat.modeOdoo) "Télécharger le catalogue" else "Importer le catalogue")
                }
            },
        )
    }
    if (enCours != null) {
        CarteSessionEnCours(enCours, onReprendre = { onReprendreSession(enCours.session.idSession) })
    }
    carteAEnvoyer()
    if (!etat.charge) return
    // La fiche article lit le catalogue et le stock Nirgescom : absente en mode Odoo (TASK-33.3).
    val consultation = !etat.modeOdoo
    if (enCours == null && !catalogueVide) {
        // Rien en cours : commencer est l'action principale de l'écran.
        Button(
            onClick = onNouvelleSession,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            IconeBouton(Icons.Filled.Add)
            Text("Nouvelle session")
        }
        if (consultation) {
            OutlinedButton(onClick = onConsulterArticle, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                IconeBouton(Icons.Filled.Search)
                Text("Consulter un article")
            }
        }
    } else if (!consultation) {
        OutlinedButton(onClick = onNouvelleSession, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            IconeBouton(Icons.Filled.Add)
            Text("Nouvelle session")
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onNouvelleSession, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                IconeBouton(Icons.Filled.Add)
                Text("Nouvelle session", maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(onClick = onConsulterArticle, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                IconeBouton(Icons.Filled.Search)
                Text("Consulter un article", maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (etat.consultationConfiguree) {
        // Consultation en ligne (TASK-26) : sans adresse ni clé, le bouton mènerait à un écran
        // qui ne peut rien montrer.
        OutlinedButton(
            onClick = onRecettes,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(TagsAccueil.RECETTES),
        ) {
            IconeBouton(Icons.Filled.DateRange)
            Text("Recettes des caisses")
        }
    }
    val nb = etat.nbArticlesCatalogue
    if (nb != null && nb > 0) {
        Text(
            text = ResumeAccueil.resumeCatalogue(nb, etat.dernierImport, etat.modeOdoo),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

/** « Odoo » ou « Nirgescom » : le serveur auquel partent les sessions. */
private fun systemeAccueil(etat: EtatAccueil): String = if (etat.modeOdoo) "Odoo" else "Nirgescom"

@Composable
private fun IconeBouton(icone: ImageVector) {
    Icon(icone, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
}

@Composable
private fun CarteSessionEnCours(enCours: SessionEnCours, onReprendre: () -> Unit) {
    val session = enCours.session
    // primaryContainer : la carte qui attend une action se détache du reste (pastille ambre gardée).
    val secondaire = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.fillMaxWidth().testTag(TagsAccueil.SESSION_EN_COURS),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(16.dp),
        ) {
            Text(
                text = "Session en cours · ${libelleSession(session)}",
                style = MaterialTheme.typography.labelLarge,
                color = secondaire,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = ResumeAccueil.resumeComptage(enCours.nbArticles, enCours.unites),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                PastilleSession(session)
            }
            val client = session.nomClient?.takeIf { it.isNotBlank() }
            if (session.typeOperation == TypeOperation.COMMANDE && client != null) {
                // Client puis numéro sur deux lignes : joints par « · », la coupure tombait après le
                // point et laissait « client · » seul en fin de ligne.
                Text(
                    text = client,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                session.numDocument?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = "Commencée le ${DateUtils.toDisplay(session.dateHeureDebut)}",
                style = MaterialTheme.typography.bodySmall,
                color = secondaire,
            )
            Button(
                onClick = onReprendre,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp),
            ) {
                IconeBouton(Icons.Filled.PlayArrow)
                Text("Reprendre le comptage")
            }
        }
    }
}

@Composable
private fun CarteAEnvoyer(
    etat: EtatAccueil,
    lignesMax: Int,
    onToutEnvoyer: () -> Unit,
    onReglerConnexion: () -> Unit,
    onVoirAEnvoyer: () -> Unit,
) {
    val envoi = etat.envoi
    val enCours = envoi?.enCours == true
    val reduites = animationsReduites
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TagsAccueil.CARTE_A_ENVOYER)
            .animateContentSize(MouvementStockCollect.ressortOuCoupe(reduites)),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(
                text = ResumeAccueil.titreAEnvoyer(systemeAccueil(etat)),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            val visibles = etat.aEnvoyer.take(lignesMax)
            visibles.forEachIndexed { index, session ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                LigneAEnvoyer(session, envoi?.etats?.get(session.idSession))
            }
            val autres = etat.aEnvoyer.size - visibles.size
            if (autres > 0) {
                // Lien vers l'onglet Sessions filtré sur « À envoyer » : la carte reste courte.
                TextButton(
                    onClick = onVoirAEnvoyer,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .heightIn(min = 48.dp)
                        .testTag(TagsAccueil.VOIR_A_ENVOYER),
                ) {
                    Text("et ${ResumeAccueil.pluriel(autres, "autre session", "autres sessions")}")
                }
            }
            if (etat.envoiConfigure) {
                if (enCours && envoi != null) {
                    val progression = if (envoi.total == 0) 0f else envoi.faits.toFloat() / envoi.total
                    LinearProgressIndicator(
                        progress = { progression },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                FilledTonalButton(
                    onClick = onToutEnvoyer,
                    enabled = !enCours,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp)
                        .padding(top = 8.dp)
                        .testTag(TagsAccueil.TOUT_ENVOYER),
                ) {
                    if (enCours && envoi != null) {
                        Text(
                            text = "Envoi ${minOf(envoi.faits + 1, envoi.total)} sur ${envoi.total}…",
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    } else {
                        IconeBouton(Icons.AutoMirrored.Filled.Send)
                        Text("Tout envoyer")
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                    Text(
                        text = if (etat.modeOdoo) {
                            "Pour envoyer ces sessions, connectez-vous avec votre compte Odoo et " +
                                "choisissez l'emplacement. L'export CSV reste possible depuis Sessions."
                        } else {
                            "Pour envoyer ces sessions, reliez la tablette à Nirgescom (adresse, " +
                                "clé d'API, dépôt). L'export CSV reste possible depuis Sessions."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // En mode Odoo, la connexion passe par la porte de connexion, pas par l'écran
                // Connexion (propre à Nirgescom).
                if (!etat.modeOdoo) {
                    TextButton(
                        onClick = onReglerConnexion,
                        modifier = Modifier.padding(horizontal = 4.dp).heightIn(min = 48.dp),
                    ) {
                        IconeBouton(Icons.Filled.Settings)
                        Text("Régler la connexion")
                    }
                }
            }
        }
    }
}

@Composable
private fun LigneAEnvoyer(session: SessionEntity, etatEnvoi: EtatEnvoiSession?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = ResumeAccueil.titreSession(session),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ResumeAccueil.detailSession(session),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            when {
                etatEnvoi is EtatEnvoiSession.Echec -> Text(
                    text = etatEnvoi.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                etatEnvoi == null && session.statutSync == StatutSync.ECHEC_SYNC ->
                    PastilleEnvoi(StatutSync.ECHEC_SYNC, modifier = Modifier.padding(top = 4.dp), catalogue = session.catalogue)
            }
        }
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            when (etatEnvoi) {
                EtatEnvoiSession.EnCours -> CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp).semantics { contentDescription = "Envoi en cours" },
                )
                EtatEnvoiSession.Envoyee -> Icon(
                    Icons.Filled.Check,
                    contentDescription = "Envoyée",
                    tint = StockCollectTheme.couleursStatut.synchronisee.accent,
                )
                is EtatEnvoiSession.Echec -> Icon(
                    Icons.Filled.Warning,
                    contentDescription = "Envoi échoué",
                    tint = MaterialTheme.colorScheme.error,
                )
                else -> Unit
            }
        }
    }
}

/** Tablette, colonne de droite quand tout est parti. */
@Composable
private fun RienAEnvoyer(systeme: String) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(ResumeAccueil.titreAEnvoyer(systeme), style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Rien en attente : toutes les sessions clôturées ont été reçues.",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---- Aperçus ---------------------------------------------------------------------------------

internal fun sessionApercu(
    id: Long,
    type: String = TypeOperation.INVENTAIRE,
    statut: String = StatutSession.CLOTUREE,
    client: String? = null,
    numero: String? = null,
    sync: String = StatutSync.NON_SYNCHRONISEE,
) = SessionEntity(
    idSession = id, typeOperation = type, dateHeureDebut = "2026-10-18T09:12:00", statut = statut,
    lieu = "DEPOT CENTRAL DEMO", nbLignes = 128, nomClient = client, numDocument = numero, statutSync = sync,
)

private val etatApercu = EtatAccueil(
    charge = true,
    magasinLibelle = "DEPOT CENTRAL DEMO",
    envoiConfigure = true,
    sessionEnCours = SessionEnCours(sessionApercu(3, statut = StatutSession.BROUILLON), 47, 312.0),
    aEnvoyer = listOf(
        sessionApercu(1),
        sessionApercu(2, TypeOperation.COMMANDE, client = "Mme A. Diallo", numero = "CMD-DEMO01-T1-20261020-0003", sync = StatutSync.ECHEC_SYNC),
    ),
    nbArticlesCatalogue = 11042,
    dernierImport = "2026-10-17T08:00:00",
)

@ApercusClairSombre
@Composable
private fun ApercuAccueil() {
    StockCollectTheme {
        ContenuAccueil(etatApercu, null, {}, {}, {}, {}, {}, {}, {}, windowInsetsBandeau = WindowInsets(0))
    }
}

@ApercusClairSombre
@Composable
private fun ApercuAccueilNonConfigure() {
    StockCollectTheme {
        ContenuAccueil(
            etatApercu.copy(sessionEnCours = null, envoiConfigure = false, magasinLibelle = "", nbArticlesCatalogue = 0),
            null, {}, {}, {}, {}, {}, {}, {}, windowInsetsBandeau = WindowInsets(0),
        )
    }
}
