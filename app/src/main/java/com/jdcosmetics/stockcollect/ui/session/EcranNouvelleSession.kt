package com.jdcosmetics.stockcollect.ui.session

import androidx.compose.material.icons.filled.Info
import com.jdcosmetics.stockcollect.ui.composants.MessageErreur
import com.jdcosmetics.stockcollect.domain.service.OuvertureInventaire
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ValidationEnvoi
import com.jdcosmetics.stockcollect.ui.composants.BandeauEntete
import com.jdcosmetics.stockcollect.ui.composants.MouvementStockCollect
import com.jdcosmetics.stockcollect.ui.composants.animationsReduites

/**
 * Nouvelle session : inventaire ou pré-commande (client), sur le dépôt réglé.
 *
 * Les règles de reprise de brouillon sont celles de [SaisieViewModel.creerSession] : un inventaire
 * en brouillon se reprend en silence, une pré-commande en cours ou un brouillon d'un autre type se
 * présentent dans un dialogue, et l'utilisateur tranche.
 */
/** Tags de test de Nouvelle session. */
object TagsNouvelleSession {
    const val PARTIEL = "nouvelle_session_partiel"
    const val COMPLET = "nouvelle_session_complet"
    const val REJOINDRE = "nouvelle_session_rejoindre"
    const val RECHERCHE = "nouvelle_session_recherche"
    const val IMPOSSIBLE = "nouvelle_session_impossible"
    const val A_REJOINDRE = "nouvelle_session_a_rejoindre"

    /** La carte d'un document ouvert dans Odoo web (TASK-35). */
    fun document(id: Long) = "nouvelle_session_document_$id"
}

