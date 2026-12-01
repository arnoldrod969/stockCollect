package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.domain.service.SyncService
import com.jdcosmetics.stockcollect.data.remote.InventairesOdooClient
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.prefs.PreferencesSaisie
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.repository.SessionRepository
import com.jdcosmetics.stockcollect.domain.service.BarcodeScanService
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import com.jdcosmetics.stockcollect.surThreadPrincipal
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Écran de saisie Compose (TASK-25), sur une base Room en mémoire et le vrai ViewModel : le scan
 * +1 et son « Annuler », la feuille de pré-commande, le balayage et son « Annuler », la clôture
 * qui mène à la fin de session. Caméra coupée (`cameraDisponible = false`) : les scans passent
 * par [SaisieViewModel.traiterCode], le chemin commun de la caméra et de la douchette.
 */
@RunWith(AndroidJUnit4::class)
class EcranSaisieTest {

    @get:Rule
    val regle = createComposeRule()

    private lateinit var db: StockCollectDatabase
    private lateinit var store: ViewModelStore
    private lateinit var vm: SaisieViewModel
    private var clotureeAvec: Long? = null
    private var abandonnee = false

    @Before
    fun preparer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        val repository = SessionRepository(db.sessionDao(), db.ligneCollecteDao(), db.articleDao(), db.articleOdooDao())
        val parametres = ParametresSync(context)
        val stockService = StockNirgescomService(NirgescomClient(parametres), parametres, db.stockDao())
        store = ViewModelStore()
        vm = surThreadPrincipal {
            ViewModelProvider(
                store,
                viewModelFactory {
                    initializer {
                        SaisieViewModel(
                            repository, parametres, stockService,
                            BarcodeScanService(db.articleDao(), db.artCodebarreDao()),
                            PreferencesSaisie(context),
                            SyncService(
                                db.sessionDao(), db.ligneCollecteDao(), NirgescomClient(parametres), parametres,
                                InventairesOdooClient(parametres), db.ligneOdooDao(),
                            ),
                        )
                    }
                },
            )[SaisieViewModel::class.java]
        }
        runBlocking {
            db.articleDao().insertOrReplace(
                listOf(
                    ArticleEntity(
                        codeProduit = "P1", codeBarrePrincipal = "3600000000001",
                        nomProduit = "SERUM ECLAT", prix = 12500.0, dateImport = "2026-10-01T00:00:00",
                    ),
                ),
            )
        }
    }

    @After
    fun nettoyer() {
        surThreadPrincipal { store.clear() }
        db.close()
    }

    private fun session(type: String): Long = runBlocking {
        db.sessionDao().insert(
            if (type == TypeOperation.COMMANDE) {
                SessionEntity(
                    typeOperation = type, dateHeureDebut = "2026-10-21T09:00:00",
                    statut = StatutSession.BROUILLON, lieu = "DEPOT SUPER MARCHE PREVA",
                    nomClient = "Mme Ngo", numDocument = "CMD-22020104-T2-20261021-0001",
                )
            } else {
                SessionEntity(
                    typeOperation = type, dateHeureDebut = "2026-10-21T09:00:00",
                    statut = StatutSession.BROUILLON, lieu = "DEPOT SUPER MARCHE PREVA",
                )
            },
        )
    }

    private fun afficher(idSession: Long) {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                EcranSaisie(
                    vm = vm,
                    idSession = idSession,
                    onRetour = {},
                    onCloturee = { clotureeAvec = it },
                    cameraDisponible = false,
                    onAbandonnee = { abandonnee = true },
                )
            }
        }
        regle.waitUntil(5_000) { vm.sessionCourante.value?.idSession == idSession }
    }

    private fun quantiteEnBase(idSession: Long): Double? = runBlocking {
        db.ligneCollecteDao().getLigneBySessionAndProduit(idSession, "P1")?.quantite
    }

    private fun attendreQuantite(idSession: Long, attendue: Double?) {
        regle.waitUntil(5_000) { quantiteEnBase(idSession) == attendue }
    }

    private fun ligneAffichee() = regle.onAllNodesWithTag(TagsSaisie.ligne("P1"))

    @Test
    fun inventaire_unScanCompteUn_etAnnulerDefaitCeScan() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)

        surThreadPrincipal { vm.traiterCode("3600000000001") }
        attendreQuantite(id, 1.0)
        regle.waitUntil(5_000) { ligneAffichee().fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithText("+1").assertIsDisplayed()

        surThreadPrincipal { vm.traiterCode("3600000000001") }
        attendreQuantite(id, 2.0)

        // « Annuler » du dernier scan : retranche ce +1, garde la ligne.
        regle.waitUntil(5_000) { regle.onAllNodes(hasText("Annuler")).fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithText("Annuler").performClick()
        attendreQuantite(id, 1.0)
    }

    @Test
    fun inventaire_annulerLeScanQuiACreeLaLigne_laRetire() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)

        surThreadPrincipal { vm.traiterCode("3600000000001") }
        attendreQuantite(id, 1.0)
        regle.waitUntil(5_000) { regle.onAllNodes(hasText("Annuler")).fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithText("Annuler").performClick()
        attendreQuantite(id, null)
    }

    @Test
    fun codeInconnu_neCreeRien_etLeDit() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)

        surThreadPrincipal { vm.traiterCode("0000000000000") }
        regle.waitUntil(5_000) {
            regle.onAllNodes(hasText("Code-barres inconnu", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(null, quantiteEnBase(id))
    }

    @Test
    fun preCommande_leScanOuvreLaFeuille_etAjouteLaQuantiteChoisie() {
        val id = session(TypeOperation.COMMANDE)
        afficher(id)

        surThreadPrincipal { vm.traiterCode("3600000000001") }
        regle.waitUntil(5_000) {
            regle.onAllNodesWithTag(TagsSaisie.AJOUTER_COMMANDE).fetchSemanticsNodes().isNotEmpty()
        }
        // Rien n'est écrit avant la confirmation.
        assertEquals(null, quantiteEnBase(id))
        regle.onNodeWithText("Prix rayon (figé)").assertIsDisplayed()

        regle.onNodeWithTag(TagsSaisie.AJOUTER_COMMANDE).performClick()
        attendreQuantite(id, 1.0)
        val prix = runBlocking { db.ligneCollecteDao().getLigneBySessionAndProduit(id, "P1")?.prixVenteSnap }
        assertEquals(12500.0, prix!!, 0.0)
    }

    @Test
    fun balayage_retireLaLigne_etAnnulerLaRemetTelleQuelle() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)
        surThreadPrincipal { vm.traiterCode("3600000000001") }
        surThreadPrincipal { vm.traiterCode("3600000000001") }
        surThreadPrincipal { vm.traiterCode("3600000000001") }
        attendreQuantite(id, 3.0)
        regle.waitUntil(5_000) { ligneAffichee().fetchSemanticsNodes().isNotEmpty() }
        // La mise en évidence et la Snackbar du dernier scan passent avant le geste.
        regle.mainClock.advanceTimeBy(DUREE_MISE_EN_EVIDENCE_MS + 500)

        regle.onNodeWithTag(TagsSaisie.ligne("P1")).performTouchInput { swipeLeft() }
        attendreQuantite(id, null)

        regle.waitUntil(5_000) {
            regle.onAllNodes(hasText("SERUM ECLAT retiré")).fetchSemanticsNodes().isNotEmpty()
        }
        regle.onNodeWithText("Annuler").performClick()
        attendreQuantite(id, 3.0)
        regle.waitUntil(5_000) { ligneAffichee().fetchSemanticsNodes().isNotEmpty() }
    }

    private fun corbeilles() = regle.onAllNodes(hasContentDescription("Retirer SERUM ECLAT"))

    @Test
    fun corbeille_auDernierPas_retireLaLigne_etAnnulerLaRemet() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)
        surThreadPrincipal { vm.traiterCode("3600000000001") }
        surThreadPrincipal { vm.traiterCode("3600000000001") }
        attendreQuantite(id, 2.0)
        regle.waitUntil(5_000) { ligneAffichee().fetchSemanticsNodes().isNotEmpty() }
        regle.mainClock.advanceTimeBy(DUREE_MISE_EN_EVIDENCE_MS + 500)

        // À 2, « − » reste un moins : pas de corbeille, il descend à 1.
        assertEquals(0, corbeilles().fetchSemanticsNodes().size)
        regle.onNodeWithContentDescription("Retirer 1").performClick()
        attendreQuantite(id, 1.0)

        // À 1, il devient la corbeille : la ligne part, jamais écrite à 0.
        regle.waitUntil(5_000) { corbeilles().fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithContentDescription("Retirer SERUM ECLAT").performClick()
        attendreQuantite(id, null)

        regle.waitUntil(5_000) {
            regle.onAllNodes(hasText("SERUM ECLAT retiré")).fetchSemanticsNodes().isNotEmpty()
        }
        regle.onNodeWithText("Annuler").performClick()
        attendreQuantite(id, 1.0)
        regle.waitUntil(5_000) { ligneAffichee().fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun corbeille_existeAussiEnPreCommande() {
        val id = session(TypeOperation.COMMANDE)
        afficher(id)
        surThreadPrincipal { vm.traiterCode("3600000000001") }
        regle.waitUntil(5_000) {
            regle.onAllNodesWithTag(TagsSaisie.AJOUTER_COMMANDE).fetchSemanticsNodes().isNotEmpty()
        }
        regle.onNodeWithTag(TagsSaisie.AJOUTER_COMMANDE).performClick()
        attendreQuantite(id, 1.0)

        regle.waitUntil(5_000) { corbeilles().fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithContentDescription("Retirer SERUM ECLAT").performClick()
        attendreQuantite(id, null)
    }

    @Test
    fun appuiLong_offreRetirerDeLaSession_quelleQueSoitLaQuantite() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)
        repeat(5) { surThreadPrincipal { vm.traiterCode("3600000000001") } }
        attendreQuantite(id, 5.0)
        regle.waitUntil(5_000) { ligneAffichee().fetchSemanticsNodes().isNotEmpty() }
        regle.mainClock.advanceTimeBy(DUREE_MISE_EN_EVIDENCE_MS + 500)

        regle.onNodeWithText("SERUM ECLAT").performTouchInput { longClick() }
        regle.waitUntil(5_000) {
            regle.onAllNodes(hasText(LIBELLE_RETIRER_DE_LA_SESSION)).fetchSemanticsNodes().isNotEmpty()
        }
        regle.onNodeWithText(LIBELLE_RETIRER_DE_LA_SESSION).performClick()
        attendreQuantite(id, null)

        regle.waitUntil(5_000) { regle.onAllNodes(hasText("Annuler")).fetchSemanticsNodes().isNotEmpty() }
        regle.onNodeWithText("Annuler").performClick()
        attendreQuantite(id, 5.0)
    }

    @Test
    fun cloture_recapitulatifPuisFinDeSession() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)
        surThreadPrincipal { vm.traiterCode("3600000000001") }
        attendreQuantite(id, 1.0)
        regle.waitUntil(5_000) { vm.lignes.value.orEmpty().isNotEmpty() }

        regle.onNodeWithTag(TagsSaisie.CLOTURER).performClick()
        regle.waitUntil(5_000) {
            regle.onAllNodesWithTag(TagsSaisie.CONFIRMER_CLOTURE).fetchSemanticsNodes().isNotEmpty()
        }
        regle.onNodeWithText("Clôturer l'inventaire ?").assertIsDisplayed()
        regle.onNodeWithTag(TagsSaisie.CONFIRMER_CLOTURE).performClick()

        regle.waitUntil(5_000) { clotureeAvec == id }
        val statut = runBlocking { db.sessionDao().getById(id)?.statut }
        assertEquals(StatutSession.CLOTUREE, statut)
    }

    @Test
    fun abandon_parLeMenu_confirme_marqueAbandonnee_etRevientALAccueil() {
        val id = session(TypeOperation.COMMANDE)
        afficher(id)
        runBlocking {
            db.ligneCollecteDao().insert(
                com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity(
                    idSession = id, codeProduit = "P1", nomProduitSnap = "SERUM ECLAT",
                    quantite = 2.0, dateSaisie = "2026-10-21T09:05:00", prixVenteSnap = 12500.0,
                )
            )
        }
        regle.waitUntil(5_000) { ligneAffichee().fetchSemanticsNodes().isNotEmpty() }

        regle.onNodeWithTag(TagsSaisie.MENU).performClick()
        regle.onNodeWithTag(TagsSaisie.ABANDONNER).performClick()
        regle.onNodeWithText(TITRE_ABANDON).assertIsDisplayed()
        regle.onNodeWithText("Pré-commande de Mme Ngo", substring = true).assertIsDisplayed()

        // « Garder » ne change rien.
        regle.onNodeWithText("Garder").performClick()
        assertEquals(StatutSession.BROUILLON, runBlocking { db.sessionDao().getById(id) }!!.statut)

        regle.onNodeWithTag(TagsSaisie.MENU).performClick()
        regle.onNodeWithTag(TagsSaisie.ABANDONNER).performClick()
        regle.onNodeWithTag(TagsSaisie.CONFIRMER_ABANDON).performClick()

        regle.waitUntil(5_000) { abandonnee }
        assertEquals(StatutSession.ABANDONNEE, runBlocking { db.sessionDao().getById(id) }!!.statut)
        assertEquals("Lignes gardées", 2.0, quantiteEnBase(id)!!, 0.0)
        assertEquals(null, clotureeAvec)
    }

    @Test
    fun cloture_sessionVide_estExpliqueeSansRienClore() {
        val id = session(TypeOperation.INVENTAIRE)
        afficher(id)

        regle.onNodeWithTag(TagsSaisie.CLOTURER).performClick()
        regle.onNodeWithText("Aucun article dans cette session").assertIsDisplayed()
        val statut = runBlocking { db.sessionDao().getById(id)?.statut }
        assertEquals(StatutSession.BROUILLON, statut)
    }
}
