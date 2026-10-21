package com.jdcosmetics.stockcollect.ui.parametres

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jdcosmetics.stockcollect.data.db.entity.MagasinEntity
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.IconesStockCollect
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/**
 * Connexion : adresse et clé de l'API, identifiant de tablette, dépôt.
 *
 * Mêmes règles que l'ancien écran Paramètres ([ParametresViewModel], inchangé) : le test et la
 * récupération des dépôts portent sur les valeurs **telles que tapées**, pas sur celles
 * enregistrées — on essaie une IP avant de la valider. Le dépôt n'est pas saisi mais choisi dans
 * le cache ; un dépôt sans nom est listé mais refusé (il n'y aurait rien à envoyer).
 *
 * Tous les résultats et refus s'affichent **sous l'action concernée** et y restent jusqu'à la
 * tentative suivante ; seule la confirmation « enregistré » passe par une Snackbar.
 */
@Composable
fun EcranConnexion(
    onRetour: () -> Unit,
    vm: ParametresViewModel = hiltViewModel(),
) {
    val valeurs by vm.valeurs.observeAsState()
    val magasins by vm.magasins.observeAsState(emptyList())
    val selection by vm.magasinSelectionne.observeAsState()
    val test by vm.testState.observeAsState(TestUiState.Idle)
    val depots by vm.depotsState.observeAsState(DepotsUiState.Idle)
    val enregistrement by vm.enregistrement.observeAsState(EnregistrementUiState.Idle)

    // Champs initialisés une fois depuis les préférences, puis à la main de l'opérateur.
    var initialise by rememberSaveable { mutableStateOf(false) }
    var url by rememberSaveable { mutableStateOf("") }
    var cle by rememberSaveable { mutableStateOf("") }
    var tablette by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(valeurs) {
        val v = valeurs ?: return@LaunchedEffect
        if (!initialise) {
            url = v.urlApi
            cle = v.cleApi
            tablette = v.identifiantTablette
            initialise = true
        }
    }

    val hote = remember { SnackbarHostState() }
    var refusEnregistrement by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(enregistrement) {
        when (val e = enregistrement) {
            EnregistrementUiState.Ok -> {
                refusEnregistrement = null
                vm.resetEnregistrement()
                hote.showSnackbar("Réglages enregistrés.")
            }
            is EnregistrementUiState.Refuse -> {
                refusEnregistrement = e.message
                vm.resetEnregistrement()
            }
            EnregistrementUiState.Idle -> Unit
        }
    }

    ContenuConnexion(
        url = url, onUrl = { url = it },
        cle = cle, onCle = { cle = it },
        tablette = tablette, onTablette = { tablette = it },
        magasins = magasins,
        selection = selection,
        test = test,
        depots = depots,
        refusEnregistrement = refusEnregistrement,
        hote = hote,
        onRetour = onRetour,
        onTester = { vm.tester(url) },
        onRecupererDepots = { vm.recupererDepots(url, cle) },
        onChoisirDepot = {
            refusEnregistrement = null
            vm.selectionnerMagasin(it)
        },
        onEnregistrer = {
            refusEnregistrement = null
            vm.enregistrer(ParametresSaisis(urlApi = url, cleApi = cle, identifiantTablette = tablette))
        },
    )
}

