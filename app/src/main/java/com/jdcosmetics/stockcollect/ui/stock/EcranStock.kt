package com.jdcosmetics.stockcollect.ui.stock

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.data.db.dao.ArticleStock
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.MagasinEntity
import com.jdcosmetics.stockcollect.domain.service.EtatStock
import com.jdcosmetics.stockcollect.domain.service.ModeStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ResultatStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockEnLigne
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.ui.parametres.ChampChoix
import com.jdcosmetics.stockcollect.ui.parametres.DialogueChoixDepot
import com.jdcosmetics.stockcollect.ui.parametres.LARGEUR_CONTENU
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/** Les trois onglets de l'écran Stock, dans l'ordre d'affichage. */
enum class OngletStock(val libelle: String) {
    MON_DEPOT("Mon dépôt"),
    AUTRE_DEPOT("Autre dépôt"),
    UN_ARTICLE("Un article"),
}

/**
 * Stock (onglet principal) : trois onglets.
 *
 * - **Mon dépôt** : la copie hors ligne du dépôt réglé ([StockViewModel], TASK-20), lisible sans
 *   réseau ; « inconnu » n'est jamais un zéro ; copie masquée si le dépôt réglé a changé.
 *   Une ligne touchée ouvre la fiche article ([onOuvrirArticle], TASK-30), comme en « Autre
 *   dépôt » ; la fiche d'un article absent du catalogue reste utile (code, stock en ligne).
 * - **Autre dépôt** : n'importe quel dépôt du cache, lu en direct dans Nirgescom
 *   ([StockEnLigneViewModel], TASK-23), rien n'est gardé.
 * - **Un article** : un article dans tous les dépôts, en direct. Le résultat s'affiche **dans
 *   l'onglet** (on reste dans Stock, avec ses onglets et l'actualisation) ; un lien ouvre la
 *   fiche article ([onOuvrirArticle]) pour le reste (codes-barres, scan d'un autre article).
 *
 * Le dernier onglet choisi est retenu (`rememberSaveable`, et la barre de navigation sauvegarde
 * l'état de l'onglet Stock quand on le quitte).
 */
