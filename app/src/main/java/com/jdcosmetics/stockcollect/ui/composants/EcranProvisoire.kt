package com.jdcosmetics.stockcollect.ui.composants

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * **Échafaudage temporaire** (TASK-25) : écran de remplacement qui permet de parcourir toute la
 * navigation avant la réécriture des écrans. Bandeau correct (titre, contexte, retour), un état vide
 * qui dit que l'écran arrive, et des boutons de navigation de test. À supprimer quand plus aucun
 * écran ne l'appelle.
 */
@Composable
fun EcranProvisoire(
    titre: String,
    sousTitre: String? = null,
    onRetour: (() -> Unit)? = null,
    logo: Boolean = false,
    actionsNavigation: @Composable ColumnScope.() -> Unit = {},
) {
    Scaffold(
        topBar = { BandeauEntete(titre = titre, sousTitre = sousTitre, onRetour = onRetour, logo = logo) },
    ) { marges ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(marges)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            EtatVide(
                icone = Icons.Filled.Build,
                titre = "Écran en cours de réécriture",
                message = "« $titre » arrive avec la nouvelle interface.",
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
                content = actionsNavigation,
            )
        }
    }
}
