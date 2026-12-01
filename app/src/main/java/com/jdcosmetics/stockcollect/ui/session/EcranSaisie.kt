package com.jdcosmetics.stockcollect.ui.session

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.domain.ArticleSaisie
import com.jdcosmetics.stockcollect.domain.versSaisie
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.domain.service.LignesOdoo
import com.jdcosmetics.stockcollect.domain.service.ListeInventaire
import com.jdcosmetics.stockcollect.domain.service.ResteACompter
import com.jdcosmetics.stockcollect.domain.service.totalIndicatif
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.composants.CollecterScansMateriels
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.ui.composants.libelleStatutSession
import com.jdcosmetics.stockcollect.ui.composants.rememberRetourScan
import com.jdcosmetics.stockcollect.util.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Au-delà, la saisie passe en deux volets : liste à gauche, scan et recherche à droite. */
private const val LARGEUR_DEUX_VOLETS_DP = 600

/**
 * Saisie : le cœur du comptage.
 *
 * - **Inventaire** : chaque scan (caméra ou douchette) compte +1 sans quitter l'écran — bip et
 *   vibration, la ligne remonte en tête, s'éclaire et affiche « +1 » ~1,2 s, Snackbar « Annuler »
 *   qui défait exactement ce +1. Un article choisi dans la recherche compte +1 de la même façon :
 *   un seul geste à apprendre, et la quantité se corrige juste après sur la ligne, au stepper.
 * - **Pré-commande** : le scan (ou le choix dans la recherche) ouvre la feuille de quantité, au
 *   prix rayon figé.
 * - Code inconnu : vibration distincte et Snackbar « Code-barres inconnu », avec « Rechercher »
 *   pour chercher l'article par son nom — jamais d'impasse muette.
 * - Ligne balayée : retirée tout de suite, Snackbar « Annuler » qui la remet telle quelle.
 *
 * @param cameraDisponible faux pour les tests (pas de demande de permission caméra).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EcranSaisie(
    vm: SaisieViewModel,
    idSession: Long,
    onRetour: () -> Unit,
    onCloturee: (idSession: Long) -> Unit,
    cameraDisponible: Boolean = true,
    onAbandonnee: () -> Unit = {},
    onFermeeDansOdoo: (idSession: Long) -> Unit = onCloturee,
) {
    val session by vm.sessionCourante.observeAsState()
    val lignes by vm.lignes.observeAsState(emptyList())
    val recents by vm.recents.observeAsState(emptyList())
    val stockLignes by vm.stockLignes.observeAsState(emptyMap())
    val resultats by vm.searchResults.observeAsState(emptyList())
    val retours by vm.retours.observeAsState(emptyList())
    val aQuantifier by vm.articleAQuantifier.observeAsState()
    val aLot by vm.articleALot.observeAsState()
    val ajoutRefuse by vm.ajoutRefuse.observeAsState()
    val etat by vm.uiState.observeAsState(SaisieUiState.Idle)
    val envoiPartage by vm.envoiPartage.observeAsState()
    val refusLigne by vm.refusLigne.observeAsState()
    val lignesOdoo by vm.lignesOdoo.observeAsState(emptyList())
    val resteACompter by vm.resteACompter.observeAsState()
    val stockCatalogueOdoo by vm.stockCatalogueOdoo.observeAsState(StockCatalogueOdoo())
    val listeInventaire by vm.listeInventaire.observeAsState()
    val preparations by vm.preparations.observeAsState(emptyMap())
    /** La liste de l'inventaire ouverte : null fermée, sinon avec « À compter » au départ ou non. */
    var listeOuverte by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var aSaisir by remember { mutableStateOf<ListeInventaire.Element?>(null) }
    /** Ligne en conflit dont l'utilisateur ouvre le choix : nom de l'article et ligne Odoo. */
    var conflitOuvert by remember { mutableStateOf<Pair<String, LigneOdooEntity>?>(null) }

    val retourScan = rememberRetourScan()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val focusRecherche = remember { FocusRequester() }
    val focusRacine = remember { FocusRequester() }
    val dateStock by vm.dateStockLignes.observeAsState()
    val listState = rememberLazyListState()
    val reduites = animationsReduites

    var recherche by rememberSaveable { mutableStateOf("") }
    var rechercheFocalisee by remember { mutableStateOf(false) }
    var feuilleCloture by rememberSaveable { mutableStateOf(false) }
    var sessionVide by rememberSaveable { mutableStateOf(false) }
    var clotureEnCours by remember { mutableStateOf(false) }
    var menuOuvert by remember { mutableStateOf(false) }
    var confirmerAbandon by rememberSaveable { mutableStateOf(false) }
    var parti by remember { mutableStateOf(false) }
    /** Ligne mise en évidence : code produit, libellé affiché (« +1 »), jeton du retour. */
    var evidence by remember { mutableStateOf<Triple<String, String, Long>?>(null) }
    val (cameraDepliee, changerCamera) = rememberCameraDepliee()

    // Ouverte directement (Accueil → Reprendre), la saisie charge sa session elle-même.
    LaunchedEffect(idSession) {
        if (vm.getIdSessionCourante() != idSession) vm.chargerSessionExistante(idSession)
    }
    /** Focus rendu à la cible invisible de l'écran (voir [CibleFocusRacine]). */
    fun focusSurRacine() {
        runCatching { focusRacine.requestFocus() }
    }

    // Le stock a pu être téléchargé pendant qu'on était ailleurs. Et le focus va à la cible
    // invisible : une douchette (mode non tactile) ne doit jamais cercler ni « cliquer » Retour.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        vm.rafraichirStock()
        focusSurRacine()
    }

    val sessionCourante = session?.takeIf { it.idSession == idSession }
    val commande = sessionCourante?.typeOperation == TypeOperation.COMMANDE
    // Inventaire Odoo partagé (TASK-34.2) : pas de clôture, « Envoyer » se répète, l'état est
    // celui du document Odoo.
    val partage = sessionCourante?.let(InventairePartage::concerne) == true
    val nonTransmises = if (partage) InventairePartage.nombreNonTransmises(lignes) else 0
    val abandonnable = sessionCourante?.let { InventairePartage.abandonnable(it, lignes) } ?: true
    // Valeurs du document Odoo (TASK-34.4), copie lue au dernier envoi ou « Rafraîchir ».
    val odooParCle = remember(sessionCourante, lignesOdoo) {
        sessionCourante?.takeIf { partage }?.let { LignesOdoo.parCle(it, lignesOdoo) } ?: emptyMap()
    }
    // Inventaire complet (TASK-34.6) : On Hand et écart en direct, recalculés à chaque quantité.
    val complet = sessionCourante?.let(ResteACompter::concerne) == true
    val documentLu = odooParCle.isNotEmpty()
    val valeursEnDirect: ((LigneCollecteEntity, LigneOdooEntity?) -> String)? = if (complet) {
        { ligne, o ->
            LignesOdoo.texteEnDirect(
                LignesOdoo.enDirect(ligne, o, documentLu, ligne.idProduitOdoo?.let { stockCatalogueOdoo.parId[it] }),
                avecLot = ligne.lot != null,
            )
        }
    } else {
        null
    }
    val enteteOdoo = if (!partage || sessionCourante == null) {
        null
    } else if (complet) {
        LignesOdoo.provenanceStock(documentLu, sessionCourante.etatOdooLuLe, stockCatalogueOdoo.deLEmplacement, stockCatalogueOdoo.luLe)
    } else if (lignesOdoo.isEmpty()) {
        "Stock et écarts Odoo connus après le premier envoi"
    } else {
        LignesOdoo.provenance(sessionCourante)
    }
    val avisConflits = if (partage) LignesOdoo.avisConflits(LignesOdoo.nombreConflits(lignes, odooParCle)) else null
    val choixConflitPossible = partage && sessionCourante?.statut == StatutSession.BROUILLON

    fun partirVersFin() {
        if (parti) return
        parti = true
        onCloturee(idSession)
    }

    fun partirVersAccueil() {
        if (parti) return
        parti = true
        onAbandonnee()
    }

    fun partirVersDetail() {
        if (parti) return
        parti = true
        onFermeeDansOdoo(idSession)
    }

    // Une session déjà clôturée ne se saisit plus : direction la fin de clôture. Un brouillon
    // abandonné (ouvert par un lien périmé) ne mène pas à la fin de clôture, mais à l'Accueil.
    // Un inventaire partagé fermé dans Odoo va au Détail — après le dialogue qui le dit, si c'est
    // un envoi ou une relecture d'ici qui l'a appris.
    LaunchedEffect(sessionCourante?.statut, envoiPartage) {
        when (sessionCourante?.statut) {
            null, StatutSession.BROUILLON -> Unit
            StatutSession.ABANDONNEE -> partirVersAccueil()
            else -> when {
                !partage -> partirVersFin()
                envoiPartage is EnvoiPartage.Clos || envoiPartage is EnvoiPartage.EnCours -> Unit
                else -> partirVersDetail()
            }
        }
    }

    LaunchedEffect(etat) {
        when (etat) {
            SaisieUiState.SessionCloturee -> {
                clotureEnCours = false
                feuilleCloture = false
                vm.resetState()
                partirVersFin()
            }
            is SaisieUiState.Erreur -> clotureEnCours = false
            SaisieUiState.SessionAbandonnee -> {
                confirmerAbandon = false
                vm.resetState()
                partirVersAccueil()
            }
            else -> Unit
        }
    }

    val jobSnackbar = remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(recherche) {
        // Petite attente : on ne relance pas une requête à chaque lettre tapée.
        delay(150)
        vm.rechercherArticles(recherche.trim())
    }

    fun montrerSnackbar(message: String, action: String?, onAction: () -> Unit) {
        // Un nouveau retour remplace l'ancien, y compris ceux encore en file : sans l'annulation
        // du job précédent, cinq scans rapides empilaient cinq « +1 / Annuler » et le « Annuler »
        // d'un retrait de ligne, arrivé derrière, défaisait un ancien +1 au lieu de remettre la ligne.
        jobSnackbar.value?.cancel()
        jobSnackbar.value = scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val resultat = snackbar.showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Short)
            if (resultat == SnackbarResult.ActionPerformed) onAction()
        }
    }

    // Retours de scan : bip / vibration, mise en évidence et Snackbar dans le même passage.
    LaunchedEffect(retours) {
        retours.forEach { r ->
            when (r) {
                is RetourSaisie.Ajoute -> {
                    retourScan.succes()
                    val ajout = "+" + formatUnites(r.annulation.quantiteAjoutee)
                    evidence = Triple(r.annulation.cle, ajout, r.jeton)
                    montrerSnackbar("${r.nomProduit} : $ajout", "Annuler") { vm.annulerAjout(r.annulation) }
                }
                is RetourSaisie.Reconnu -> retourScan.succes()
                is RetourSaisie.Inconnu -> {
                    retourScan.inconnu()
                    montrerSnackbar("Code-barres inconnu : ${r.codeBarre}", "Rechercher") {
                        recherche = ""
                        runCatching { focusRecherche.requestFocus() }
                    }
                }
                is RetourSaisie.Refuse -> retourScan.inconnu()
            }
            vm.retourTraite(r.jeton)
        }
    }

    LaunchedEffect(evidence) {
        if (evidence != null) {
            delay(DUREE_MISE_EN_EVIDENCE_MS)
            evidence = null
        }
    }

    val ordonnees = remember(lignes, recents) { ordonnerLignes(lignes, recents) }
    // La ligne qui vient d'être comptée passe en tête : on y remonte pour qu'elle se voie. Sans
    // cela, la liste garde à l'écran l'ancienne première ligne et la nouvelle reste au-dessus.
    val premiere = ordonnees.firstOrNull()?.cle
    LaunchedEffect(premiere, evidence?.third) {
        val code = evidence?.first ?: return@LaunchedEffect
        if (code == premiere && (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)) {
            if (reduites) listState.scrollToItem(0) else listState.animateScrollToItem(0)
        }
    }

    // La douchette compte tant que l'écran est au premier plan et qu'aucun champ n'a le focus
    // (sinon elle tape dans le champ, règle de ScannerMateriel).
    // Une rafale mal terminée (Entrée trop tardif, code trop court) est signalée, jamais laissée
    // activer un bouton.
    CollecterScansMateriels(
        onIllisible = {
            retourScan.inconnu()
            montrerSnackbar("Code-barres mal lu : scannez à nouveau", null) {}
        },
    ) { code -> vm.traiterCode(code) }

    val unites = totalUnites(lignes)
    val total = if (commande) totalIndicatif(lignes) else null

    Scaffold(
        topBar = {
            BandeauEntete(
                titre = sessionCourante?.let { libelleSession(it) } ?: "Saisie",
                sousTitre = sessionCourante?.let { if (partage) contextePartage(it, nonTransmises) else contexteSession(it) },
                sousTitreLignes = if (partage) 2 else 1, // état + reste à envoyer + emplacement
                onRetour = onRetour,
                actions = {
                    if (partage) {
                        val enCours = envoiPartage is EnvoiPartage.EnCours
                        TextButton(
                            onClick = {
                                focus.clearFocus()
                                focusSurRacine()
                                vm.envoyerPartage()
                            },
                            enabled = sessionCourante?.statut == StatutSession.BROUILLON && !enCours,
                            colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(TagsSaisie.ENVOYER),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(if (enCours) "Envoi…" else "Envoyer")
                        }
                    } else TextButton(
                        onClick = {
                            // Une quantité tapée sans « Entrée » s'écrit à la perte du focus.
                            focus.clearFocus()
                            focusSurRacine()
                            if (lignes.isEmpty()) sessionVide = true else feuilleCloture = true
                        },
                        enabled = sessionCourante?.statut == StatutSession.BROUILLON,
                        colors = ButtonDefaults.textButtonColors(contentColor = LocalContentColor.current),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag(TagsSaisie.CLOTURER),
                    ) {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Clôturer")
                    }
                    // Abandonner reste caché derrière le menu : c'est l'exception, pas l'acte suivant.
                    if (!partage || abandonnable || sessionCourante?.inventaireOdooId != null) Box {
                        IconButton(
                            onClick = { menuOuvert = true },
                            enabled = sessionCourante?.statut == StatutSession.BROUILLON,
                            modifier = Modifier.testTag(TagsSaisie.MENU),
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Plus d'actions")
                        }
                        DropdownMenu(expanded = menuOuvert, onDismissRequest = { menuOuvert = false }) {
                            if (partage && sessionCourante?.inventaireOdooId != null) {
                                DropdownMenuItem(
                                    text = { Text("Rafraîchir l'état Odoo") },
                                    leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                                    onClick = {
                                        menuOuvert = false
                                        vm.rafraichirEtatOdoo()
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag(TagsSaisie.RAFRAICHIR),
                                )
                            }
                            if (abandonnable) DropdownMenuItem(
                                text = { Text("Abandonner le brouillon") },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = {
                                    menuOuvert = false
                                    focus.clearFocus()
                                    focusSurRacine()
                                    confirmerAbandon = true
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag(TagsSaisie.ABANDONNER),
                            )
                        }
                    }
                },
                chiffreCle = {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ChiffreCle(lignes.size.toString(), if (lignes.size > 1) "articles" else "article")
                        ChiffreCle(formatUnites(unites), libelleUnites(unites))
                        if (total != null) ChiffreCle(FormatUtils.formatPrix(total), "indicatif")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { marges ->
        CibleFocusRacine(focusRacine)
        val deuxVolets = LocalConfiguration.current.screenWidthDp >= LARGEUR_DEUX_VOLETS_DP
        val enRecherche = recherche.trim().length >= 2
        // Caméra en pause derrière toute feuille ou tout dialogue : un code lu à travers ne doit
        // rien compter que le magasinier ne voie.
        val cameraActive = aQuantifier == null && aLot == null && !feuilleCloture && ajoutRefuse == null && !sessionVide &&
            etat !is SaisieUiState.Erreur && !confirmerAbandon && !menuOuvert && refusLigne == null && conflitOuvert == null && listeOuverte == null && aSaisir == null &&
            (envoiPartage == null || envoiPartage is EnvoiPartage.EnCours)

        val panneauScan: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BandeScan(
                    cameraDisponible = cameraDisponible,
                    cameraDepliee = cameraDepliee,
                    onCameraDepliee = changerCamera,
                    cameraActive = cameraActive,
                    scannerPret = !rechercheFocalisee,
                    hauteurCamera = if (deuxVolets) 240.dp else 160.dp,
                    onCode = { code -> vm.traiterCode(code) },
                )
                ChampRecherche(
                    valeur = recherche,
                    onValeurChange = { recherche = it },
                    indication = "Rechercher par nom ou code",
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRecherche)
                        .onFocusChanged { rechercheFocalisee = it.isFocused },
                )
            }
        }

        val choisir: (ArticleSaisie) -> Unit = { article ->
            recherche = ""
            focus.clearFocus()
            focusSurRacine()
            vm.choisirArticle(article)
        }

        val listeLignes: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier) {
                // Inventaire complet (TASK-34.5) : ce que personne n'a encore compté.
                if (sessionCourante?.statut == StatutSession.BROUILLON) {
                    resteACompter?.let {
                        BandeauResteACompter(
                            it,
                            onOuvrir = { listeOuverte = true },
                            onListeComplete = { listeOuverte = false }.takeIf { listeInventaire != null },
                        )
                    }
                }
                ListeLignes(
                    lignes = ordonnees,
                    stock = stockLignes,
                    dateStock = dateStock,
                    evidence = evidence,
                    commande = commande,
                    partage = partage,
                    odoo = odooParCle,
                    enteteOdoo = enteteOdoo,
                    avisConflits = avisConflits,
                    valeursEnDirect = valeursEnDirect,
                    onConflit = if (choixConflitPossible) {
                        { ligne, o -> conflitOuvert = ligne.nomProduitSnap to o }
                    } else {
                        null
                    },
                    listState = listState,
                    onQuantite = { ligne, q -> vm.mettreAJourQuantite(ligne, q) },
                    onSupprimer = { ligne ->
                        vm.supprimerLigne(ligne)
                        montrerSnackbar("${ligne.nomProduitSnap} retiré", "Annuler") { vm.restaurerLigne(ligne) }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (deuxVolets) {
            Row(
                Modifier
                    .fillMaxSize()
                    .padding(marges),
            ) {
                listeLignes(Modifier.weight(1f).fillMaxHeight())
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    Modifier
                        .width(380.dp)
                        .fillMaxHeight()
                        .padding(top = 16.dp),
                ) {
                    panneauScan(Modifier.padding(horizontal = 16.dp))
                    if (enRecherche) {
                        ListeResultats(resultats, vm, commande, choisir, Modifier.weight(1f))
                    }
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(marges),
            ) {
                panneauScan(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp))
                if (enRecherche) {
                    ListeResultats(resultats, vm, commande, choisir, Modifier.weight(1f))
                } else {
                    listeLignes(Modifier.weight(1f))
                }
            }
        }
    }

    aLot?.let { enAttente ->
        FeuilleLot(
            enAttente = enAttente,
            onAjouter = { lot, q -> vm.ajouterAvecLot(enAttente, lot, q) },
            onFermer = vm::fermerFeuilleLot,
        )
    }
    aQuantifier?.let { enAttente ->
        FeuilleQuantiteCommande(
            enAttente = enAttente,
            onAjouter = { q -> vm.ajouterALaCommande(enAttente, q) },
            onFermer = vm::fermerFeuilleCommande,
        )
    }

    if (feuilleCloture) {
        FeuilleCloture(
            session = sessionCourante,
            lignes = ordonnees,
            enCours = clotureEnCours,
            onConfirmer = {
                clotureEnCours = true
                vm.cloturer()
            },
            onFermer = { feuilleCloture = false },
        )
    }

    if (sessionVide) {
        AlertDialog(
            onDismissRequest = { sessionVide = false },
            title = { Text("Aucun article dans cette session") },
            text = {
                Text(
                    "Il n'y a rien à clôturer. Scannez un code-barres, ou cherchez un article par " +
                        "son nom, pour l'ajouter à la session."
                )
            },
            confirmButton = { TextButton(onClick = { sessionVide = false }) { Text("Continuer la saisie") } },
        )
    }

    refusLigne?.let { message ->
        AlertDialog(
            onDismissRequest = vm::refusLigneTraite,
            title = { Text("Article non retiré") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = vm::refusLigneTraite) { Text("Fermer") } },
        )
    }

    // Envoi ou relecture d'un inventaire partagé : un succès simple passe par la Snackbar (on
    // renvoie souvent), le reste — articles non reconnus, échec, document fermé — par un dialogue.
    LaunchedEffect(envoiPartage) {
        val r = envoiPartage
        if (r is EnvoiPartage.Reussi && !r.message.contains("\n\n")) {
            montrerSnackbar(r.message, null) {}
            vm.envoiPartageTraite()
        }
    }
    when (val r = envoiPartage) {
        is EnvoiPartage.Reussi -> if (r.message.contains("\n\n")) {
            AlertDialog(
                onDismissRequest = vm::envoiPartageTraite,
                title = { Text("Comptages envoyés") },
                text = { Text(r.message) },
                confirmButton = { TextButton(onClick = vm::envoiPartageTraite) { Text("Fermer") } },
            )
        }
        is EnvoiPartage.Echec -> AlertDialog(
            onDismissRequest = vm::envoiPartageTraite,
            title = { Text("L'envoi n'a pas eu lieu") },
            text = { Text(r.message) },
            confirmButton = { TextButton(onClick = vm::envoiPartageTraite) { Text("Fermer") } },
        )
        is EnvoiPartage.Clos -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Inventaire fermé dans Odoo") },
            text = { Text(r.message) },
            confirmButton = {
                TextButton(onClick = {
                    vm.envoiPartageTraite()
                    partirVersDetail()
                }) { Text("Voir la session") }
            },
        )
        else -> Unit
    }

    val liste = listeInventaire
    val aCompterAuDepart = listeOuverte
    if (aCompterAuDepart != null && liste != null && sessionCourante != null) {
        FeuilleListeInventaire(
            liste = liste,
            session = sessionCourante,
            preparation = preparations[sessionCourante.idSession],
            aCompterAuDepart = aCompterAuDepart,
            rafraichissementEnCours = envoiPartage is EnvoiPartage.EnCours,
            saisiePossible = sessionCourante.statut == StatutSession.BROUILLON,
            onRafraichir = vm::rafraichirEtatOdoo,
            onSaisir = { e ->
                val article = e.article
                if (e.lotAChoisir && article != null) {
                    listeOuverte = null
                    vm.choisirArticle(article.versSaisie())
                } else {
                    aSaisir = e
                }
            },
            onFermer = { listeOuverte = null },
        )
    }
    aSaisir?.let { e ->
        DialogueQuantiteListe(
            element = e,
            source = liste?.source ?: ListeInventaire.Source.AUCUNE,
            onValider = { q ->
                aSaisir = null
                vm.saisirQuantiteListe(e, q)
            },
            onFermer = { aSaisir = null },
        )
    }

    conflitOuvert?.let { (nom, odoo) ->
        DialogueConflitOdoo(
            nomArticle = nom,
            odoo = odoo,
            onConfirmer = { choix ->
                conflitOuvert = null
                vm.resoudreConflit(odoo, choix)
            },
            onFermer = { conflitOuvert = null },
        )
    }

    ajoutRefuse?.let { message ->
        AlertDialog(
            onDismissRequest = vm::resetAjoutRefuse,
            title = { Text("Article non ajouté") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = vm::resetAjoutRefuse) { Text("Fermer") } },
        )
    }

    if (confirmerAbandon && sessionCourante != null) {
        AlertDialog(
            onDismissRequest = { confirmerAbandon = false },
            title = { Text(TITRE_ABANDON) },
            text = { Text(texteAbandon(sessionCourante, lignes.size)) },
            confirmButton = {
                TextButton(
                    onClick = vm::abandonner,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag(TagsSaisie.CONFIRMER_ABANDON),
                ) { Text("Abandonner") }
            },
            dismissButton = { TextButton(onClick = { confirmerAbandon = false }) { Text("Garder") } },
        )
    }

    (etat as? SaisieUiState.AbandonImpossible)?.let { refus ->
        AlertDialog(
            onDismissRequest = {
                confirmerAbandon = false
                vm.resetState()
            },
            title = { Text("L'abandon n'a pas eu lieu") },
            text = { Text(refus.message) },
            confirmButton = {
                TextButton(onClick = {
                    confirmerAbandon = false
                    vm.resetState()
                }) { Text("Fermer") }
            },
        )
    }

    (etat as? SaisieUiState.Erreur)?.let { erreur ->
        AlertDialog(
            onDismissRequest = vm::resetState,
            title = { Text("La clôture n'a pas eu lieu") },
            text = { Text(erreur.message) },
            confirmButton = { TextButton(onClick = vm::resetState) { Text("Fermer") } },
        )
    }
}

