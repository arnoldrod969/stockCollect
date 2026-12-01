package com.jdcosmetics.stockcollect.ui.historique

import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.ui.composants.PastilleSession
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.PastilleEnvoi
import com.jdcosmetics.stockcollect.ui.composants.PastilleStatut
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.ui.composants.rememberRepliBandeau
import com.jdcosmetics.stockcollect.ui.detail.PanneauDetail
import com.jdcosmetics.stockcollect.ui.historique.PresentationSessions.pluriel
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.DateUtils

/** Tags de test de l'écran Sessions. */
object TagsSessions {
    const val PUCE_TOUS = "sessions_puce_tous"
    const val PUCE_A_ENVOYER = "sessions_puce_a_envoyer"
    const val PUCE_ABANDONNEES = "sessions_puce_abandonnees"
    fun puceType(type: String) = "sessions_puce_$type"
    fun session(id: Long) = "sessions_session_$id"
}

/** Largeur de contenu à partir de laquelle la liste et le détail se partagent l'écran. */
private val LARGEUR_DEUX_VOLETS = 720.dp

/** Volet liste en deux volets : 40 % de la largeur, au moins 440 dp, en laissant 360 dp au détail. */
private fun largeurListe(largeur: Dp): Dp =
    (largeur * 0.4f).coerceAtLeast(440.dp).coerceAtMost(largeur - 360.dp)

/**
 * Sessions (onglet) : toutes les sessions de la tablette, les plus récentes d'abord, filtrables par
 * type (Inventaire, Pré-commande, et Entrée / Sortie seulement s'il en reste) et « À envoyer ».
 *
 * Toucher une session l'ouvre là où elle se poursuit : [onOuvrirSession] reçoit la session, et le
 * graphe choisit la route par son statut (`PresentationSessions.routeOuverture` : un brouillon se
 * reprend dans la Saisie, le reste va au Détail). Sur un écran large, une session clôturée
 * s'affiche dans le volet de droite sans quitter la liste ; un brouillon ouvre toujours la Saisie.
 *
 * L'export CSV et l'envoi vivent dans le Détail : la liste n'a plus de bouton d'export par ligne
 * ni de « dernière clôturée », qui exportaient sans montrer ce qui partait.
 */
