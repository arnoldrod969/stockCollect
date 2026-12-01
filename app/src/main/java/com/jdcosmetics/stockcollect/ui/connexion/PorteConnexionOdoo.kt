package com.jdcosmetics.stockcollect.ui.connexion

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jdcosmetics.stockcollect.data.remote.EmplacementDistant
import com.jdcosmetics.stockcollect.data.remote.EntrepotDistant
import com.jdcosmetics.stockcollect.domain.service.ConnexionOdoo
import com.jdcosmetics.stockcollect.domain.service.EtapeConnexion
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChampRecherche
import com.jdcosmetics.stockcollect.ui.composants.IconesStockCollect
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.parametres.TitreSection
import com.jdcosmetics.stockcollect.ui.parametres.largeurContenu
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/** Tags de test de la connexion par compte Odoo. */
object TagsConnexionOdoo {
    const val ECRAN_CONNEXION = "connexion_odoo"
    const val ECRAN_EMPLACEMENT = "connexion_odoo_emplacement"
    const val MOT_DE_PASSE = "connexion_odoo_mot_de_passe"
    const val SE_CONNECTER = "connexion_odoo_se_connecter"
    const val CONTINUER = "connexion_odoo_continuer"
}

/**
 * Porte de l'app en mode Odoo (TASK-33.2), posée **par-dessus** la navigation : tant que la
 * tablette n'est pas [EtapeConnexion.PRETE], elle couvre l'écran (connexion, puis choix de
 * l'emplacement). La navigation reste en dessous, intacte : une saisie interrompue par un jeton
 * expiré reprend où elle en était une fois reconnecté, et rien de ce qui est sur la tablette
 * n'est touché.
 *
 * L'étape est relue à chaque retour au premier plan : le jeton a pu expirer entre-temps.
 */
@Composable
fun PorteConnexionOdoo(vm: ConnexionOdooViewModel = hiltViewModel()) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.rafraichir() }
    val etape by vm.etape.collectAsStateWithLifecycle()
    LaunchedEffect(etape) {
        when (etape) {
            EtapeConnexion.CONNEXION -> vm.preparerConnexion()
            EtapeConnexion.EMPLACEMENT -> vm.ouvrirChoix()
            EtapeConnexion.PRETE -> Unit
        }
    }
    if (etape == EtapeConnexion.PRETE) return

    val choix by vm.choix.collectAsStateWithLifecycle()
    val activite = LocalContext.current.trouverActivite()
    // Le retour ne doit pas atteindre la navigation cachée dessous : il annule un changement
    // d'emplacement, sinon il quitte l'app.
    BackHandler {
        if (etape == EtapeConnexion.EMPLACEMENT && choix.annulable) vm.annulerChangement()
        else activite?.finish()
    }

    // Une Surface pleine page arrête aussi les touchers destinés à l'écran du dessous.
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        when (etape) {
            EtapeConnexion.CONNEXION -> {
                val formulaire by vm.formulaire.collectAsStateWithLifecycle()
                EcranConnexionOdoo(
                    formulaire = formulaire,
                    onUrl = vm::modifierUrl,
                    onLogin = vm::modifierLogin,
                    onConnecter = vm::connecter,
                )
            }
            else -> EcranChoixEmplacement(
                choix = choix,
                onRecharger = vm::chargerEntrepots,
                onEntrepot = vm::choisirEntrepot,
                onEmplacement = vm::choisirEmplacement,
                onRecherche = vm::rechercher,
                onContinuer = vm::valider,
                onSansCatalogue = vm::continuerSansCatalogue,
                onAnnuler = vm::annulerChangement,
                onDeconnecter = vm::deconnecter,
            )
        }
    }
}

/**
 * Connexion avec le compte Odoo du magasinier. Le mot de passe vit dans ce seul écran, en
 * mémoire (`remember`, pas `rememberSaveable` : il n'est pas écrit dans l'état sauvegardé de
 * l'activité), et il est effacé dès la connexion réussie.
 */