/**
 * « Dépôt · Brouillon », ou pour une pré-commande « Client · CMD-…-0001 · Brouillon » : sur une
 * seule ligne du bandeau, le numéro raccourci à son compteur ([numDocumentCourt]) et un nom de
 * client long coupé — le numéro complet reste dans Détail et Fin de session.
 */
private fun contexteSession(session: SessionEntity): String {
    val statut = libelleStatutSession(session.statut)
    return if (session.typeOperation == TypeOperation.COMMANDE) {
        listOfNotNull(
            session.nomClient?.let { couperTexte(it, CLIENT_BANDEAU_MAX) },
            session.numDocument?.let(::numDocumentCourt),
            statut,
        ).joinToString(" · ")
    } else {
        listOfNotNull(session.lieu?.takeIf { it.isNotBlank() } ?: "Sans dépôt", statut).joinToString(" · ")
    }
}

@Composable
private fun ListeLignes(
    lignes: List<LigneCollecteEntity>,
    stock: Map<String, String>,
    dateStock: String?,
    evidence: Triple<String, String, Long>?,
    commande: Boolean,
    partage: Boolean,
    odoo: Map<String, LigneOdooEntity>,
    enteteOdoo: String?,
    avisConflits: String?,
    valeursEnDirect: ((LigneCollecteEntity, LigneOdooEntity?) -> String)?,
    onConflit: ((LigneCollecteEntity, LigneOdooEntity) -> Unit)?,
    listState: LazyListState,
    onQuantite: (LigneCollecteEntity, Double) -> Unit,
    onSupprimer: (LigneCollecteEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (lignes.isEmpty()) {
        Box(modifier.fillMaxWidth()) {
            EtatVide(
                icone = Icons.AutoMirrored.Filled.List,
                titre = "Aucun article pour l'instant",
                message = if (commande) {
                    "Scannez un article ou cherchez-le par son nom : vous choisirez ensuite la " +
                        "quantité commandée."
                } else {
                    "Scannez un code-barres : chaque scan compte 1. Vous pouvez aussi chercher un " +
                        "article par son nom ; la quantité se corrige sur la ligne."
                },
            )
        }
        return
    }
    val reduites = animationsReduites
    Column(modifier.fillMaxWidth()) {
        if (dateStock != null) {
            // La date de la copie, une fois pour toutes les lignes (chacune ne dit que sa quantité).
            Text(
                dateStock,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            )
        }
        if (enteteOdoo != null) {
            // La date des valeurs Odoo, une fois pour toutes : elles restent lisibles hors ligne.
            Text(
                enteteOdoo,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
                    .testTag(TagsValeursOdoo.PROVENANCE),
            )
        }
        avisConflits?.let { AvisConflitsOdoo(it) }
        LignesAnimees(
            lignes, stock, evidence, reduites, partage, odoo, valeursEnDirect, onConflit, listState, onQuantite, onSupprimer,
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun LignesAnimees(
    lignes: List<LigneCollecteEntity>,
    stock: Map<String, String>,
    evidence: Triple<String, String, Long>?,
    reduites: Boolean,
    partage: Boolean,
    odoo: Map<String, LigneOdooEntity>,
    valeursEnDirect: ((LigneCollecteEntity, LigneOdooEntity?) -> String)?,
    onConflit: ((LigneCollecteEntity, LigneOdooEntity) -> Unit)?,
    listState: LazyListState,
    onQuantite: (LigneCollecteEntity, Double) -> Unit,
    onSupprimer: (LigneCollecteEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .testTag(TagsSaisie.LISTE),
    ) {
        items(lignes, key = { it.idLigne }) { ligne ->
            val misEnEvidence = evidence?.first == ligne.cle
            Column(
                Modifier
                    // La ligne qui remonte passe au-dessus de ses voisines, pas dessous.
                    .zIndex(if (misEnEvidence) 1f else 0f)
                    .animateItem(
                        fadeInSpec = tween(MouvementStockCollect.FONDU_COURT_MS),
                        placementSpec = if (reduites) null else MouvementStockCollect.ressort(),
                        fadeOutSpec = tween(MouvementStockCollect.FONDU_COURT_MS),
                    ),
            ) {
                // Le stock Nirgescom ; une ligne Odoo n'en a pas, mais une ligne comptée dans un
                // sous-emplacement (liste de l'inventaire, TASK-34.8) y dit où, après le lot.
                val libelleStock = if (ligne.idProduitOdoo == null) {
                    stock[ligne.codeProduit]
                } else {
                    ligne.emplacementId?.let { id -> odoo[ligne.cle]?.let(LignesOdoo::nomEmplacement) ?: "emplacement $id" }
                }
                val ajoutAffiche = evidence?.takeIf { misEnEvidence }?.second
                val mention = mentionEnvoi(ligne, partage)
                // Inventaire complet (TASK-34.6) : la quantité en cours de frappe, pour l'écart en
                // direct ; elle n'est écrite qu'à la validation, comme toujours.
                var enCours by remember(ligne.idLigne) { mutableStateOf<Double?>(null) }
                val onSaisie: ((Double) -> Unit)? = if (valeursEnDirect != null) { q -> enCours = q } else null
                if (partage && !InventairePartage.retirable(ligne)) {
                    LigneSaisieEnvoyee(ligne, libelleStock, ajoutAffiche, { q -> onQuantite(ligne, q) }, mention, onSaisie = onSaisie)
                } else {
                    LigneSaisieBalayable(
                        ligne = ligne,
                        libelleStock = libelleStock,
                        ajoutAffiche = ajoutAffiche,
                        onQuantite = { q -> onQuantite(ligne, q) },
                        onSupprimer = { onSupprimer(ligne) },
                        mentionEnvoi = mention,
                        onSaisie = onSaisie,
                    )
                }
                if (partage) {
                    val o = odoo[ligne.cle]
                    // Une ligne jamais envoyée et que le document ne porte pas : rien à dire de
                    // plus que l'en-tête, tant qu'aucune valeur n'a été lue.
                    val choisir = onConflit?.let { f -> { x: LigneOdooEntity -> f(ligne, x) } }
                    if (valeursEnDirect != null && o?.enConflit != true) {
                        // Inventaire complet : On Hand et écart de la quantité en cours de saisie.
                        ValeursOdooLigne(ligne, o, choisir, texte = valeursEnDirect(ligne.copy(quantite = enCours ?: ligne.quantite), o))
                    } else if (o != null || ligne.quantiteEnvoyee != null || odoo.isNotEmpty()) {
                        ValeursOdooLigne(ligne, o, choisir)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun ListeResultats(
    resultats: List<ArticleSaisie>,
    vm: SaisieViewModel,
    commande: Boolean,
    onChoisir: (ArticleSaisie) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtre by vm.filtreEnStock.observeAsState()
    Column(modifier.fillMaxWidth()) {
        // « En stock ici » (TASK-33.4) : Odoo, catalogue avec stock. Les articles écartés sont
        // comptés et un geste les rend : un article à stock nul reste trouvable et comptable.
        filtre?.let { f ->
            FiltreStockRecherche(f, onBasculer = vm::basculerFiltreEnStock)
        }
        if (resultats.isEmpty()) {
            val masques = filtre?.takeIf { it.actif }?.masques ?: 0
            EtatVide(
                icone = Icons.Filled.Search,
                titre = if (masques > 0) "Aucun article en stock ici" else "Aucun article trouvé",
                message = if (masques > 0) {
                    "${pluriel(masques, "article")} sans stock dans l'emplacement " +
                        "${if (masques > 1) "correspondent" else "correspond"} : touchez « Tout afficher » " +
                        "pour ${if (masques > 1) "les" else "le"} compter."
                } else {
                    "Vérifiez l'orthographe ou cherchez par code produit. Un article absent " +
                        "du catalogue se crée dans ${if (vm.sessionOdoo) "Odoo" else "Nirgescom"}, puis " +
                        "mettez à jour le catalogue."
                },
            )
        } else {
            ListeResultatsTrouves(resultats, vm, commande, onChoisir, Modifier.weight(1f))
        }
    }
}

/** Puce « En stock ici » et, filtre actif, le nombre d'articles écartés avec « Tout afficher ». */
@Composable
private fun FiltreStockRecherche(filtre: FiltreEnStock, onBasculer: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp),
    ) {
        FilterChip(
            selected = filtre.actif,
            onClick = { onBasculer(!filtre.actif) },
            label = { Text("En stock ici") },
            leadingIcon = if (filtre.actif) {
                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            } else {
                null
            },
            modifier = Modifier.testTag(TagsSaisie.FILTRE_EN_STOCK),
        )
        if (filtre.actif && filtre.masques > 0) {
            Text(
                "+ ${filtre.masques} sans stock",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onBasculer(false) },
                modifier = Modifier.heightIn(min = 48.dp).testTag(TagsSaisie.TOUT_AFFICHER),
            ) { Text("Tout afficher") }
        }
    }
}

@Composable
private fun ListeResultatsTrouves(
    resultats: List<ArticleSaisie>,
    vm: SaisieViewModel,
    commande: Boolean,
    onChoisir: (ArticleSaisie) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag(TagsSaisie.RESULTATS),
    ) {
        // La clé est l'id Odoo pour un article Odoo : deux produits Odoo partagent parfois un code.
        items(resultats, key = { it.cle }) { article ->
            ResultatRecherche(
                article = article,
                libelleStock = if (article.idProduitOdoo == null) vm.libelleStockRecherche(article.codeProduit)
                else libelleStockOdoo(article.stock),
                commande = commande,
                onChoisir = { onChoisir(article) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
