package com.jdcosmetics.stockcollect.ui.parametres

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.data.prefs.ModeTheme
import com.jdcosmetics.stockcollect.ui.composants.ApercusClairSombre
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.ChiffreCle
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.PastilleEnvoi
import com.jdcosmetics.stockcollect.ui.composants.PastilleStatut
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites
import com.jdcosmetics.stockcollect.ui.theme.LogoApp
import com.jdcosmetics.stockcollect.ui.theme.OutilsCouleur
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/** Tags de test de l'écran Apparence. */
object TagsApparence {
    const val CHAMP_HEX = "apparence_hex"
    const val APPLIQUER_HEX = "apparence_hex_appliquer"
    fun mode(mode: ModeTheme) = "apparence_mode_${mode.name}"
    fun couleur(argb: Int) = "apparence_couleur_${OutilsCouleur.versHex(argb)}"
}

/**
 * Apparence : thème (système, clair, sombre), couleur source (préréglages ou hexadécimal), logo.
 *
 * Chaque choix est écrit aussitôt dans `PreferencesApparence` ; le thème le relit en `StateFlow`
 * et **toute l'app se recolore immédiatement**, ce bandeau compris. L'aperçu montre en plus ce
 * que l'écran n'affiche pas (boutons, pastilles de statut).
 */
@Composable
fun EcranApparence(
    onRetour: () -> Unit,
    vm: ApparenceViewModel = hiltViewModel(),
) {
    val logo by vm.logo.observeAsState(LogoUiState.Idle)
    val choisirImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importerLogo(uri)
    }
    ContenuApparence(
        apparence = StockCollectTheme.apparence,
        logo = logo,
        onRetour = onRetour,
        onMode = vm::definirMode,
        onCouleur = vm::definirCouleur,
        onCouleurHex = vm::definirCouleurDepuisHex,
        onChoisirLogo = {
            choisirImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onLogoParDefaut = vm::reinitialiserLogo,
        onToutReinitialiser = vm::reinitialiser,
    )
}

/**
 * Écran Apparence sans ViewModel (aperçus, tests).
 *
 * @param onCouleurHex applique une saisie hexadécimale ; `false` = saisie invalide, rien n'a changé.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContenuApparence(
    apparence: Apparence,
    logo: LogoUiState,
    onRetour: () -> Unit,
    onMode: (ModeTheme) -> Unit,
    onCouleur: (Int) -> Unit,
    onCouleurHex: (String) -> Boolean,
    onChoisirLogo: () -> Unit,
    onLogoParDefaut: () -> Unit,
    onToutReinitialiser: () -> Unit,
) {
    var hex by rememberSaveable { mutableStateOf(OutilsCouleur.versHex(apparence.couleurSource)) }
    var erreurHex by rememberSaveable { mutableStateOf<String?>(null) }
    // La couleur change aussi par un préréglage ou « Tout réinitialiser » : le champ suit.
    LaunchedEffect(apparence.couleurSource) {
        hex = OutilsCouleur.versHex(apparence.couleurSource)
        erreurHex = null
    }
    var confirmerReinitialisation by rememberSaveable { mutableStateOf(false) }
    val appliquerHex = {
        erreurHex = if (onCouleurHex(hex)) null else "Code invalide : 6 chiffres hexadécimaux (#185FA5) ou 3 (#18A)."
    }

    if (confirmerReinitialisation) {
        AlertDialog(
            onDismissRequest = { confirmerReinitialisation = false },
            title = { Text("Tout réinitialiser ?") },
            text = { Text("Le thème revient à celui du système, la couleur au bleu JD et le logo importé est supprimé.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmerReinitialisation = false
                    onToutReinitialiser()
                }) { Text("Réinitialiser") }
            },
            dismissButton = { TextButton(onClick = { confirmerReinitialisation = false }) { Text("Annuler") } },
        )
    }

    Scaffold(
        topBar = { BandeauEntete(titre = "Apparence", sousTitre = "Réglages", onRetour = onRetour) },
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
                TitreSection("Thème")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val modes = ModeTheme.entries
                    modes.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = apparence.mode == mode,
                            onClick = { onMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(TagsApparence.mode(mode)),
                        ) { Text(libelleMode(mode)) }
                    }
                }

                TitreSection("Couleur", Modifier.padding(top = 8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.selectableGroup(),
                ) {
                    OutilsCouleur.PALETTE_PREDEFINIE.forEach { c ->
                        PastilleCouleur(
                            nom = c.nom,
                            argb = c.argb,
                            choisie = OutilsCouleur.opaque(apparence.couleurSource) == c.argb,
                            onClick = { onCouleur(c.argb) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hex,
                        onValueChange = {
                            hex = it
                            erreurHex = null
                        },
                        label = { Text("Code hexadécimal") },
                        singleLine = true,
                        isError = erreurHex != null,
                        supportingText = { Text(erreurHex ?: "N'importe quelle couleur, par exemple #185FA5.") },
                        leadingIcon = {
                            Box(
                                Modifier
                                    .size(24.dp)
                                    .background(Color(apparence.couleurSource), CircleShape)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrect = false,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { appliquerHex() }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag(TagsApparence.CHAMP_HEX),
                    )
                    FilledTonalButton(
                        onClick = appliquerHex,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .heightIn(min = 48.dp)
                            .testTag(TagsApparence.APPLIQUER_HEX),
                    ) { Text("Appliquer") }
                }

                TitreSection("Logo", Modifier.padding(top = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LogoApp(taille = 64.dp, description = if (apparence.cheminLogo != null) "Logo importé" else "Logo par défaut")
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = onChoisirLogo,
                            enabled = logo != LogoUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            if (logo == LogoUiState.Loading) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                                Text("Import en cours", Modifier.padding(start = 8.dp))
                            } else {
                                Text("Choisir une image")
                            }
                        }
                        TextButton(
                            onClick = onLogoParDefaut,
                            enabled = apparence.cheminLogo != null && logo != LogoUiState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) { Text("Revenir au logo par défaut") }
                    }
                }
                when (logo) {
                    LogoUiState.Importe -> MessageSucces("Logo importé : il apparaît dans le bandeau de l'accueil.")
                    LogoUiState.ParDefaut -> MessageSucces("Logo par défaut rétabli.")
                    is LogoUiState.Echec -> MessageErreur(titre = "Logo non importé", message = logo.message)
                    else -> Unit
                }

                TitreSection("Aperçu", Modifier.padding(top = 8.dp))
                ApercuTheme()

                TextButton(
                    onClick = { confirmerReinitialisation = true },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .heightIn(min = 48.dp),
                ) { Text("Tout réinitialiser") }
            }
        }
    }
}

/**
 * Une couleur de la palette : disque de 48 dp, coche quand elle est choisie (lisible sans
 * distinguer les teintes), nom annoncé par TalkBack.
 */
