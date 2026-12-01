package com.jdcosmetics.stockcollect.ui.detail

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.StatutSync
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.ui.export.ExportUiState
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Détail sans ViewModel (TASK-25) : « Exporter en CSV » ouvre **directement** le dialogue
 * d'enregistrement du système (`CreateDocument("text/csv")`, nom `STOCK_….csv`) et le fichier
 * choisi part à l'export — dans l'app, `ExportViewModel.exporterSession(id, uri)`.
 */
@RunWith(AndroidJUnit4::class)
class EcranDetailExportTest {

    @get:Rule
    val regle = createComposeRule()

    private val uriChoisie = Uri.parse("content://com.android.providers.downloads.documents/document/42")

    /** Registre factice : note le contrat et l'entrée, et répond comme si l'utilisateur avait choisi [uriChoisie]. */
    private class RegistreFactice(private val reponse: Uri?) : ActivityResultRegistry() {
        var contrat: ActivityResultContract<*, *>? = null
        var entree: Any? = null

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?,
        ) {
            contrat = contract
            entree = input
            dispatchResult(requestCode, reponse)
        }
    }

    private fun afficher(registre: RegistreFactice, type: String, onFichier: (Uri) -> Unit) {
        val proprietaire = object : ActivityResultRegistryOwner {
            override val activityResultRegistry: ActivityResultRegistry = registre
        }
        regle.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides proprietaire) {
                StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                    val lancer = rememberLanceurExportCsv(nomFichier = { "STOCK_20102026_1432.csv" }, onFichierChoisi = onFichier)
                    DetailSession(
                        etat = DonneesDetail(
                            session = sessionApercu(type = type, statut = StatutSession.CLOTUREE, statutSync = StatutSync.NON_SYNCHRONISEE),
                            introuvable = false,
                            lignes = lignesApercu,
                            syncState = SyncUiState.Idle,
                            exportState = ExportUiState.Idle,
                        ),
                        onRetour = {}, onEnvoyer = {}, onConsulterEtat = {}, onExporter = lancer,
                        onFermerErreurExport = {}, onReprendreSaisie = {},
                    )
                }
            }
        }
    }

    @Test
    fun exporter_lance_le_dialogue_d_enregistrement_et_transmet_le_fichier() {
        val registre = RegistreFactice(uriChoisie)
        val recus = mutableListOf<Uri>()
        afficher(registre, TypeOperation.INVENTAIRE) { recus += it }

        regle.onNodeWithTag(TagsDetail.EXPORTER).assertIsEnabled().performClick()
        regle.waitForIdle()

        assertTrue("contrat : ${registre.contrat}", registre.contrat is ActivityResultContracts.CreateDocument)
        assertEquals("STOCK_20102026_1432.csv", registre.entree)
        assertEquals(listOf(uriChoisie), recus)
    }

    @Test
    fun dialogue_annule_rien_n_est_exporte() {
        val registre = RegistreFactice(null)
        val recus = mutableListOf<Uri>()
        afficher(registre, TypeOperation.INVENTAIRE) { recus += it }

        regle.onNodeWithTag(TagsDetail.EXPORTER).performClick()
        regle.waitForIdle()

        assertTrue(recus.isEmpty())
    }

    @Test
    fun une_ancienne_sortie_s_exporte_mais_ne_s_envoie_pas() {
        val registre = RegistreFactice(uriChoisie)
        val recus = mutableListOf<Uri>()
        afficher(registre, TypeOperation.SORTIE) { recus += it }

        regle.onNodeWithTag(TagsDetail.ENVOYER).assertDoesNotExist()
        regle.onAllNodesWithText("Sortie de stock", substring = true).onFirst().assertExists()
        regle.onNodeWithTag(TagsDetail.EXPORTER).performClick()
        regle.waitForIdle()

        assertEquals(listOf(uriChoisie), recus)
    }
}