@Composable
fun EcranNouvelleSession(
    vm: SaisieViewModel,
    onRetour: () -> Unit,
    onSessionCreee: (idSession: Long) -> Unit,
) {
    val etat by vm.uiState.observeAsState(SaisieUiState.Idle)
    // Inventaire en cours sur l'emplacement (TASK-34.3), relu à chaque retour au premier plan.
    val ouverture by vm.ouverture.observeAsState(EtatOuverture.SansObjet)
    var type by rememberSaveable { mutableStateOf(TypeOperation.INVENTAIRE) }
    // Inventaire Odoo partiel ou complet (TASK-33.4), partiel par défaut : le complet remet à 0
    // ce qui n'est pas compté, il se choisit exprès.
    var modeInventaire by rememberSaveable { mutableStateOf(ModeInventaire.PARTIEL) }
    var client by rememberSaveable { mutableStateOf("") }
    var observations by rememberSaveable { mutableStateOf("") }
    var erreurClient by rememberSaveable { mutableStateOf<String?>(null) }
    // Relus à chaque retour au premier plan : le responsable a pu régler le dépôt ou
    // l'identifiant de tablette dans Réglages entre-temps.
    var depot by remember { mutableStateOf(vm.magasinConfigure) }
    // En mode Odoo, pas de pré-commande (propre à Nirgescom, TASK-33.3) : l'inventaire seul.
    var modeOdoo by remember { mutableStateOf(vm.modeOdoo) }
    var refusCommande by remember { mutableStateOf(vm.refusReglagesCommande()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        depot = vm.magasinConfigure
        refusCommande = vm.refusReglagesCommande()
        modeOdoo = vm.modeOdoo
        if (modeOdoo) type = TypeOperation.INVENTAIRE
        vm.consulterEmplacement()
    }
    // En mode Odoo, rien ne démarre tant que l'emplacement n'a pas été lu : un inventaire en
    // cours ne se double pas, et sans réseau la création est refusée (décision utilisateur).
    val inventaireEnCours = (ouverture as? EtatOuverture.EnCours)?.inventaire
    val ouvertureLue = ouverture is EtatOuverture.Libre || ouverture is EtatOuverture.EnCours
    // Documents ouverts dans Odoo web (TASK-35) : on ne peut que les rejoindre.
    val documentsOdoo = (ouverture as? EtatOuverture.Libre)?.documents.orEmpty()
    val rejoignables = documentsOdoo.filter { it.rejoignable }
    var documentChoisi by rememberSaveable { mutableStateOf<Long?>(null) }
    val document = rejoignables.firstOrNull { it.id == documentChoisi } ?: rejoignables.singleOrNull()
    val focusClient = remember { FocusRequester() }
    val commande = type == TypeOperation.COMMANDE

    LaunchedEffect(etat) {
        val e = etat
        if (e is SaisieUiState.SessionCreee) {
            vm.resetState()
            onSessionCreee(e.idSession)
        }
    }

    fun commencer() {
        val obs = observations.trim().takeIf { it.isNotBlank() }
        if (commande) {
            // Refus sur le champ lui-même, avant tout appel : le ViewModel refait le contrôle,
            // mais son erreur passerait par un dialogue, loin du champ à corriger.
            val probleme = ValidationEnvoi.problemeNomClient(client.trim())
            if (probleme != null) {
                erreurClient = probleme
                runCatching { focusClient.requestFocus() }
                return
            }
            vm.creerSession(TypeOperation.COMMANDE, obs, client.trim())
        } else if (inventaireEnCours != null) {
            // Rejoindre : le mode est celui du document, jamais un choix de la tablette.
            vm.creerSession(TypeOperation.INVENTAIRE, obs, modeInventaire = OuvertureInventaire.modeDe(inventaireEnCours))
        } else if (documentsOdoo.isNotEmpty()) {
            val d = document ?: return
            vm.creerSession(
                TypeOperation.INVENTAIRE, obs,
                modeInventaire = OuvertureInventaire.modeDocument(d), documentOdoo = d.id,
            )
        } else {
            vm.creerSession(TypeOperation.INVENTAIRE, obs, modeInventaire = modeInventaire.takeIf { modeOdoo })
        }
    }

    Scaffold(
        topBar = {
            BandeauEntete(
                titre = "Nouvelle session",
                sousTitre = depot.ifBlank { if (modeOdoo) "Aucun emplacement choisi" else "Aucun dépôt réglé" },
                onRetour = onRetour,
            )
        },
    ) { marges ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(marges)
                .imePadding(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            ) {
                Text("Que voulez-vous faire ?", style = MaterialTheme.typography.titleMedium)
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.selectableGroup(),
                ) {
                    if (modeOdoo && inventaireEnCours != null) {
                        val complet = OuvertureInventaire.modeDe(inventaireEnCours) == ModeInventaire.COMPLET
                        CarteChoixType(
                            icone = if (complet) Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.List,
                            titre = "Rejoindre l'${OuvertureInventaire.libelleMode(inventaireEnCours).lowercase()} en cours",
                            description = OuvertureInventaire.description(inventaireEnCours),
                            choisie = true,
                            onChoisir = {},
                            avertissement = if (complet) {
                                OuvertureInventaire.avertissementInventaire(inventaireEnCours)
                            } else {
                                null
                            },
                            modifier = Modifier.testTag(TagsNouvelleSession.REJOINDRE),
                        )
                    } else if (modeOdoo && documentsOdoo.isNotEmpty()) {
                        Text(
                            if (documentsOdoo.size == 1) {
                                "Un inventaire est déjà ouvert dans Odoo sur cet emplacement : vos " +
                                    "comptages s'y ajoutent. Aucun autre ne peut être commencé tant " +
                                    "qu'il est ouvert."
                            } else {
                                "${documentsOdoo.size} inventaires sont ouverts dans Odoo sur cet " +
                                    "emplacement : choisissez celui que vous rejoignez. Aucun autre ne " +
                                    "peut être commencé tant qu'ils sont ouverts."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .testTag(TagsNouvelleSession.A_REJOINDRE),
                        )
                        documentsOdoo.forEach { d ->
                            CarteChoixType(
                                icone = if (OuvertureInventaire.modeDocument(d) == ModeInventaire.COMPLET) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.AutoMirrored.Filled.List
                                },
                                titre = OuvertureInventaire.titreDocument(d),
                                description = OuvertureInventaire.descriptionDocument(d),
                                choisie = document?.id == d.id,
                                onChoisir = { if (d.rejoignable) documentChoisi = d.id },
                                avertissement = OuvertureInventaire.avertissementDocument(d),
                                modifier = Modifier.testTag(TagsNouvelleSession.document(d.id)),
                            )
                        }
                    } else if (modeOdoo && ouverture is EtatOuverture.Impossible) {
                        MessageErreur(
                            message = (ouverture as EtatOuverture.Impossible).message +
                                "\n\nUn inventaire déjà commencé sur la tablette se reprend depuis " +
                                "l'Accueil, même sans réseau.",
                            titre = "Impossible de démarrer un inventaire",
                            onAction = vm::consulterEmplacement,
                            modifier = Modifier.testTag(TagsNouvelleSession.IMPOSSIBLE),
                        )
                    } else if (modeOdoo && !ouvertureLue) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 72.dp)
                                .padding(horizontal = 4.dp)
                                .testTag(TagsNouvelleSession.RECHERCHE),
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                            Text(
                                "Recherche d'un inventaire en cours sur l'emplacement…",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    } else if (modeOdoo) {
                        CarteChoixType(
                            icone = Icons.AutoMirrored.Filled.List,
                            titre = "Inventaire partiel",
                            description = "Compter quelques articles. Seuls les articles comptés " +
                                "entrent dans l'inventaire Odoo ; le stock des autres ne bouge pas.",
                            choisie = modeInventaire == ModeInventaire.PARTIEL,
                            onChoisir = { modeInventaire = ModeInventaire.PARTIEL },
                            modifier = Modifier.testTag(TagsNouvelleSession.PARTIEL),
                        )
                        CarteChoixType(
                            icone = Icons.Filled.CheckCircle,
                            titre = "Inventaire complet",
                            description = "Compter tout l'emplacement, ligne par ligne comme dans Odoo. " +
                                "Un article qui n'a pas été compté garde son stock.",
                            choisie = modeInventaire == ModeInventaire.COMPLET,
                            onChoisir = { modeInventaire = ModeInventaire.COMPLET },
                            avertissement = if (modeInventaire == ModeInventaire.COMPLET) {
                                "Ne choisissez le complet que si tout l'emplacement sera compté."
                            } else {
                                null
                            },
                            modifier = Modifier.testTag(TagsNouvelleSession.COMPLET),
                        )
                    } else {
                        CarteChoixType(
                            icone = Icons.AutoMirrored.Filled.List,
                            titre = "Inventaire",
                            description = "Compter le stock réel du dépôt. Chaque scan ajoute 1 ; la " +
                                "quantité se corrige sur la ligne.",
                            choisie = !commande,
                            onChoisir = { type = TypeOperation.INVENTAIRE },
                        )
                    }
                    if (!modeOdoo) {
                        CarteChoixType(
                            icone = Icons.Filled.ShoppingCart,
                            titre = "Pré-commande",
                            description = "Saisir la commande d'un client en rayon, au prix rayon " +
                                "figé. La caisse la retrouve dans Nirgescom par son numéro.",
                            choisie = commande,
                            onChoisir = { type = TypeOperation.COMMANDE },
                            avertissement = refusCommande,
                        )
                    }
                }

                val reduites = animationsReduites
                AnimatedVisibility(
                    visible = commande,
                    enter = if (reduites) fadeIn(tween(MouvementStockCollect.FONDU_COURT_MS))
                    else expandVertically(MouvementStockCollect.ressort()) + fadeIn(),
                    exit = if (reduites) fadeOut(tween(MouvementStockCollect.FONDU_COURT_MS))
                    else shrinkVertically(MouvementStockCollect.ressort()) + fadeOut(),
                ) {
                    OutlinedTextField(
                        value = client,
                        onValueChange = {
                            client = it
                            // Validation en ligne : l'erreur suit la frappe (longueur, caractère
                            // refusé), mais « obligatoire » n'apparaît qu'au geste « Commencer ».
                            erreurClient = if (it.isBlank()) null
                            else ValidationEnvoi.problemeNomClient(it.trim())
                        },
                        label = { Text("Nom du client") },
                        singleLine = true,
                        isError = erreurClient != null,
                        supportingText = {
                            Text(erreurClient ?: "Obligatoire. Il accompagne la commande jusqu'en caisse.")
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusClient),
                    )
                }

                val autres = (ouverture as? EtatOuverture.Libre)?.autres
                    ?: (ouverture as? EtatOuverture.EnCours)?.autres
                if (modeOdoo && autres != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            autres,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                BlocDepot(depot, modeOdoo)

                OutlinedTextField(
                    value = observations,
                    onValueChange = { observations = it },
                    label = { Text("Observations (facultatif)") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )

                val enCours = etat is SaisieUiState.Loading
                Button(
                    onClick = ::commencer,
                    enabled = !enCours && (!modeOdoo || ouvertureLue) &&
                        (!modeOdoo || documentsOdoo.isEmpty() || document != null),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp),
                ) {
                    if (enCours) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.size(12.dp))
                        Text("Démarrage…")
                    } else {
                        Text(
                            when {
                                commande -> "Commencer la pré-commande"
                                !modeOdoo -> "Commencer l'inventaire"
                                inventaireEnCours != null -> "Rejoindre l'inventaire"
                                documentsOdoo.isNotEmpty() -> "Rejoindre l'inventaire Odoo"
                                modeInventaire == ModeInventaire.COMPLET -> "Commencer l'inventaire complet"
                                else -> "Commencer l'inventaire partiel"
                            },
                        )
                    }
                }
            }
        }
    }

    when (val e = etat) {
        is SaisieUiState.BrouillonAutreType -> AlertDialog(
            onDismissRequest = vm::resetState,
            title = { Text("Une collecte est déjà en cours") },
            text = {
                Text(
                    "Un brouillon « ${TypeOperation.label(e.typeBrouillon)} » n'est pas terminé, " +
                        "alors que vous démarrez « ${TypeOperation.label(e.typeDemande)} ».\n\n" +
                        "Une seule collecte peut être ouverte à la fois : reprenez-la et " +
                        "clôturez-la d'abord."
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.reprendreBrouillon(e.idSession) }) { Text("Reprendre le brouillon") }
            },
            dismissButton = { TextButton(onClick = vm::resetState) { Text("Ne rien faire") } },
        )
        is SaisieUiState.BrouillonAutreMode -> AlertDialog(
            onDismissRequest = vm::resetState,
            title = { Text("Un inventaire est déjà en cours") },
            text = {
                Text(
                    "Un « ${ModeInventaire.label(e.modeBrouillon)?.lowercase()} » n'est pas " +
                        "terminé, alors que vous démarrez un " +
                        "« ${ModeInventaire.label(e.modeDemande)?.lowercase()} ».\n\n" +
                        "Le mode d'un inventaire ne change pas une fois commencé : reprenez celui " +
                        "en cours et clôturez-le d'abord."
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.reprendreBrouillon(e.idSession) }) { Text("Reprendre l'inventaire en cours") }
            },
            dismissButton = { TextButton(onClick = vm::resetState) { Text("Ne rien faire") } },
        )
        is SaisieUiState.BrouillonCommandeEnCours -> {
            val pour = e.nomClient?.takeIf { it.isNotBlank() }?.let { " pour « $it »" }.orEmpty()
            val numero = e.numDocument?.let { " (n° $it)" }.orEmpty()
            AlertDialog(
                onDismissRequest = vm::resetState,
                title = { Text("Une pré-commande est déjà en cours") },
                text = {
                    Text(
                        "La pré-commande$pour$numero n'est pas terminée.\n\nReprenez-la et " +
                            "clôturez-la avant d'en commencer une autre : elle appartient à son " +
                            "client, et une seule collecte peut être ouverte à la fois."
                    )
                },
                confirmButton = {
                    TextButton(onClick = { vm.reprendreBrouillon(e.idSession) }) {
                        Text("Reprendre cette pré-commande")
                    }
                },
                dismissButton = { TextButton(onClick = vm::resetState) { Text("Ne rien faire") } },
            )
        }
        is SaisieUiState.Erreur -> AlertDialog(
            onDismissRequest = vm::resetState,
            title = { Text("La session n'a pas démarré") },
            text = { Text(e.message) },
            confirmButton = { TextButton(onClick = vm::resetState) { Text("Fermer") } },
        )
        else -> Unit
    }
}

