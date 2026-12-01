package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.FormatUtils
import com.jdcosmetics.stockcollect.util.moinsRetireLaLigne
import com.jdcosmetics.stockcollect.util.normaliserSaisieDecimale
import com.jdcosmetics.stockcollect.util.quantiteAffichee
import com.jdcosmetics.stockcollect.util.quantiteAEcrire
import com.jdcosmetics.stockcollect.util.saisieQuantiteAcceptable

/**
 * Deux gabarits : dans une ligne de liste, ou au gros chiffre (feuille de pré-commande). Le champ
 * d'une ligne est plafonné à [champMax] : une quantité à 7 chiffres ne doit pas manger le nom.
 */
enum class TailleStepper(internal val bouton: Dp, internal val champMin: Dp, internal val champMax: Dp) {
    Ligne(bouton = 48.dp, champMin = 64.dp, champMax = 72.dp),
    Grande(bouton = 56.dp, champMin = 112.dp, champMax = 224.dp),
}

/**
 * Quantité avec « − » / « + » (cibles ≥ 48 dp) et saisie directe au clavier.
 *
 * **Ne perd jamais une valeur en cours de frappe** :
 * - tant que le champ est modifié, une [quantite] qui change de l'extérieur (un scan +1 sur la
 *   même ligne) ne remplace pas le texte tapé ;
 * - la valeur tapée est écrite à la validation clavier, à la perte du focus, à un appui sur « − »
 *   ou « + » (qui part alors de la valeur tapée), et quand le composant quitte la composition
 *   (ligne sortie de l'écran, écran quitté) ;
 * - seul un champ réellement édité est écrit ([quantiteAEcrire]) : le simple passage du focus ne
 *   réécrit pas une quantité arrondie à l'affichage.
 *
 * Toute quantité passée à [onChange] est normalisée (`FormatUtils.normaliserQuantite`), ≥
 * [minimum], et différente de [quantite]. Virgule ou point décimal acceptés, 3 décimales au plus.
 * Une frappe qui ne donne plus une quantité (8e chiffre entier, 4e décimale, lettre) — en général
 * un code-barres tapé par une douchette pendant que le champ a le focus — annule la saisie en bloc
 * jusqu'à la validation ou la perte du focus, au lieu d'écrire les premiers chiffres du code comme
 * quantité.
 *
 * @param libelle nom lu par TalkBack pour le champ (« Quantité de SÉRUM ÉCLAT »).
 * @param couleurBoutons fond des boutons « − » / « + » ; par défaut le tonal de Material. À
 *   fixer quand le fond de la ligne change (ligne mise en évidence en `primaryContainer`, où le
 *   tonal par défaut se confond avec elle) : `colorScheme.surface`.
 * @param onRetirer si non nul (ligne d'une session en brouillon), le « − » devient un bouton
 *   corbeille « [libelleRetrait] » dès qu'un pas de plus ne laisserait rien au-dessus de
 *   [minimum] ([moinsRetireLaLigne], sur la valeur affichée, tapée comprise) : il appelle
 *   [onRetirer] au lieu d'écrire 0. Une frappe en cours est abandonnée, pas écrite sur la ligne
 *   retirée. Taper 0 au clavier reste une quantité, jamais un retrait.
 * @param onSaisie la quantité affichée, frappe en cours comprise, à chaque changement — pour
 *   montrer ce qu'elle donnera (écart d'inventaire, TASK-34.6) **sans l'écrire** : seule
 *   [onChange] écrit, aux moments décrits plus haut.
 */