@Composable
internal fun EcranConnexionOdoo(
    formulaire: EtatFormulaireConnexion,
    onUrl: (String) -> Unit,
    onLogin: (String) -> Unit,
    onConnecter: (motDePasse: String, apresSucces: () -> Unit) -> Unit,
) {
    var motDePasse by remember { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    val connecter = { onConnecter(motDePasse) { motDePasse = "" } }

    Scaffold(
        topBar = { BandeauEntete(titre = "StockCollect", sousTitre = "Connexion à Odoo", logo = true) },
        modifier = Modifier.testTag(TagsConnexionOdoo.ECRAN_CONNEXION),
    ) { marges ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .largeurContenu()
                    .padding(16.dp),
            ) {
                if (formulaire.expiree) {
                    MessageInfo(
                        "Votre connexion a expiré. Reconnectez-vous pour continuer : vos sessions " +
                            "non envoyées sont toujours sur la tablette.",
                    )
                }
                Text(
                    "Connectez-vous avec votre compte Odoo. Votre mot de passe n'est pas enregistré " +
                        "sur la tablette ; vos sessions non envoyées y restent, même après une déconnexion.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TitreSection("Serveur")
                OutlinedTextField(
                    value = formulaire.url,
                    onValueChange = onUrl,
                    label = { Text("Adresse du serveur") },
                    placeholder = { Text("http://192.168.1.10:8000") },
                    supportingText = { Text("L'adresse d'odoo-api, donnée par le service informatique.") },
                    singleLine = true,
                    enabled = !formulaire.enCours,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrect = false, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                TitreSection("Compte Odoo")
                OutlinedTextField(
                    value = formulaire.login,
                    onValueChange = onLogin,
                    label = { Text("Identifiant") },
                    singleLine = true,
                    enabled = !formulaire.enCours,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, autoCorrect = false, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = motDePasse,
                    onValueChange = { motDePasse = it },
                    label = { Text("Mot de passe") },
                    singleLine = true,
                    enabled = !formulaire.enCours,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { connecter() }),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) IconesStockCollect.Masquer else IconesStockCollect.Afficher,
                                contentDescription = if (visible) "Masquer le mot de passe" else "Afficher le mot de passe",
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TagsConnexionOdoo.MOT_DE_PASSE),
                )
                formulaire.erreur?.let { MessageErreur(titre = "Connexion impossible", message = it) }
                Button(
                    onClick = connecter,
                    enabled = !formulaire.enCours,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(TagsConnexionOdoo.SE_CONNECTER),
                ) {
                    LibelleAvecAttente(if (formulaire.enCours) "Connexion…" else "Se connecter", formulaire.enCours)
                }
            }
        }
    }
}

/**
 * Choix de l'entrepôt (s'il y en a plusieurs) puis de l'emplacement à inventorier, cherchable,
 * l'emplacement principal en tête. « Continuer » télécharge le catalogue de l'emplacement (ses
 * lots) avant d'ouvrir l'app ; s'il échoue, on peut réessayer ou continuer sans.
 */
@Composable
internal fun EcranChoixEmplacement(
    choix: EtatChoixEmplacement,
    onRecharger: () -> Unit,
    onEntrepot: (String) -> Unit,
    onEmplacement: (Long) -> Unit,
    onRecherche: (String) -> Unit,
    onContinuer: () -> Unit,
    onSansCatalogue: () -> Unit,
    onAnnuler: () -> Unit,
    onDeconnecter: () -> Unit,
) {
    val telechargement = choix.telechargement
    val enCours = telechargement == TelechargementCatalogue.EnCours
    Scaffold(
        topBar = {
            BandeauEntete(
                titre = "Emplacement à inventorier",
                sousTitre = choix.utilisateur.ifBlank { null },
                onRetour = if (choix.annulable && !enCours) onAnnuler else null,
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Box(contentAlignment = Alignment.TopCenter, modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .largeurContenu()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (telechargement is TelechargementCatalogue.Echec) {
                            MessageErreur(
                                titre = "Catalogue non téléchargé",
                                message = telechargement.message,
                                onAction = onContinuer,
                            )
                            OutlinedButton(
                                onClick = onSansCatalogue,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp),
                            ) { Text("Continuer sans le catalogue") }
                        }
                        Button(
                            onClick = onContinuer,
                            enabled = choix.emplacement != null && !enCours,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag(TagsConnexionOdoo.CONTINUER),
                        ) {
                            LibelleAvecAttente(if (enCours) "Téléchargement du catalogue…" else "Continuer", enCours)
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = onDeconnecter, enabled = !enCours) { Text("Se déconnecter") }
                            if (choix.annulable) {
                                TextButton(onClick = onAnnuler, enabled = !enCours) { Text("Annuler") }
                            }
                        }
                    }
                }
            }
        },
        modifier = Modifier.testTag(TagsConnexionOdoo.ECRAN_EMPLACEMENT),
    ) { marges ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges),
        ) {
            when (val entrepots = choix.entrepots) {
                ChargementEntrepots.EnCours -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp),
                ) {
                    CircularProgressIndicator()
                    Text("Lecture de vos entrepôts…", style = MaterialTheme.typography.bodyMedium)
                }
                is ChargementEntrepots.Echec -> Column(Modifier.largeurContenu().padding(16.dp)) {
                    MessageErreur(titre = "Entrepôts non lus", message = entrepots.message, onAction = onRecharger)
                }
                is ChargementEntrepots.Pret -> ListeEmplacements(
                    entrepots = entrepots.entrepots,
                    choix = choix,
                    actif = !enCours,
                    onEntrepot = onEntrepot,
                    onEmplacement = onEmplacement,
                    onRecherche = onRecherche,
                )
            }
        }
    }
}

