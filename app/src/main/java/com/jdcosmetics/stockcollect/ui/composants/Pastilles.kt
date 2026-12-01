package com.jdcosmetics.stockcollect.ui.composants

import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.ui.theme.CouleurStatut
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme

/**
 * Libellé court d'un `StatutSession`, pour une pastille. Un statut inconnu s'affiche tel quel.
 */
fun libelleStatutSession(statut: String): String = StatutSession.label(statut)

/**
 * Pastille tonale générique : [libelle] sur le conteneur de [couleur], ou sur le neutre
 * `surfaceContainerHighest` quand [couleur] est `null`. Le libellé porte l'information, la couleur
 * ne fait que l'appuyer (lisible sans distinguer les teintes). [icone] facultative, devant le
 * libellé (tampon « Clôturée » de la fin de session).
 */
@Composable
fun Pastille(libelle: String, couleur: CouleurStatut?, modifier: Modifier = Modifier, icone: ImageVector? = null) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = couleur?.conteneur ?: MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = couleur?.surConteneur ?: MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = if (icone != null) 8.dp else 10.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
        ) {
            if (icone != null) Icon(icone, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(
                text = libelle,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

/**
 * Statut d'une session (`StatutSession.*`) : Brouillon ambre, Clôturée bleu, Exportée ardoise
 * (bleu-gris discret : le CSV est un repli), Abandonnée gris neutre (une trace, rien à faire),
 * couleurs de `StockCollectTheme.couleursStatut`
 * (contraste vérifié en clair et en sombre). Le vert est réservé à « Envoyée » ([PastilleEnvoi]).
 */
@Composable
fun PastilleStatut(statut: String, modifier: Modifier = Modifier) {
    Pastille(
        libelle = libelleStatutSession(statut),
        couleur = StockCollectTheme.couleursStatut.pourStatutSession(statut),
        modifier = modifier,
    )
}

/**
 * La pastille d'une session : son statut, sauf pour un inventaire Odoo partagé (TASK-34.2), dont
 * l'état est celui du document Odoo — « En cours dans Odoo » (ambre, comme un brouillon : on y
 * compte encore), « Validé dans Odoo » (vert : c'est arrivé), « Annulé dans Odoo » (gris).
 */
@Composable
fun PastilleSession(session: SessionEntity, modifier: Modifier = Modifier) {
    if (!InventairePartage.concerne(session)) {
        PastilleStatut(session.statut, modifier)
        return
    }
    val couleurs = StockCollectTheme.couleursStatut
    Pastille(
        libelle = libelleStatut(session),
        couleur = when (session.etatOdoo) {
            EtatOdoo.VALIDE -> couleurs.synchronisee
            EtatOdoo.ANNULE -> couleurs.pourStatutSession(StatutSession.ABANDONNEE)
            else -> couleurs.pourStatutSession(StatutSession.BROUILLON)
        },
        modifier = modifier,
    )
}

/** Le libellé de statut d'une session, l'état Odoo pour un inventaire partagé. */
fun libelleStatut(session: SessionEntity): String =
    if (InventairePartage.concerne(session)) InventairePartage.libelleEtat(session)
    else libelleStatutSession(session.statut)

/**
 * Statut d'envoi à Nirgescom (`StatutSync.*`), colonne distincte du statut de session : une
 * session peut être exportée **et** envoyée. Envoyée vert (le seul état vert : l'arrivée dans
 * Nirgescom), échec rouge, pas encore envoyée neutre. Libellés de `StatutSync.label` (vocabulaire de l'envoi), sauf [libelle] fourni — par
 * exemple le message d'erreur court d'un échec.
 */
@Composable
fun PastilleEnvoi(
    statutSync: String,
    modifier: Modifier = Modifier,
    libelle: String? = null,
    catalogue: String = Catalogue.NIRGESCOM,
) {
    val couleurs = StockCollectTheme.couleursStatut
    val couleur = when (statutSync) {
        StatutSync.SYNCHRONISEE -> couleurs.synchronisee
        StatutSync.ECHEC_SYNC -> couleurs.erreur
        else -> null
    }
    Pastille(libelle = libelle ?: StatutSync.label(statutSync, catalogue), couleur = couleur, modifier = modifier)
}

@ApercusClairSombre
@Composable
private fun ApercuPastilles() {
    StockCollectTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PastilleStatut(StatutSession.BROUILLON)
                    PastilleStatut(StatutSession.CLOTUREE)
                    PastilleStatut(StatutSession.EXPORTEE)
                    PastilleStatut(StatutSession.ABANDONNEE)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PastilleEnvoi(StatutSync.NON_SYNCHRONISEE)
                    PastilleEnvoi(StatutSync.SYNCHRONISEE)
                }
                PastilleEnvoi(StatutSync.ECHEC_SYNC)
            }
        }
    }
}