@Composable
fun EcranStock(
    onOuvrirArticle: (codeProduit: String) -> Unit,
    onConnexion: () -> Unit,
    horsLigne: StockViewModel = hiltViewModel(),
    enLigne: StockEnLigneViewModel = hiltViewModel(),
) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // Le dépôt réglé, la connexion ou la liste des dépôts ont pu changer dans Réglages.
        horsLigne.rafraichir()
        enLigne.rafraichir()
    }
    var onglet by rememberSaveable { mutableStateOf(OngletStock.MON_DEPOT) }
    val hote = remember { SnackbarHostState() }

    // Mon dépôt
    val configureHorsLigne by horsLigne.configure.observeAsState(false)
    val etat by horsLigne.etat.observeAsState()
    val description by horsLigne.descriptionCopie.observeAsState("")
    val articles by horsLigne.articles.observeAsState(emptyList())
    val miseAJour by horsLigne.uiState.observeAsState(StockUiState.Idle)
    var filtreLocal by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { horsLigne.filtrer(filtreLocal) }
    LaunchedEffect(miseAJour) {
        val succes = miseAJour as? StockUiState.Succes ?: return@LaunchedEffect
        horsLigne.resetState()
        hote.showSnackbar(succes.message)
    }

    // En ligne
    val configure by enLigne.configure.observeAsState(false)
    val magasins by enLigne.magasins.observeAsState(emptyList())
    val magasinRegle by enLigne.magasinRegle.observeAsState("")
    val depotChoisi by enLigne.depotChoisi.observeAsState()
    val consultationDepot by enLigne.consultationDepot.observeAsState(ConsultationStock())
    val resultatsRecherche by enLigne.resultatsRecherche.observeAsState(emptyList())
    val articleChoisi by enLigne.articleChoisi.observeAsState()
    val consultationArticle by enLigne.consultationArticle.observeAsState(ConsultationStock())

    val sousTitre = when (onglet) {
        OngletStock.MON_DEPOT -> if (configureHorsLigne) horsLigne.magasin else "Aucun dépôt réglé"
        OngletStock.AUTRE_DEPOT -> depotChoisi?.let { "En ligne · ${AffichageStock.libelleDepot(it)}" } ?: "En ligne"
        OngletStock.UN_ARTICLE -> articleChoisi?.let { "En ligne · ${it.nom ?: it.codeProduit}" } ?: "En ligne"
    }

    MiseEnPageStock(
        onglet = onglet,
        onOnglet = { onglet = it },
        sousTitre = sousTitre,
        hote = hote,
    ) { affiche ->
        when (affiche) {
            OngletStock.MON_DEPOT -> OngletMonDepot(
                configure = configureHorsLigne,
                etat = etat,
                description = description,
                articles = articles,
                filtre = filtreLocal,
                onFiltre = {
                    filtreLocal = it
                    horsLigne.filtrer(it)
                },
                miseAJour = miseAJour,
                onMettreAJour = horsLigne::mettreAJour,
                onFermerEchec = horsLigne::resetState,
                onConnexion = onConnexion,
                onOuvrirArticle = onOuvrirArticle,
            )
            OngletStock.AUTRE_DEPOT -> {
                val code = depotChoisi?.codeMagasin
                var filtre by rememberSaveable(code) { mutableStateOf("") }
                var zeros by rememberSaveable(code) { mutableStateOf(false) }
                OngletAutreDepot(
                    configure = configure,
                    magasins = magasins,
                    magasinRegle = magasinRegle,
                    depotChoisi = depotChoisi,
                    consultation = consultationDepot,
                    afficherZeros = zeros,
                    onAfficherZeros = { zeros = it },
                    filtre = filtre,
                    onFiltre = { filtre = it },
                    onChoisirDepot = enLigne::choisirDepot,
                    onActualiser = enLigne::actualiserDepot,
                    onConnexion = onConnexion,
                    onOuvrirArticle = onOuvrirArticle,
                )
            }
            OngletStock.UN_ARTICLE -> {
                var recherche by rememberSaveable { mutableStateOf("") }
                var zeros by rememberSaveable(articleChoisi?.codeProduit) { mutableStateOf(false) }
                OngletUnArticle(
                    configure = configure,
                    recherche = recherche,
                    onRecherche = {
                        recherche = it
                        enLigne.rechercherArticle(it)
                    },
                    resultatsRecherche = resultatsRecherche,
                    articleChoisi = articleChoisi,
                    consultation = consultationArticle,
                    afficherZeros = zeros,
                    onAfficherZeros = { zeros = it },
                    onChoisirArticle = enLigne::choisirArticle,
                    onChoisirCode = enLigne::choisirCodeSaisi,
                    onOublier = enLigne::oublierArticle,
                    onActualiser = enLigne::actualiserArticle,
                    onOuvrirFiche = onOuvrirArticle,
                    onConnexion = onConnexion,
                )
            }
        }
    }
}