@Composable
private fun ListeEmplacements(
    entrepots: List<EntrepotDistant>,
    choix: EtatChoixEmplacement,
    actif: Boolean,
    onEntrepot: (String) -> Unit,
    onEmplacement: (Long) -> Unit,
    onRecherche: (String) -> Unit,
) {
    val entrepot = choix.entrepot
    val emplacements = remember(entrepot, choix.recherche) {
        entrepot?.let { ConnexionOdoo.emplacementsAffiches(it, choix.recherche) }.orEmpty()
    }
    LazyColumn(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
        if (entrepots.size > 1) {
            item(key = "titre_entrepot") {
                TitreSection("Entrepôt", Modifier.largeurContenu().padding(horizontal = 16.dp))
            }
            items(entrepots, key = { "e_" + it.code }) { e ->
                LigneChoix(
                    libelle = e.nom,
                    detail = e.code,
                    choisi = e.code == choix.entrepotCode,
                    actif = actif,
                    onClick = { onEntrepot(e.code) },
                )
            }
        }
        if (entrepot == null) {
            item(key = "sans_entrepot") {
                TexteDiscret("Choisissez d'abord l'entrepôt.")
            }
            return@LazyColumn
        }
        item(key = "titre_emplacement") {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .largeurContenu()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 4.dp),
            ) {
                TitreSection(if (entrepots.size > 1) "Emplacement" else "Emplacement · ${entrepot.nom}")
                ChampRecherche(
                    valeur = choix.recherche,
                    onValeurChange = onRecherche,
                    indication = "Nom de l'emplacement",
                    enabled = actif,
                )
            }
        }
        if (emplacements.isEmpty()) {
            item(key = "aucun") { TexteDiscret("Aucun emplacement ne correspond.") }
        }
        items(emplacements, key = { "l_" + it.id }) { l ->
            LigneChoix(
                libelle = ConnexionOdoo.nomCourt(l, entrepot),
                detail = if (l.id == entrepot.emplacementPrincipalId) "Emplacement principal de l'entrepôt" else null,
                choisi = l.id == choix.emplacementId,
                actif = actif,
                onClick = { onEmplacement(l.id) },
            )
        }
    }
}

@Composable
private fun LigneChoix(libelle: String, detail: String?, choisi: Boolean, actif: Boolean, onClick: () -> Unit) {
    Column(Modifier.largeurContenu()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .selectable(selected = choisi, enabled = actif, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            RadioButton(selected = choisi, onClick = null, enabled = actif)
            Column(Modifier.weight(1f)) {
                Text(libelle, style = MaterialTheme.typography.bodyLarge)
                if (!detail.isNullOrBlank()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        HorizontalDivider(Modifier.padding(start = 56.dp))
    }
}

/** Information neutre, ni succès ni erreur. */
@Composable
private fun MessageInfo(texte: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.padding(top = 2.dp))
            Text(texte, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TexteDiscret(texte: String) {
    Text(
        texte,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .largeurContenu()
            .padding(16.dp),
    )
}

@Composable
private fun LibelleAvecAttente(libelle: String, enCours: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (enCours) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        Text(libelle)
    }
}

private tailrec fun Context.trouverActivite(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.trouverActivite()
    else -> null
}

private val ENTREPOT_APERCU = EntrepotDistant(
    id = 1, code = "WH", nom = "Magasin central", emplacementPrincipalId = 8,
    emplacements = listOf(
        EmplacementDistant(12, "WH/RAYON A"),
        EmplacementDistant(8, "WH/MAGASIN CENTRAL PF"),
        EmplacementDistant(13, "WH/RÉSERVE"),
    ),
)

@ApercusClairSombre
@Composable
private fun ApercuConnexionOdoo() {
    StockCollectTheme {
        EcranConnexionOdoo(
            formulaire = EtatFormulaireConnexion(
                url = "http://192.168.1.10:8000",
                login = "magasinier",
                expiree = true,
            ),
            onUrl = {}, onLogin = {}, onConnecter = { _, _ -> },
        )
    }
}

@ApercusClairSombre
@Composable
private fun ApercuChoixEmplacement() {
    StockCollectTheme {
        EcranChoixEmplacement(
            choix = EtatChoixEmplacement(
                utilisateur = "Awa Diallo",
                entrepots = ChargementEntrepots.Pret(listOf(ENTREPOT_APERCU)),
                entrepotCode = "WH",
                emplacementId = 8,
                annulable = true,
            ),
            onRecharger = {}, onEntrepot = {}, onEmplacement = {}, onRecherche = {},
            onContinuer = {}, onSansCatalogue = {}, onAnnuler = {}, onDeconnecter = {},
        )
    }
}
