package com.jdcosmetics.stockcollect.ui.accueil

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.domain.service.InfoStock
import com.jdcosmetics.stockcollect.domain.service.LigneStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ModeStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.ResultatStockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockConsulte
import com.jdcosmetics.stockcollect.domain.service.StockEnLigne
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.ui.composants.ApercuCamera
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauDefaults
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche
import com.jdcosmetics.stockcollect.ui.composants.CollecterScansMateriels
import com.jdcosmetics.stockcollect.ui.composants.EtatVide
import com.jdcosmetics.stockcollect.ui.composants.IndicateurScanner
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.ui.composants.rememberRetourScan
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.FormatUtils

/** Tags de test de la fiche article. */
object TagsArticle {
    const val NOM = "article_nom"
    const val CODE_BARRE_PRINCIPAL = "article_code_barre_principal"
    const val STOCK_LOCAL = "article_stock_local"
    const val VOIR_TOUS_DEPOTS = "article_voir_tous_depots"
    const val HORS_CATALOGUE = "article_hors_catalogue"
}

/**
 * Consulter un article **hors session** (TASK-25) : scanner (caméra ou douchette) ou chercher, puis
 * la fiche — nom, codes, prix, stock du dépôt réglé (copie hors ligne) et, à la demande, le stock
 * dans tous les dépôts (en ligne). N'ajoute jamais rien à une session ([ArticleViewModel] n'a
 * aucun accès aux sessions).
 *
 * Ouvert sans argument, l'écran commence par le scan et la recherche ; ouvert sur un article
 * (`Routes.article(codeBarre = …)` / `codeProduit = …`), il montre la fiche, et l'action du
 * bandeau rouvre le scan. Scanner un autre code remplace l'article affiché.
 */
