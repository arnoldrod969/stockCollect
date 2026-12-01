package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/**
 * Champ de recherche en pilule (surface tonale, sans soulignement), icône loupe à gauche, bouton
 * d'effacement (48 dp) dès qu'il y a du texte.
 *
 * Saisie en majuscules par défaut : les libellés et codes du catalogue le sont. Le filtrage reste
 * à l'appelant (insensible à la casse de préférence). Quand ce champ a le focus, une douchette
 * tape **dans le champ** (règle de `ScannerMateriel`) : la recherche reçoit alors le code, ce qui
 * est le comportement attendu d'un champ de recherche.
 *
 * @param onRecherche action « Rechercher » du clavier ; le clavier se ferme ensuite.
 */
@Composable
fun ChampRecherche(
    valeur: String,
    onValeurChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    indication: String = "Rechercher par nom ou code",
    onRecherche: ((String) -> Unit)? = null,
    enabled: Boolean = true,
) {
    val focus = LocalFocusManager.current
    TextField(
        value = valeur,
        onValueChange = onValeurChange,
        enabled = enabled,
        singleLine = true,
        placeholder = { Text(indication, maxLines = 1) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = if (valeur.isNotEmpty()) {
            {
                IconButton(onClick = { onValeurChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = "Effacer la recherche")
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrect = false,
            imeAction = ImeAction.Search,
        ),
        keyboardActions = KeyboardActions(onSearch = {
            onRecherche?.invoke(valeur)
            focus.clearFocus()
        }),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
        textStyle = MaterialTheme.typography.bodyLarge,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
    )
}

@ApercusClairSombre
@Composable
private fun ApercuChampRecherche() {
    StockCollectTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                ChampRecherche(valeur = "", onValeurChange = {})
                var texte by remember { mutableStateOf("SÉRUM ÉCLAT") }
                ChampRecherche(valeur = texte, onValeurChange = { texte = it })
            }
        }
    }
}