/**
 * Ossature de l'écran Stock, sans ViewModel (aperçus, tests) : bandeau, onglets, contenu de
 * l'onglet [onglet] en fondu, hôte des Snackbars.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiseEnPageStock(
    onglet: OngletStock,
    onOnglet: (OngletStock) -> Unit,
    sousTitre: String,
    hote: SnackbarHostState = remember { SnackbarHostState() },
    contenu: @Composable (OngletStock) -> Unit,
) {
    val reduites = animationsReduites
    Scaffold(
        topBar = {
            Column {
                BandeauEntete(titre = "Stock", sousTitre = sousTitre)
                PrimaryTabRow(selectedTabIndex = onglet.ordinal) {
                    OngletStock.entries.forEach { o ->
                        Tab(
                            selected = o == onglet,
                            onClick = { onOnglet(o) },
                            text = { Text(o.libelle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(TagsStock.ONGLET_PREFIXE + o.name),
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(hote) },
    ) { marges ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges),
        ) {
            AnimatedContent(
                targetState = onglet,
                transitionSpec = {
                    if (reduites) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        fadeIn(MouvementStockCollect.ressort()) togetherWith fadeOut(MouvementStockCollect.ressort())
                    }
                },
                label = "onglet_stock",
                modifier = Modifier.fillMaxSize(),
            ) { affiche ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    // Sur tablette, la liste garde une largeur de lecture, centrée.
                    Box(Modifier.fillMaxHeight().widthIn(max = LARGEUR_CONTENU).fillMaxWidth()) { contenu(affiche) }
                }
            }
        }
    }
}

// ---- Mon dépôt ---------------------------------------------------------------------------

/** Onglet « Mon dépôt » : la copie hors ligne, filtrable, et sa mise à jour. */
@Composable
fun OngletMonDepot(
    configure: Boolean,
    etat: EtatStock?,
    description: String,
    articles: List<ArticleStock>,
    filtre: String,
    onFiltre: (String) -> Unit,
    miseAJour: StockUiState,
    onMettreAJour: () -> Unit,
    onFermerEchec: () -> Unit,
    onConnexion: () -> Unit,
    onOuvrirArticle: ((codeProduit: String) -> Unit)? = null,
) {
    val enCours = miseAJour is StockUiState.Loading
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp), modifier = Modifier.fillMaxSize()) {
        item(key = "entete") {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
            ) {
                // Copie masquée : l'encadré ambre ci-dessous porte l'explication, pas de doublon ici.
                val copieMasquee = etat != null && etat.nbLignes > 0 && !etat.valide
                if (configure) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            if (copieMasquee) "Copie d'un autre dépôt" else description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(
                            onClick = onMettreAJour,
                            enabled = !enCours,
                            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            if (enCours) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Text("Mettre à jour", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Réglez la connexion et le dépôt pour télécharger le stock de votre dépôt. " +
                                "La liste reste consultable, stock « inconnu ».",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onConnexion) { Text("Régler") }
                    }
                }
                if (copieMasquee) {
                    // Dépôt réglé changé : la copie est masquée (inconnu partout), pas effacée.
                    Surface(
                        // Avertissement, pas une erreur : l'ambre de prudence des statuts.
                        color = StockCollectTheme.couleursStatut.brouillon.conteneur,
                        contentColor = StockCollectTheme.couleursStatut.brouillon.surConteneur,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                            Icon(Icons.Filled.Warning, contentDescription = null)
                            Text("Stock masqué. $description", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (miseAJour is StockUiState.Echec) {
                    MessageErreur(
                        titre = miseAJour.titre,
                        message = miseAJour.message,
                        libelleAction = "OK",
                        onAction = onFermerEchec,
                    )
                }
                if (enCours) LinearProgressIndicator(Modifier.fillMaxWidth())
                ChampRecherche(valeur = filtre, onValeurChange = onFiltre, indication = "Filtrer par nom, code ou code-barres")
            }
        }
        if (articles.isEmpty()) {
            item(key = "vide") {
                if (filtre.isBlank()) {
                    EtatVide(
                        icone = Icons.AutoMirrored.Filled.List,
                        titre = "Aucun article au catalogue",
                        message = "Importez d'abord le catalogue (Réglages › Import du catalogue) : le stock s'affiche article par article.",
                    )
                } else {
                    EtatVide(
                        icone = Icons.Filled.Search,
                        titre = "Aucun article ne correspond",
                        message = "Rien ne correspond à « ${filtre.trim()} » au catalogue.",
                    )
                }
            }
        } else {
            items(articles, key = { "article_${it.codeProduit}" }) { article ->
                ListItem(
                    headlineContent = { Text(article.nomProduit) },
                    supportingContent = { Text(article.codeProduit) },
                    trailingContent = { QuantiteEtChevron(article.quantite, ouvrable = onOuvrirArticle != null) },
                    modifier = Modifier
                        .ouvreLaFiche(onOuvrirArticle?.let { ouvrir -> { ouvrir(article.codeProduit) } })
                        .testTag(TagsStock.LIGNE)
                        .semantics(mergeDescendants = true) {},
                )
            }
        }
    }
}

// ---- Autre dépôt -------------------------------------------------------------------------