@Composable
fun EcranSessions(
    onOuvrirSession: (SessionEntity) -> Unit,
    onNouvelleSession: () -> Unit,
    onReprendreSaisie: (idSession: Long) -> Unit,
    viewModel: HistoriqueViewModel = hiltViewModel(),
    filtreAEnvoyerDemande: Boolean = false,
    onFiltreDemandeApplique: () -> Unit = {},
) {
    val etat by viewModel.etat.observeAsState()
    // Ouvert depuis l'Accueil (« et N autres ») : toutes les sessions à envoyer, quel que soit le type.
    LaunchedEffect(filtreAEnvoyerDemande) {
        if (filtreAEnvoyerDemande) {
            viewModel.filtrer(null)
            viewModel.filtrerAEnvoyer(true)
            onFiltreDemandeApplique()
        }
    }
    var selection by rememberSaveable { mutableStateOf<Long?>(null) }
    val repli = rememberRepliBandeau()

    Scaffold(
        modifier = Modifier.nestedScroll(repli.nestedScrollConnection),
        topBar = {
            BandeauEntete(
                titre = "Sessions",
                sousTitre = etat?.let { "${pluriel(it.nbTotal, "session")} sur la tablette" },
                chiffreCle = etat?.let { e -> { ChiffreCle(e.nbAEnvoyer.toString(), "à envoyer") } },
                repli = repli,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { marges ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(marges)) {
            val largeur = maxWidth
            if (largeur >= LARGEUR_DEUX_VOLETS) {
                Row(Modifier.fillMaxSize()) {
                    ContenuSessions(
                        etat = etat,
                        onFiltreType = viewModel::filtrer,
                        onAEnvoyer = viewModel::filtrerAEnvoyer,
                        onAbandonnees = viewModel::filtrerAbandonnees,
                        onSession = { s ->
                            if (s.statut == StatutSession.BROUILLON) onOuvrirSession(s) else selection = s.idSession
                        },
                        onNouvelleSession = onNouvelleSession,
                        idSelectionne = selection,
                        // Assez large pour les puces et une ligne de métadonnées sans retour.
                        modifier = Modifier.width(largeurListe(largeur)).fillMaxHeight(),
                    )
                    VerticalDivider()
                    val id = selection
                    if (id == null) {
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            EtatVide(
                                icone = Icons.AutoMirrored.Filled.List,
                                titre = "Aucune session choisie",
                                message = "Touchez une session de la liste pour en voir les articles, l'envoyer ou l'exporter.",
                            )
                        }
                    } else {
                        PanneauDetail(
                            idSession = id,
                            onReprendreSaisie = onReprendreSaisie,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            } else {
                ContenuSessions(
                    etat = etat,
                    onFiltreType = viewModel::filtrer,
                    onAEnvoyer = viewModel::filtrerAEnvoyer,
                        onAbandonnees = viewModel::filtrerAbandonnees,
                    onSession = onOuvrirSession,
                    onNouvelleSession = onNouvelleSession,
                    idSelectionne = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * La liste et ses filtres, sans ViewModel (aperçus, tests). [etat] `null` : première lecture en
 * cours.
 */
@Composable
fun ContenuSessions(
    etat: EtatSessions?,
    onFiltreType: (String?) -> Unit,
    onAEnvoyer: (Boolean) -> Unit,
    onSession: (SessionEntity) -> Unit,
    onNouvelleSession: () -> Unit,
    idSelectionne: Long?,
    modifier: Modifier = Modifier,
    onAbandonnees: (Boolean) -> Unit = {},
) {
    Column(modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        // Pas de return@Column : un retour anticipé dans un lambda composable inline déséquilibre
        // les groupes du compilateur Compose 1.5 (IntStack.peek2 au premier rendu).
        if (etat == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            ListeOuVide(etat, onFiltreType, onAEnvoyer, onAbandonnees, onSession, onNouvelleSession, idSelectionne)
        }
    }
}

@Composable
private fun ListeOuVide(
    etat: EtatSessions,
    onFiltreType: (String?) -> Unit,
    onAEnvoyer: (Boolean) -> Unit,
    onAbandonnees: (Boolean) -> Unit,
    onSession: (SessionEntity) -> Unit,
    onNouvelleSession: () -> Unit,
    idSelectionne: Long?,
) {
    if (etat.nbTotal > 0) Filtres(etat, onFiltreType, onAEnvoyer, onAbandonnees)

    if (etat.sessions.isEmpty()) {
        val vide = PresentationSessions.etatVide(
            etat.filtreType, etat.aEnvoyerSeulement, aucuneSession = etat.nbTotal == 0,
            abandonneesSeulement = etat.abandonneesSeulement,
        )
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EtatVide(
                icone = if (etat.aEnvoyerSeulement) Icons.Filled.CheckCircle
                else if (etat.nbTotal == 0) Icons.AutoMirrored.Filled.List else Icons.Filled.Search,
                titre = vide.titre,
                message = vide.message,
                action = when {
                    etat.nbTotal == 0 -> { { Button(onClick = onNouvelleSession) { Text("Nouvelle session") } } }
                    vide.proposerTout -> {
                        {
                            TextButton(onClick = { onFiltreType(null); onAEnvoyer(false); onAbandonnees(false) }) {
                                Text("Voir toutes les sessions")
                            }
                        }
                    }
                    else -> null
                },
            )
        }
    } else {
        val reduites = animationsReduites
        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
        ) {
            items(etat.sessions, key = { it.idSession }) { session ->
                Column(
                    Modifier.animateItem(
                        fadeInSpec = if (reduites) null else MouvementStockCollect.ressort(),
                        placementSpec = if (reduites) null else MouvementStockCollect.ressort(),
                        fadeOutSpec = if (reduites) null else MouvementStockCollect.ressort(),
                    ),
                ) {
                    ElementSession(session, selectionne = session.idSession == idSelectionne, onClick = { onSession(session) })
                    HorizontalDivider(Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}

/** Puces de filtre, renvoyées à la ligne plutôt que rognées au bord d'un volet étroit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Filtres(
    etat: EtatSessions,
    onFiltreType: (String?) -> Unit,
    onAEnvoyer: (Boolean) -> Unit,
    onAbandonnees: (Boolean) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Puce("Tous", etat.filtreType == null, Modifier.testTag(TagsSessions.PUCE_TOUS)) { onFiltreType(null) }
        etat.typesFiltrables.forEach { type ->
            Puce(PresentationSessions.libellePuce(type), etat.filtreType == type, Modifier.testTag(TagsSessions.puceType(type))) {
                onFiltreType(type)
            }
        }
        Puce(
            libelle = "À envoyer (${etat.nbAEnvoyer})",
            choisie = etat.aEnvoyerSeulement,
            modifier = Modifier.testTag(TagsSessions.PUCE_A_ENVOYER),
        ) { onAEnvoyer(!etat.aEnvoyerSeulement) }
        // Seulement si la tablette en porte (TASK-31), comme les puces Entrée / Sortie.
        if (etat.nbAbandonnees > 0) {
            Puce(
                libelle = "Abandonnées (${etat.nbAbandonnees})",
                choisie = etat.abandonneesSeulement,
                modifier = Modifier.testTag(TagsSessions.PUCE_ABANDONNEES),
            ) { onAbandonnees(!etat.abandonneesSeulement) }
        }
    }
}

@Composable
private fun Puce(libelle: String, choisie: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilterChip(
        selected = choisie,
        onClick = onClick,
        label = { Text(libelle, maxLines = 1) },
        leadingIcon = if (choisie) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
        } else null,
        modifier = modifier,
    )
}

@Composable
private fun ElementSession(session: SessionEntity, selectionne: Boolean, onClick: () -> Unit) {
    val commande = session.typeOperation == TypeOperation.COMMANDE
    // Ni un brouillon ni un brouillon abandonné n'ont d'état d'envoi à montrer.
    // Un inventaire partagé n'a pas d'état d'envoi unique : sa pastille dit l'état du document Odoo.
    val envoyable = (session.statut == StatutSession.CLOTUREE || session.statut == StatutSession.EXPORTEE) &&
        PresentationSessions.estEnvoyable(session) && !InventairePartage.concerne(session)
    val fond = if (selectionne) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(fond)
            // Seulement la session affichée dans le volet : sur téléphone, rien n'est « sélectionné »
            // et TalkBack n'a pas à dire « non sélectionné » à chaque ligne.
            .then(if (selectionne) Modifier.semantics { selected = true } else Modifier)
            .clickable(
                role = Role.Button,
                onClickLabel = if (session.statut == StatutSession.BROUILLON) "reprendre la saisie" else "voir le détail",
                onClick = onClick,
            )
            .testTag(TagsSessions.session(session.idSession))
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                libelleSession(session),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PastilleSession(session)
        }
        if (commande) {
            // Client puis numéro, chacun sur sa ligne (voir CarteSessionEnCours de l'accueil).
            session.nomClient?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            session.numDocument?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        LigneMeta(session)
        if (envoyable) {
            PastilleEnvoi(session.statutSync, modifier = Modifier.padding(top = 4.dp), catalogue = session.catalogue)
            if (session.statutSync == StatutSync.ECHEC_SYNC && !session.messageErreurSync.isNullOrBlank()) {
                Text(
                    session.messageErreurSync,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * « 21/10/2026 09:12 · DEPOT CENTRAL… · 4 lignes » sur une seule ligne : seul le dépôt se coupe,
 * la date et le nombre de lignes (insécable) restent entiers.
 */
@Composable
private fun LigneMeta(session: SessionEntity) {
    val style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
    val couleur = MaterialTheme.colorScheme.onSurfaceVariant
    val lieu = session.lieu?.takeIf { it.isNotBlank() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${DateUtils.toDisplay(session.dateHeureDebut)} · ", style = style, color = couleur, maxLines = 1, softWrap = false)
        if (lieu != null) {
            Text(
                lieu,
                style = style,
                color = couleur,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text(" · ", style = style, color = couleur, maxLines = 1, softWrap = false)
        }
        Text(
            "${session.nbLignes}\u00A0${if (session.nbLignes > 1) "lignes" else "ligne"}",
            style = style,
            color = couleur,
            maxLines = 1,
            softWrap = false,
        )
    }
}

// ---- Aperçus -------------------------------------------------------------------------------

private fun sessionsApercu(): List<SessionEntity> = listOf(
    SessionEntity(
        idSession = 5, typeOperation = TypeOperation.INVENTAIRE, dateHeureDebut = "2026-10-20T09:12:00",
        statut = StatutSession.BROUILLON, lieu = "DEPOT CENTRAL DEMO", nbLignes = 47,
    ),
    SessionEntity(
        idSession = 4, typeOperation = TypeOperation.COMMANDE, dateHeureDebut = "2026-10-19T16:40:00",
        statut = StatutSession.CLOTUREE, lieu = "DEPOT CENTRAL DEMO", nbLignes = 3,
        statutSync = StatutSync.ECHEC_SYNC, nomClient = "Mme A. Diallo", numDocument = "CMD-DEMO01-T1-20261019-0003",
        messageErreurSync = "Serveur injoignable. Vérifiez que la tablette est sur le WiFi de l'entrepôt, puis réessayez.",
    ),
    SessionEntity(
        idSession = 3, typeOperation = TypeOperation.INVENTAIRE, dateHeureDebut = "2026-10-18T08:05:00",
        statut = StatutSession.EXPORTEE, lieu = "DEPOT CENTRAL DEMO", nbLignes = 128,
        statutSync = StatutSync.SYNCHRONISEE,
    ),
    SessionEntity(
        idSession = 1, typeOperation = TypeOperation.SORTIE, dateHeureDebut = "2025-06-02T10:00:00",
        statut = StatutSession.EXPORTEE, lieu = "Magasin 2", nbLignes = 1,
    ),
)

private fun etatApercu(sessions: List<SessionEntity> = sessionsApercu()) = EtatSessions(
    sessions = sessions,
    filtreType = null,
    aEnvoyerSeulement = false,
    typesFiltrables = PresentationSessions.typesFiltrables(sessions),
    nbTotal = sessions.size,
    nbAEnvoyer = sessions.count(PresentationSessions::estAEnvoyer),
)

@ApercusClairSombre
@Composable
private fun ApercuSessions() {
    StockCollectTheme {
        Scaffold(topBar = {
            BandeauEntete(
                titre = "Sessions", sousTitre = "4 sessions sur la tablette",
                chiffreCle = { ChiffreCle("1", "à envoyer") }, windowInsets = WindowInsets(0),
            )
        }) { marges ->
            ContenuSessions(etatApercu(), {}, {}, {}, {}, idSelectionne = null, modifier = Modifier.padding(marges))
        }
    }
}

@ApercusClairSombre
@Composable
private fun ApercuSessionsVide() {
    StockCollectTheme {
        Scaffold { marges ->
            ContenuSessions(
                etatApercu().copy(sessions = emptyList(), aEnvoyerSeulement = true),
                {}, {}, {}, {}, idSelectionne = null, modifier = Modifier.padding(marges),
            )
        }
    }
}