@Composable
fun StepperQuantite(
    quantite: Double,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    minimum: Double = 0.0,
    pas: Double = 1.0,
    taille: TailleStepper = TailleStepper.Ligne,
    libelle: String = "Quantité",
    enabled: Boolean = true,
    couleurBoutons: Color = Color.Unspecified,
    onRetirer: (() -> Unit)? = null,
    libelleRetrait: String = "Retirer la ligne",
    onSaisie: ((Double) -> Unit)? = null,
) {
    val onChangeCourant by rememberUpdatedState(onChange)
    val onSaisieCourant by rememberUpdatedState(onSaisie)
    val quantiteCourante by rememberUpdatedState(quantite)
    val focus = LocalFocusManager.current

    var texte by remember { mutableStateOf(TextFieldValue(FormatUtils.formatQuantiteAffichage(quantite))) }
    var modifiee by remember { mutableStateOf(false) }
    var rafaleRejetee by remember { mutableStateOf(false) }

    fun afficher(valeur: Double) {
        texte = TextFieldValue(FormatUtils.formatQuantiteAffichage(valeur))
    }

    fun emettre(valeur: Double) {
        val normalisee = FormatUtils.normaliserQuantite(valeur)
        if (normalisee >= minimum && normalisee != quantiteCourante) onChangeCourant(normalisee)
    }

    fun valider() {
        val q = quantiteAEcrire(normaliserSaisieDecimale(texte.text), quantiteCourante, modifiee)
        modifiee = false
        if (q != null && q >= minimum) {
            afficher(q)
            emettre(q)
        } else {
            afficher(quantiteCourante)
        }
    }

    fun avancer(delta: Double) {
        val tapee = normaliserSaisieDecimale(texte.text).toDoubleOrNull()
            ?.takeIf { modifiee && it >= 0 }
            ?.let(FormatUtils::normaliserQuantite)
        val nouvelle = FormatUtils.normaliserQuantite(maxOf(minimum, (tapee ?: quantiteCourante) + delta))
        modifiee = false
        rafaleRejetee = false
        afficher(nouvelle)
        emettre(nouvelle)
    }

    // Quantité changée ailleurs (scan, autre écran) : affichée, sauf pendant une frappe.
    LaunchedEffect(quantite) {
        if (!modifiee) afficher(quantite)
    }

    // Ce que la frappe donnerait, sans l'écrire (une rafale rejetée ramène la quantité en base).
    LaunchedEffect(texte.text, modifiee, quantite) {
        onSaisieCourant?.invoke(quantiteAffichee(normaliserSaisieDecimale(texte.text), quantite, modifiee))
    }

    // Composant retiré (ligne sortie de l'écran, navigation) : la frappe en cours est écrite.
    DisposableEffect(Unit) {
        onDispose { if (modifiee && !rafaleRejetee) valider() }
    }

    val styleTexte = when (taille) {
        TailleStepper.Ligne -> MaterialTheme.typography.titleLarge
        TailleStepper.Grande -> MaterialTheme.typography.displaySmall
    }.copy(
        textAlign = TextAlign.Center,
        fontFeatureSettings = "tnum",
        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
    )
    var focalise by remember { mutableStateOf(false) }
    val couleursBoutons = if (couleurBoutons == Color.Unspecified) {
        IconButtonDefaults.filledTonalIconButtonColors()
    } else {
        IconButtonDefaults.filledTonalIconButtonColors(containerColor = couleurBoutons)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (taille == TailleStepper.Grande) 16.dp else 4.dp),
        modifier = modifier,
    ) {
        val retrait = onRetirer != null &&
            moinsRetireLaLigne(quantiteAffichee(normaliserSaisieDecimale(texte.text), quantite, modifiee), minimum, pas)
        if (retrait) {
            FilledTonalIconButton(
                onClick = {
                    // La frappe en cours ne doit pas être écrite sur la ligne qu'on retire.
                    modifiee = false
                    rafaleRejetee = false
                    onRetirer?.invoke()
                },
                enabled = enabled,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
                modifier = Modifier.size(taille.bouton),
            ) {
                Icon(Icons.Filled.Delete, contentDescription = libelleRetrait)
            }
        } else {
            FilledTonalIconButton(
                onClick = { avancer(-pas) },
                enabled = enabled && quantite > minimum,
                colors = couleursBoutons,
                modifier = Modifier.size(taille.bouton),
            ) {
                Icon(IconesStockCollect.Retirer, contentDescription = "Retirer ${libellePas(pas)}")
            }
        }
        BasicTextField(
            value = texte,
            onValueChange = { nouveau ->
                when {
                    rafaleRejetee -> Unit
                    saisieQuantiteAcceptable(nouveau.text) -> {
                        if (nouveau.text != texte.text) modifiee = true
                        texte = nouveau
                    }
                    nouveau.text.length > texte.text.length -> {
                        // Frappe qui ne donne plus une quantité (8e chiffre, 4e décimale, lettre) :
                        // le plus souvent une rafale de douchette. Tout est annulé jusqu'à
                        // Entrée — écrire les premiers chiffres d'un code-barres comme quantité
                        // serait pire que refaire une saisie.
                        rafaleRejetee = true
                        modifiee = false
                        afficher(quantiteCourante)
                    }
                    else -> Unit
                }
            },
            enabled = enabled,
            singleLine = true,
            textStyle = styleTexte,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                if (rafaleRejetee) rafaleRejetee = false else valider()
                focus.clearFocus()
            }),
            modifier = Modifier
                .widthIn(min = taille.champMin, max = taille.champMax)
                .heightIn(min = taille.bouton)
                .semantics { contentDescription = libelle }
                .onFocusChanged { etat ->
                    if (etat.isFocused && !focalise) {
                        // Tout sélectionner : la première frappe remplace la quantité.
                        texte = texte.copy(selection = TextRange(0, texte.text.length))
                    }
                    if (!etat.isFocused && focalise) {
                        if (modifiee && !rafaleRejetee) valider()
                        rafaleRejetee = false
                    }
                    focalise = etat.isFocused
                },
            decorationBox = { champ ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .heightIn(min = taille.bouton)
                        .border(
                            width = 2.dp,
                            color = if (focalise) MaterialTheme.colorScheme.primary else Color.Transparent,
                            shape = MaterialTheme.shapes.small,
                        )
                        .padding(horizontal = 8.dp),
                ) { champ() }
            },
        )
        FilledTonalIconButton(
            onClick = { avancer(pas) },
            enabled = enabled,
            colors = couleursBoutons,
            modifier = Modifier.size(taille.bouton),
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Ajouter ${libellePas(pas)}")
        }
    }
}

/** « 1 » pour un pas entier, « 0,5 » sinon : lu par TalkBack sur les boutons. */
private fun libellePas(pas: Double): String = FormatUtils.formatQuantiteAffichage(pas)

@ApercusClairSombre
@Composable
private fun ApercuStepper() {
    StockCollectTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(16.dp)) {
                var q by remember { mutableStateOf(6.0) }
                StepperQuantite(quantite = q, onChange = { q = it })
                StepperQuantite(quantite = 1.0, onChange = {}, onRetirer = {}, libelleRetrait = "Retirer SÉRUM ÉCLAT")
                StepperQuantite(quantite = 0.0, onChange = {}, taille = TailleStepper.Grande)
                StepperQuantite(quantite = 1.25, onChange = {}, enabled = false)
            }
        }
    }
}