/** Onglet « Autre dépôt » : un dépôt du cache, lu en direct dans Nirgescom. */
@Composable
fun OngletAutreDepot(
    configure: Boolean,
    magasins: List<MagasinEntity>,
    magasinRegle: String,
    depotChoisi: MagasinEntity?,
    consultation: ConsultationStock,
    afficherZeros: Boolean,
    onAfficherZeros: (Boolean) -> Unit,
    filtre: String,
    onFiltre: (String) -> Unit,
    onChoisirDepot: (MagasinEntity) -> Unit,
    onActualiser: () -> Unit,
    onConnexion: () -> Unit,
    onOuvrirArticle: ((codeProduit: String) -> Unit)? = null,
) {
    var choixOuvert by rememberSaveable { mutableStateOf(false) }
    if (choixOuvert) {
        DialogueChoixDepot(
            titre = "Dépôt à consulter",
            magasins = magasins,
            codeChoisi = depotChoisi?.codeMagasin,
            libelle = AffichageStock::libelleDepot,
            detail = { AffichageStock.detailDepot(it, magasinRegle) },
            onChoisir = {
                choixOuvert = false
                onChoisirDepot(it)
            },
            onFermer = { choixOuvert = false },
        )
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp), modifier = Modifier.fillMaxSize()) {
        if (!configure) {
            item(key = "non_configure") { NonConfigure(StockEnLigne.MESSAGE_NON_CONFIGURE, onConnexion) }
            return@LazyColumn
        }
        item(key = "choix") {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
            ) {
                if (magasins.isEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Aucun dépôt en mémoire : récupérez la liste des dépôts dans Réglages › Connexion.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onConnexion) { Text("Connexion") }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChampChoix(
                            libelle = "Dépôt",
                            valeur = depotChoisi?.let(AffichageStock::libelleDepot).orEmpty(),
                            indication = "Choisir un dépôt",
                            aide = depotChoisi?.let { AffichageStock.detailDepot(it, magasinRegle) },
                            onClick = { choixOuvert = true },
                            modifier = Modifier.weight(1f),
                        )
                        BoutonActualiser(
                            enCours = consultation.enCours,
                            enabled = depotChoisi != null,
                            onClick = onActualiser,
                        )
                    }
                }
                if (consultation.enCours && consultation.resultat != null) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        resultatEnLigne(
            mode = ModeStockEnLigne.DEPOT,
            consultation = consultation,
            afficherZeros = afficherZeros,
            onAfficherZeros = onAfficherZeros,
            filtre = filtre,
            onFiltre = onFiltre,
            onReessayer = onActualiser,
            onConnexion = onConnexion,
            onOuvrirArticle = onOuvrirArticle,
        ) {
            if (magasins.isNotEmpty()) {
                EtatVide(
                    icone = Icons.Filled.Home,
                    titre = "Choisissez un dépôt",
                    message = "Son stock est lu en direct dans Nirgescom ; rien n'est gardé sur la tablette.",
                    action = {
                        Button(onClick = { choixOuvert = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Choisir un dépôt")
                        }
                    },
                )
            }
        }
    }
}

/** « Actualiser » : relit Nirgescom ; tourne pendant la lecture. */
@Composable
private fun BoutonActualiser(enCours: Boolean, enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !enCours,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        if (enCours) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        } else {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Text("Actualiser", modifier = Modifier.padding(start = 8.dp))
    }
}

// ---- Un article --------------------------------------------------------------------------

/**
 * Onglet « Un article » : recherche au catalogue local (ou code tapé tel quel), puis le stock de
 * l'article dans tous les dépôts, en direct, le dépôt de la tablette mis en évidence.
 */
