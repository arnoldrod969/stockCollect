package com.jdcosmetics.stockcollect.ui.historique

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Écran Sessions sans ViewModel (TASK-25) : puces des anciens types seulement quand il en reste,
 * filtre « À envoyer », et route d'ouverture choisie par le statut (brouillon → Saisie).
 */
@RunWith(AndroidJUnit4::class)
class EcranSessionsTest {

    @get:Rule
    val regle = createComposeRule()

    private fun session(id: Long, type: String, statut: String, sync: String = StatutSync.NON_SYNCHRONISEE) =
        SessionEntity(
            idSession = id, typeOperation = type, dateHeureDebut = "2026-10-2${id}T08:00:00",
            statut = statut, statutSync = sync, lieu = "DEPOT CENTRAL DEMO", nbLignes = id.toInt(),
        )

    /** Rejoue `HistoriqueViewModel.appliquerFiltre` sur une liste fixe. */
    private fun etat(toutes: List<SessionEntity>, type: String?, aEnvoyer: Boolean) = EtatSessions(
        sessions = PresentationSessions.filtrer(toutes, type, aEnvoyer),
        filtreType = type,
        aEnvoyerSeulement = aEnvoyer,
        typesFiltrables = PresentationSessions.typesFiltrables(toutes),
        nbTotal = toutes.size,
        nbAEnvoyer = toutes.count(PresentationSessions::estAEnvoyer),
    )

    private fun afficher(toutes: List<SessionEntity>, onSession: (SessionEntity) -> Unit = {}) {
        regle.setContent {
            var type by remember { mutableStateOf<String?>(null) }
            var aEnvoyer by remember { mutableStateOf(false) }
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                ContenuSessions(
                    etat = etat(toutes, type, aEnvoyer),
                    onFiltreType = { type = it },
                    onAEnvoyer = { aEnvoyer = it },
                    onSession = onSession,
                    onNouvelleSession = {},
                    idSelectionne = null,
                )
            }
        }
    }

    @Test
    fun sans_ancien_type_pas_de_puce_entree_ni_sortie() {
        afficher(listOf(session(1, TypeOperation.INVENTAIRE, StatutSession.CLOTUREE)))

        regle.onNodeWithTag(TagsSessions.puceType(TypeOperation.INVENTAIRE)).assertExists()
        regle.onNodeWithTag(TagsSessions.puceType(TypeOperation.COMMANDE)).assertExists()
        regle.onNodeWithTag(TagsSessions.puceType(TypeOperation.ENTREE)).assertDoesNotExist()
        regle.onNodeWithTag(TagsSessions.puceType(TypeOperation.SORTIE)).assertDoesNotExist()
    }

    @Test
    fun une_sortie_presente_fait_apparaitre_sa_puce_et_la_filtre() {
        afficher(
            listOf(
                session(1, TypeOperation.INVENTAIRE, StatutSession.CLOTUREE),
                session(2, TypeOperation.SORTIE, StatutSession.EXPORTEE),
            ),
        )
        regle.onNodeWithTag(TagsSessions.puceType(TypeOperation.ENTREE)).assertDoesNotExist()
        regle.onNodeWithTag(TagsSessions.puceType(TypeOperation.SORTIE)).performClick()

        regle.onNodeWithTag(TagsSessions.puceType(TypeOperation.SORTIE)).assertIsSelected()
        regle.onNodeWithTag(TagsSessions.session(2)).assertExists()
        regle.onNodeWithTag(TagsSessions.session(1)).assertDoesNotExist()
    }

    @Test
    fun filtre_a_envoyer_puis_etat_vide_propre() {
        afficher(listOf(session(1, TypeOperation.INVENTAIRE, StatutSession.CLOTUREE, StatutSync.SYNCHRONISEE)))

        regle.onNodeWithTag(TagsSessions.PUCE_A_ENVOYER).performClick()
        regle.onNodeWithText("Rien à envoyer").assertExists()
        regle.onNodeWithText("Voir toutes les sessions").performClick()
        regle.onNodeWithTag(TagsSessions.session(1)).assertExists()
    }

    @Test
    fun aucune_session_propose_d_en_commencer_une() {
        afficher(emptyList())
        regle.onNodeWithText("Aucune session").assertExists()
        regle.onNodeWithText("Nouvelle session").assertExists()
    }

    @Test
    fun un_brouillon_ouvre_la_saisie_une_cloturee_le_detail() {
        val routes = mutableListOf<String>()
        afficher(
            listOf(
                session(3, TypeOperation.INVENTAIRE, StatutSession.BROUILLON),
                session(2, TypeOperation.COMMANDE, StatutSession.CLOTUREE),
            ),
            // Ce que fait grapheSessions de la session touchée.
            onSession = { routes += PresentationSessions.routeOuverture(it) },
        )

        regle.onNodeWithTag(TagsSessions.session(3)).performClick()
        regle.onNodeWithTag(TagsSessions.session(2)).performClick()

        assertEquals(listOf("saisie/3", "detail/2"), routes)
    }
}