/**
 * Carte de choix (radio) : toute la carte est la cible, rôle « bouton radio » pour TalkBack. La
 * carte choisie prend le conteneur `secondaryContainer` et un contour `primary` de 2 dp — le
 * choix se lit sans dépendre de la seule couleur (radio coché).
 */
@Composable
private fun CarteChoixType(
    icone: ImageVector,
    titre: String,
    description: String,
    choisie: Boolean,
    onChoisir: () -> Unit,
    avertissement: String? = null,
    modifier: Modifier = Modifier,
) {
    val couleurs = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (choisie) couleurs.secondaryContainer else couleurs.surfaceContainerLow,
            contentColor = if (choisie) couleurs.onSecondaryContainer else couleurs.onSurface,
        ),
        border = BorderStroke(if (choisie) 2.dp else 1.dp, if (choisie) couleurs.primary else couleurs.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = choisie, onClick = onChoisir, role = Role.RadioButton),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 8.dp),
        ) {
            Icon(icone, contentDescription = null, modifier = Modifier.padding(top = 2.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titre, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodyMedium)
                if (avertissement != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = couleurs.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(avertissement, style = MaterialTheme.typography.bodySmall, color = couleurs.error)
                    }
                }
            }
            // Décoratif : la carte entière porte le rôle et l'état sélectionné.
            RadioButton(selected = choisie, onClick = null)
        }
    }
}