@Composable
fun OngletUnArticle(
    configure: Boolean,
    recherche: String,
    onRecherche: (String) -> Unit,
    resultatsRecherche: List<ArticleEntity>,
    articleChoisi: ArticleConsulte?,
    consultation: ConsultationStock,
    afficherZeros: Boolean,
    onAfficherZeros: (Boolean) -> Unit,
    onChoisirArticle: (ArticleEntity) -> Unit,
    onChoisirCode: (String) -> Unit,
    onOublier: () -> Unit,
    onActualiser: () -> Unit,
    onOuvrirFiche: (String) -> Unit,
    onConnexion: () -> Unit,
) {
    // Retour système depuis un résultat : revient à la recherche plutôt que de quitter l'onglet.
    BackHandler(enabled = articleChoisi != null, onBack = onOublier)
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp), modifier = Modifier.fillMaxSize()) {
        if (!configure) {
            item(key = "non_configure") { NonConfigure(StockEnLigne.MESSAGE_NON_CONFIGURE, onConnexion) }
            return@LazyColumn
        }
        if (articleChoisi == null) {
            item(key = "recherche") {
                ChampRecherche(
                    valeur = recherche,
                    onValeurChange = onRecherche,
                    indication = "Nom, code ou code-barres",
                    onRecherche = { saisie ->
                        // « Rechercher » au clavier sur un code exact : on le consulte directement.
                        val exact = resultatsRecherche.firstOrNull { it.codeProduit.equals(saisie.trim(), ignoreCase = true) }
                        if (exact != null) onChoisirArticle(exact)
                    },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                )
            }
            val requete = recherche.trim()
            if (requete.isEmpty()) {
                item(key = "invite") {
                    EtatVide(
                        icone = Icons.Filled.Search,
                        titre = "Un article dans tous les dépôts",
                        message = "Cherchez un article du catalogue : son stock est lu en direct dans chaque dépôt.",
                    )
                }
            } else {
                val codeExact = resultatsRecherche.any { it.codeProduit.equals(requete, ignoreCase = true) }
                if (!codeExact) {
                    item(key = "code_saisi") {
                        ListItem(
                            headlineContent = { Text("Consulter le code « $requete »") },
                            supportingContent = { Text("Tel quel, même s'il n'est pas au catalogue de la tablette") },
                            leadingContent = { Icon(Icons.Filled.Search, contentDescription = null) },
                            modifier = Modifier.clickableLigne { onChoisirCode(requete) },
                        )
                    }
                }
                items(resultatsRecherche, key = { "article_${it.codeProduit}" }) { article ->
                    ListItem(
                        headlineContent = { Text(article.nomProduit) },
                        supportingContent = {
                            Text(listOfNotNull(article.codeProduit, article.codeBarrePrincipal).joinToString(" · "))
                        },
                        modifier = Modifier.clickableLigne { onChoisirArticle(article) },
                    )
                }
            }
        } else {
            item(key = "article") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                ) {
                    Text(articleChoisi.nom ?: articleChoisi.codeProduit, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (articleChoisi.nom == null) "${articleChoisi.codeProduit} · absent du catalogue de la tablette"
                        else articleChoisi.codeProduit,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onOublier, modifier = Modifier.heightIn(min = 48.dp)) { Text("Autre article") }
                        TextButton(
                            onClick = { onOuvrirFiche(articleChoisi.codeProduit) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Fiche article") }
                        Box(Modifier.weight(1f))
                        BoutonActualiser(enCours = consultation.enCours, enabled = true, onClick = onActualiser)
                    }
                    if (consultation.enCours && consultation.resultat != null) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            resultatEnLigne(
                mode = ModeStockEnLigne.ARTICLE,
                consultation = consultation,
                afficherZeros = afficherZeros,
                onAfficherZeros = onAfficherZeros,
                filtre = "",
                onFiltre = {},
                onReessayer = onActualiser,
                onConnexion = onConnexion,
            ) {
                EtatVide(
                    icone = Icons.Filled.Info,
                    titre = "Pas encore consulté",
                    message = "Touchez Actualiser pour lire le stock de cet article dans Nirgescom.",
                )
            }
        }
    }
}

/** Ligne de liste touchable sur toute sa surface (ListItem fait déjà ≥ 56 dp). */
private fun Modifier.clickableLigne(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

// ---- Aperçus ------------------------------------------------------------------------------

@ApercusClairSombre
@Composable
private fun ApercuStockAutreDepotVide() {
    StockCollectTheme {
        MiseEnPageStock(onglet = OngletStock.AUTRE_DEPOT, onOnglet = {}, sousTitre = "En ligne · DEMO09") {
            OngletAutreDepot(
                configure = true,
                magasins = listOf(MagasinEntity("DEMO09", "DÉPÔT GARE DÉMO", "")),
                magasinRegle = "DEMO01",
                depotChoisi = MagasinEntity("DEMO09", "DÉPÔT GARE DÉMO", ""),
                consultation = ConsultationStock(
                    resultat = ResultatStockEnLigne.Vide(ModeStockEnLigne.DEPOT, "DEMO09", StockEnLigne.MESSAGE_VIDE_DEPOT, null),
                ),
                afficherZeros = false,
                onAfficherZeros = {},
                filtre = "",
                onFiltre = {},
                onChoisirDepot = {},
                onActualiser = {},
                onConnexion = {},
            )
        }
    }
}