@Composable
private fun PastilleCouleur(nom: String, argb: Int, choisie: Boolean, onClick: () -> Unit) {
    val couleur = Color(argb)
    val anneau by animateColorAsState(
        targetValue = if (choisie) MaterialTheme.colorScheme.onSurface else Color.Transparent,
        animationSpec = if (animationsReduites) snap() else MouvementStockCollect.ressort(),
        label = "anneau_couleur",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = choisie, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = nom }
            .testTag(TagsApparence.couleur(argb))
            .border(2.dp, anneau, CircleShape)
            .padding(4.dp)
            .background(couleur, CircleShape),
    ) {
        if (choisie) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = if (couleur.luminance() > 0.4f) Color.Black else Color.White,
            )
        }
    }
}

/** Aperçu vivant : un mini bandeau, les trois boutons et les pastilles de statut du thème courant. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ApercuTheme() {
    // Démonstration, pas des commandes : TalkBack la lit d'un bloc, sans annoncer de boutons.
    OutlinedCard(
        Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "Aperçu du thème : bandeau, boutons et pastilles de statut" },
    ) {
        BandeauEntete(
            titre = "StockCollect",
            sousTitre = "Dépôt Central Démo",
            logo = true,
            chiffreCle = { ChiffreCle("2", "sessions à envoyer") },
            windowInsets = WindowInsets(0),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {}) { Text("Reprendre") }
                FilledTonalButton(onClick = {}) { Text("Tout envoyer") }
                OutlinedButton(onClick = {}) { Text("Exporter") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PastilleStatut(StatutSession.BROUILLON)
                PastilleStatut(StatutSession.CLOTUREE)
                PastilleStatut(StatutSession.EXPORTEE)
                PastilleEnvoi(StatutSync.SYNCHRONISEE)
                PastilleEnvoi(StatutSync.ECHEC_SYNC)
            }
        }
    }
}

@ApercusClairSombre
@Composable
private fun ApercuApparence() {
    StockCollectTheme {
        ContenuApparence(
            apparence = Apparence.PAR_DEFAUT,
            logo = LogoUiState.Idle,
            onRetour = {}, onMode = {}, onCouleur = {}, onCouleurHex = { true },
            onChoisirLogo = {}, onLogoParDefaut = {}, onToutReinitialiser = {},
        )
    }
}