/** Formulaire de connexion, sans ViewModel (aperçus, tests). */
@Composable
internal fun ContenuConnexion(
    url: String,
    onUrl: (String) -> Unit,
    cle: String,
    onCle: (String) -> Unit,
    tablette: String,
    onTablette: (String) -> Unit,
    magasins: List<MagasinEntity>,
    selection: MagasinEntity?,
    test: TestUiState,
    depots: DepotsUiState,
    refusEnregistrement: String?,
    hote: SnackbarHostState,
    onRetour: () -> Unit,
    onTester: () -> Unit,
    onRecupererDepots: () -> Unit,
    onChoisirDepot: (MagasinEntity) -> Unit,
    onEnregistrer: () -> Unit,
) {
    var cleVisible by rememberSaveable { mutableStateOf(false) }
    var choixOuvert by rememberSaveable { mutableStateOf(false) }
    var refusDepot by remember { mutableStateOf<String?>(null) }
    // Le contrôle de l'identifiant ne s'affiche qu'une fois le champ touché ou l'envoi tenté.
    var tabletteTouchee by rememberSaveable { mutableStateOf(false) }
    val problemeTablette = ValidationConnexion.problemeIdentifiantTablette(tablette)

    if (choixOuvert) {
        DialogueChoixDepot(
            titre = "Choisir le dépôt",
            magasins = magasins,
            codeChoisi = selection?.codeMagasin,
            libelle = { it.nomMagasin?.takeIf(String::isNotBlank) ?: it.codeMagasin },
            detail = {
                if (it.selectionnable) it.codeMagasin
                else "${it.codeMagasin} · sans nom dans Nirgescom : ne peut pas être choisi. Prévenez le service informatique."
            },
            choisissable = { it.selectionnable },
            onChoisir = {
                choixOuvert = false
                refusDepot = null
                onChoisirDepot(it)
            },
            onFermer = { choixOuvert = false },
        )
    }

    Scaffold(
        topBar = { BandeauEntete(titre = "Connexion et dépôt", sousTitre = "Réglages", onRetour = onRetour) },
        snackbarHost = { SnackbarHost(hote) },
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
                TitreSection("Serveur Nirgescom")
                OutlinedTextField(
                    value = url,
                    onValueChange = onUrl,
                    label = { Text("Adresse du serveur") },
                    placeholder = { Text("http://192.168.1.10:8000") },
                    supportingText = { Text("Sans /api : il est ajouté automatiquement.") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrect = false, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = cle,
                    onValueChange = onCle,
                    label = { Text("Clé d'API") },
                    singleLine = true,
                    visualTransformation = if (cleVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrect = false, imeAction = ImeAction.Next),
                    trailingIcon = {
                        IconButton(onClick = { cleVisible = !cleVisible }) {
                            Icon(
                                if (cleVisible) IconesStockCollect.Masquer else IconesStockCollect.Afficher,
                                contentDescription = if (cleVisible) "Masquer la clé" else "Afficher la clé",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tablette,
                    onValueChange = {
                        tabletteTouchee = true
                        onTablette(it)
                    },
                    label = { Text("Identifiant de la tablette") },
                    singleLine = true,
                    isError = tabletteTouchee && problemeTablette != null,
                    supportingText = {
                        Text(if (tabletteTouchee && problemeTablette != null) problemeTablette else ValidationConnexion.AIDE_TABLETTE)
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrect = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                BoutonAction(
                    libelle = "Tester la connexion",
                    enCours = test is TestUiState.Loading,
                    onClick = onTester,
                )
                when (test) {
                    is TestUiState.Succes -> MessageSucces(test.message)
                    is TestUiState.Echec -> MessageErreur(titre = "Connexion impossible", message = test.message)
                    else -> Unit
                }

                TitreSection("Dépôt", Modifier.padding(top = 8.dp))
                Text(
                    "Choisissez le dépôt rattaché à la clé d'API : un autre dépôt reste refusé par le serveur à l'envoi. " +
                        "Les sessions déjà créées gardent le dépôt en vigueur à leur création.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                BoutonAction(
                    libelle = "Récupérer les dépôts",
                    enCours = depots is DepotsUiState.Loading,
                    onClick = onRecupererDepots,
                )
                when (depots) {
                    is DepotsUiState.Succes -> MessageSucces(depots.message)
                    is DepotsUiState.Echec -> MessageErreur(titre = "Dépôts non récupérés", message = depots.message)
                    else -> Unit
                }
                ChampChoix(
                    libelle = "Dépôt",
                    valeur = selection?.libelle().orEmpty(),
                    indication = if (magasins.isEmpty()) "Récupérez d'abord la liste" else "Choisir le dépôt",
                    aide = if (magasins.isEmpty()) null else "${magasins.size} dépôts en mémoire",
                    erreur = refusDepot,
                    onClick = {
                        if (magasins.isEmpty()) {
                            refusDepot = "Récupérez d'abord la liste des dépôts (bouton ci-dessus)."
                        } else {
                            choixOuvert = true
                        }
                    },
                )

                if (refusEnregistrement != null) {
                    MessageErreur(titre = "Non enregistré", message = refusEnregistrement)
                }
                Button(
                    onClick = {
                        tabletteTouchee = true
                        if (problemeTablette == null) onEnregistrer()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(top = 4.dp),
                ) { Text("Enregistrer") }
            }
        }
    }
}

/** Bouton d'une action réseau : désactivé et tournant pendant l'appel. */
@Composable
private fun BoutonAction(libelle: String, enCours: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = !enCours,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (enCours) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Text(libelle)
        }
    }
}

@ApercusClairSombre
@Composable
private fun ApercuConnexion() {
    StockCollectTheme {
        ContenuConnexion(
            url = "http://192.168.1.10:8000", onUrl = {},
            cle = "secret", onCle = {},
            tablette = "t-2", onTablette = {},
            magasins = listOf(MagasinEntity("DEMO01", "DÉPÔT CENTRAL DÉMO", ""), MagasinEntity("DEMO05", null, "")),
            selection = MagasinEntity("DEMO01", "DÉPÔT CENTRAL DÉMO", ""),
            test = TestUiState.Succes("Connexion établie. Nirgescom version 1.4.0."),
            depots = DepotsUiState.Echec("Clé d'API refusée. Relisez la clé ci-dessus."),
            refusEnregistrement = null,
            hote = remember { SnackbarHostState() },
            onRetour = {}, onTester = {}, onRecupererDepots = {}, onChoisirDepot = {}, onEnregistrer = {},
        )
    }
}