@Composable
fun EcranArticle(
    onRetour: () -> Unit,
    vm: ArticleViewModel = hiltViewModel(),
) {
    val etat by vm.etat.collectAsStateWithLifecycle()
    var modeScan by rememberSaveable { mutableStateOf(vm.ouvertSansArgument) }
    val retour = rememberRetourScan()
    LaunchedEffect(vm) {
        vm.retoursScan.collect { trouve -> if (trouve) retour.succes() else retour.inconnu() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.rafraichir() }
    // La douchette marche aussi sur une fiche ouverte depuis une liste : le code lu la remplace.
    CollecterScansMateriels(onCode = vm::scanner)
    ContenuArticle(
        etat = etat,
        modeScan = modeScan,
        onOuvrirScan = { modeScan = true },
        onCode = vm::scanner,
        onRecherche = vm::rechercher,
        onChoisir = vm::choisir,
        onChargerTousDepots = vm::chargerTousDepots,
        onBasculerZeros = vm::basculerZeros,
        onRetour = onRetour,
    )
}

/** La fiche article sans ViewModel (aperçus, tests d'interface). */
@Composable
internal fun ContenuArticle(
    etat: EtatArticle,
    modeScan: Boolean,
    onOuvrirScan: () -> Unit,
    onCode: (String) -> Unit,
    onRecherche: (String) -> Unit,
    onChoisir: (ArticleEntity) -> Unit,
    onChargerTousDepots: () -> Unit,
    onBasculerZeros: () -> Unit,
    onRetour: () -> Unit,
    windowInsetsBandeau: WindowInsets? = null,
) {
    Scaffold(
        topBar = {
            BandeauEntete(
                titre = "Consulter un article",
                sousTitre = listOf("Hors session", etat.magasin).filter { it.isNotBlank() }.joinToString(" · "),
                onRetour = onRetour,
                actions = {
                    if (!modeScan) {
                        IconButton(onClick = onOuvrirScan) {
                            Icon(Icons.Filled.Search, contentDescription = "Scanner ou chercher un autre article")
                        }
                    }
                },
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
            val large = maxWidth >= 600.dp
            val panneauFiche: @Composable (Modifier) -> Unit = { modifier ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = modifier
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 16.dp),
                ) {
                    if (modeScan && etat.requete.isNotBlank() && !large) {
                        ResultatsRecherche(etat, onChoisir)
                    } else {
                        PanneauFiche(etat, onChargerTousDepots, onBasculerZeros)
                    }
                }
            }
            if (large && modeScan) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier
                        .widthIn(max = 1120.dp)
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 16.dp),
                    ) {
                        PanneauScan(etat, onCode, onRecherche, hauteurCamera = 240)
                        if (etat.requete.isNotBlank()) ResultatsRecherche(etat, onChoisir)
                    }
                    panneauFiche(Modifier.weight(0.58f).fillMaxSize())
                }
            } else {
                Column(
                    Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) {
                    if (modeScan) {
                        Spacer(Modifier.height(16.dp))
                        PanneauScan(etat, onCode, onRecherche, hauteurCamera = 168)
                    }
                    panneauFiche(Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

/** Caméra, état de la douchette et recherche. */
@Composable
private fun PanneauScan(
    etat: EtatArticle,
    onCode: (String) -> Unit,
    onRecherche: (String) -> Unit,
    hauteurCamera: Int,
) {
    var champActif by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ApercuCamera(
            onCode = { code ->
                focus.clearFocus()
                onCode(code)
            },
            // Caméra libérée pendant la saisie d'une recherche : clavier ouvert, aperçu inutile.
            actif = !champActif,
            modifier = Modifier.fillMaxWidth().height(hauteurCamera.dp),
        )
        IndicateurScanner(pret = !champActif)
        ChampRecherche(
            valeur = etat.requete,
            onValeurChange = onRecherche,
            modifier = Modifier.onFocusChanged { champActif = it.isFocused },
        )
    }
}

@Composable
private fun ResultatsRecherche(etat: EtatArticle, onChoisir: (ArticleEntity) -> Unit) {
    val requete = etat.requete.trim()
    when {
        requete.length < ArticleViewModel.LONGUEUR_MIN_RECHERCHE -> Text(
            text = "Tapez au moins ${ArticleViewModel.LONGUEUR_MIN_RECHERCHE} caractères.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        etat.rechercheEnCours && etat.resultats.isEmpty() ->
            LinearProgressIndicator(Modifier.fillMaxWidth())
        etat.resultats.isEmpty() -> Text(
            text = "Aucun article pour « $requete » (nom, code produit ou code-barres principal).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> Column {
            etat.resultats.forEachIndexed { index, article ->
                if (index > 0) HorizontalDivider()
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { onChoisir(article) }
                        .padding(vertical = 8.dp),
                ) {
                    Text(article.nomProduit, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = listOfNotNull(article.codeProduit, article.codeBarrePrincipal).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (etat.resultats.size >= ArticleViewModel.RESULTATS_MAX) {
                Text(
                    text = "Seuls les ${ArticleViewModel.RESULTATS_MAX} premiers résultats sont affichés : précisez la recherche.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun PanneauFiche(etat: EtatArticle, onChargerTousDepots: () -> Unit, onBasculerZeros: () -> Unit) {
    Crossfade(
        targetState = etat.fiche,
        animationSpec = MouvementStockCollect.ressortOuCoupe(animationsReduites),
        label = "fiche",
    ) { fiche ->
        when (fiche) {
            FicheArticle.Aucune -> EtatVide(
                icone = Icons.Filled.Search,
                titre = "Scannez ou cherchez un article",
                message = "La fiche donne le prix et le stock. Consulter un article n'ajoute rien à une session.",
            )
            FicheArticle.Chargement -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is FicheArticle.CodeInconnu -> EtatVide(
                icone = Icons.Filled.Warning,
                titre = "Code-barres inconnu : ${fiche.codeBarre}",
                message = "Ni au catalogue, ni parmi les codes-barres secondaires. Vérifiez le code, ou " +
                    "mettez le catalogue à jour dans Réglages > Import.",
            )
            is FicheArticle.ProduitInconnu -> FicheHorsCatalogue(fiche, etat, onChargerTousDepots, onBasculerZeros)
            is FicheArticle.Trouvee -> FicheDetaillee(fiche, etat, onChargerTousDepots, onBasculerZeros)
        }
    }
}

@Composable
private fun FicheDetaillee(
    fiche: FicheArticle.Trouvee,
    etat: EtatArticle,
    onChargerTousDepots: () -> Unit,
    onBasculerZeros: () -> Unit,
) {
    val article = fiche.article
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = article.nomProduit,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }.testTag(TagsArticle.NOM),
        )
        Column {
            LigneInfo("Code produit", article.codeProduit)
            HorizontalDivider()
            LigneInfo(
                libelle = "Code-barres principal",
                valeur = article.codeBarrePrincipal ?: "aucun",
                attenue = article.codeBarrePrincipal == null,
                modifier = Modifier.testTag(TagsArticle.CODE_BARRE_PRINCIPAL),
            )
            if (fiche.viaTableCB && fiche.codeBarreScanne != null) {
                HorizontalDivider()
                LigneInfo("Code-barres scanné", "${fiche.codeBarreScanne} (secondaire)")
            }
            HorizontalDivider()
            LigneInfo("Prix rayon", FormatUtils.formatPrix(article.prix))
        }
        CarteStockLocal(fiche.stock, etat.magasin)
        SectionTousDepots(etat, onChargerTousDepots, onBasculerZeros)
    }
}

/**
 * Article absent du catalogue de la tablette (ouvert depuis une ligne « Autre dépôt », TASK-30) :
 * pas d'impasse « introuvable » — le code, le nom lu en ligne une fois consulté, la copie hors ligne
 * du dépôt réglé et le stock dans tous les dépôts. Prix et codes-barres, eux, ne sont pas connus.
 */
@Composable
private fun FicheHorsCatalogue(
    fiche: FicheArticle.ProduitInconnu,
    etat: EtatArticle,
    onChargerTousDepots: () -> Unit,
    onBasculerZeros: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = etat.nomEnLigne ?: fiche.codeProduit,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }.testTag(TagsArticle.NOM),
        )
        LigneInfo("Code produit", fiche.codeProduit)
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .testTag(TagsArticle.HORS_CATALOGUE),
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            TexteAttenue(
                "Absent du catalogue de la tablette : prix et codes-barres inconnus. Mettez le catalogue " +
                    "à jour dans Réglages > Import.",
            )
        }
        CarteStockLocal(fiche.stock, etat.magasin)
        SectionTousDepots(etat, onChargerTousDepots, onBasculerZeros)
    }
}

@Composable
private fun LigneInfo(libelle: String, valeur: String, modifier: Modifier = Modifier, attenue: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = libelle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = valeur,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFeatureSettings = "tnum",
                fontStyle = if (attenue) FontStyle.Italic else FontStyle.Normal,
            ),
            color = if (attenue) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CarteStockLocal(stock: InfoStock, magasin: String) {
    OutlinedCard(Modifier.fillMaxWidth().testTag(TagsArticle.STOCK_LOCAL)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (magasin.isBlank()) "Stock du dépôt réglé" else "Stock · $magasin",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            when (stock) {
                is InfoStock.Connu -> {
                    Text(
                        text = StockNirgescom.formatQuantite(stock.quantite),
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (stock.quantite < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (stock.au.isBlank()) "Copie hors ligne, date inconnue"
                        else "Copie hors ligne au ${StockNirgescom.formatDate(stock.au)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                InfoStock.Inconnu -> {
                    Text("Stock inconnu", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "La copie hors ligne n'a pas cet article (stock jamais téléchargé, venu " +
                            "d'un autre dépôt, ou article absent). Ce n'est pas un zéro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTousDepots(etat: EtatArticle, onCharger: () -> Unit, onBasculerZeros: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(MouvementStockCollect.ressortOuCoupe(animationsReduites)),
    ) {
        Text(
            text = "Dans tous les dépôts",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        val tous = etat.tousDepots
        when {
            !etat.enLigneConfigure && tous !is StockTousDepots.Resultat -> TexteAttenue(StockEnLigne.MESSAGE_NON_CONFIGURE)
            tous == StockTousDepots.NonDemande -> {
                TexteAttenue("Lu en ligne dans Nirgescom, à la demande : il faut le WiFi du dépôt.")
                FilledTonalButton(
                    onClick = onCharger,
                    modifier = Modifier.heightIn(min = 48.dp).testTag(TagsArticle.VOIR_TOUS_DEPOTS),
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text("Voir le stock en ligne")
                }
            }
            tous == StockTousDepots.Chargement -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                TexteAttenue("Interrogation de Nirgescom…")
            }
            tous is StockTousDepots.Resultat -> when (val r = tous.resultat) {
                is ResultatStockEnLigne.Succes -> ListeDepots(r.stock, etat.afficherZeros, onBasculerZeros, onCharger)
                is ResultatStockEnLigne.Vide -> {
                    Text(r.message, style = MaterialTheme.typography.bodyLarge)
                    TexteAttenue(StockEnLigne.descriptionDate(r.arreteLe))
                    BoutonActualiser(onCharger)
                }
                is ResultatStockEnLigne.Echec ->
                    MessageErreur(titre = "Stock en ligne indisponible", message = r.message, onAction = onCharger)
                is ResultatStockEnLigne.NonConfigure -> TexteAttenue(r.message)
            }
        }
    }
}

@Composable
private fun ListeDepots(stock: StockConsulte, afficherZeros: Boolean, onBasculerZeros: () -> Unit, onActualiser: () -> Unit) {
    TexteAttenue(stock.descriptionDate())
    val lignes = stock.visibles(afficherZeros)
    if (lignes.isEmpty()) {
        Text("Aucun dépôt n'a cet article en stock.", style = MaterialTheme.typography.bodyLarge)
    }
    Column {
        lignes.forEachIndexed { index, ligne ->
            if (index > 0 && !ligne.estDepotRegle && !lignes[index - 1].estDepotRegle) HorizontalDivider()
            LigneDepot(ligne)
        }
    }
    if (stock.nbZeros > 0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val n = stock.nbZeros
            TexteAttenue(
                if (afficherZeros) ResumeAccueil.pluriel(n, "dépôt à zéro affiché", "dépôts à zéro affichés")
                else ResumeAccueil.pluriel(n, "dépôt à zéro masqué", "dépôts à zéro masqués"),
                Modifier.weight(1f),
            )
            TextButton(onClick = onBasculerZeros, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (afficherZeros) "Masquer" else "Afficher")
            }
        }
    }
    if (stock.lignesIgnorees > 0) {
        TexteAttenue(
            ResumeAccueil.pluriel(stock.lignesIgnorees, "ligne sans code dépôt écartée", "lignes sans code dépôt écartées") +
                " (réponse incomplète de Nirgescom).",
        )
    }
    BoutonActualiser(onActualiser)
}

@Composable
private fun LigneDepot(ligne: LigneStockEnLigne) {
    val regle = ligne.estDepotRegle
    val fond = if (regle) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val texte = if (regle) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val secondaire = if (regle) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(fond, MaterialTheme.shapes.small)
            .padding(horizontal = if (regle) 12.dp else 0.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(ligne.libelleDepot, style = MaterialTheme.typography.bodyLarge, color = texte, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sous = when {
                regle -> "Mon dépôt"
                ligne.nomDepot != null -> ligne.codeMagasin
                else -> null
            }
            if (sous != null) {
                Text(sous, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = secondaire)
            }
        }
        val q = ligne.quantite
        Text(
            text = ligne.quantiteTexte,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
            color = when {
                q != null && q < 0 && !regle -> MaterialTheme.colorScheme.error
                q == null -> secondaire
                else -> texte
            },
            fontStyle = if (q == null) FontStyle.Italic else FontStyle.Normal,
        )
    }
}

@Composable
private fun BoutonActualiser(onActualiser: () -> Unit) {
    TextButton(onClick = onActualiser, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text("Actualiser")
    }
}

@Composable
private fun TexteAttenue(texte: String, modifier: Modifier = Modifier) {
    Text(
        text = texte,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

// ---- Aperçus ---------------------------------------------------------------------------------

private val articleApercu = ArticleEntity(
    codeProduit = "DEMO-0042", codeBarrePrincipal = null, nomProduit = "SÉRUM ÉCLAT VITAMINE C 30ML",
    prix = 4500.0, dateImport = "2026-10-17T08:00:00",
)

private val stockApercu = StockConsulte(
    mode = ModeStockEnLigne.ARTICLE, code = "DEMO-0042", libelle = articleApercu.nomProduit, depotRegle = false,
    toutes = listOf(
        LigneStockEnLigne("DEMO-0042", null, "DEMO04", "Dépôt Marché Nord", 41.0, false),
        LigneStockEnLigne("DEMO-0042", null, "DEMO01", "DEPOT CENTRAL DEMO", 14.0, true),
        LigneStockEnLigne("DEMO-0042", null, "DEMO02", "Dépôt Gare", -1.0, false),
        LigneStockEnLigne("DEMO-0042", null, "DEMO09", null, 0.0, false),
    ),
    arreteLe = "2026-10-20T14:20:00", lignesIgnorees = 0,
)

@ApercusClairSombre
@Composable
private fun ApercuFicheArticle() {
    StockCollectTheme {
        ContenuArticle(
            etat = EtatArticle(
                fiche = FicheArticle.Trouvee(articleApercu, null, false, InfoStock.Connu(14.0, "2026-10-20T06:00:00")),
                tousDepots = StockTousDepots.Resultat(ResultatStockEnLigne.Succes(stockApercu)),
                magasin = "DEPOT CENTRAL DEMO",
                enLigneConfigure = true,
            ),
            modeScan = false,
            onOuvrirScan = {}, onCode = {}, onRecherche = {}, onChoisir = {}, onChargerTousDepots = {},
            onBasculerZeros = {}, onRetour = {}, windowInsetsBandeau = WindowInsets(0),
        )
    }
}

@ApercusClairSombre
@Composable
private fun ApercuScanArticle() {
    StockCollectTheme {
        ContenuArticle(
            etat = EtatArticle(fiche = FicheArticle.CodeInconnu("6111234567890"), magasin = "DEPOT CENTRAL DEMO"),
            modeScan = true,
            onOuvrirScan = {}, onCode = {}, onRecherche = {}, onChoisir = {}, onChargerTousDepots = {},
            onBasculerZeros = {}, onRetour = {}, windowInsetsBandeau = WindowInsets(0),
        )
    }
}