/**
 * Le dépôt dans lequel la session sera inscrite, en lecture seule : il se règle dans Réglages, et
 * la session en garde un instantané. Une tablette sans dépôt reste utilisable (collecte, export
 * CSV), mais l'écran le dit.
 */
@Composable
private fun BlocDepot(depot: String, modeOdoo: Boolean) {
    val couleurs = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp),
    ) {
        Icon(
            Icons.Filled.LocationOn,
            contentDescription = null,
            tint = if (depot.isBlank()) couleurs.error else couleurs.onSurfaceVariant,
        )
        Column(Modifier.weight(1f)) {
            Text(
                if (modeOdoo) "Emplacement" else "Dépôt",
                style = MaterialTheme.typography.labelLarge,
                color = couleurs.onSurfaceVariant,
            )
            if (depot.isBlank()) {
                Text(
                    if (modeOdoo) {
                        "Aucun emplacement choisi. La session ne pourra pas être envoyée à Odoo, " +
                            "seulement exportée en CSV. Choisissez l'emplacement dans Réglages."
                    } else {
                        "Aucun dépôt réglé. La session ne pourra pas être envoyée à Nirgescom, " +
                            "seulement exportée en CSV. Réglez le dépôt dans Réglages."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = couleurs.error,
                )
            } else {
                Text(depot, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
