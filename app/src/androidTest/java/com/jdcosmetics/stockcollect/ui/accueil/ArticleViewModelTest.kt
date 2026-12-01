package com.jdcosmetics.stockcollect.ui.accueil

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArtCodebarreEntity
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.domain.service.BarcodeScanService
import com.jdcosmetics.stockcollect.domain.service.InfoStock
import com.jdcosmetics.stockcollect.domain.service.StockEnLigneService
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import com.jdcosmetics.stockcollect.surThreadPrincipal
import com.jdcosmetics.stockcollect.ui.navigation.Routes
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fiche article hors session (TASK-25), sur une base Room en mémoire et les vrais dispatchers.
 *
 * Le bogue corrigé : l'ancien « Scanner un article » de l'accueil passait par le scan de saisie et
 * pouvait ajouter une ligne au brouillon resté ouvert. Ici, un brouillon existe, on scanne, on
 * cherche, on ouvre des articles — et aucune ligne n'apparaît. Second bogue : un article sans
 * code-barres principal trouvé par recherche s'affiche correctement (« aucun »).
 *
 * Le client réseau est construit mais jamais appelé (la consultation en ligne n'est pas demandée).
 */
@RunWith(AndroidJUnit4::class)
class ArticleViewModelTest {

    @get:Rule
    val regle = createComposeRule()

    private lateinit var db: StockCollectDatabase
    private lateinit var store: ViewModelStore
    private lateinit var parametres: ParametresSync
    private var idBrouillon = 0L

    @Before
    fun preparer() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        parametres = ParametresSync(context)
        store = ViewModelStore()
        db.articleDao().insertOrReplace(
            listOf(
                ArticleEntity("P1", "3600000000011", "CRÈME MAINS 50ML", prix = 1500.0, dateImport = "2026-10-01T08:00:00"),
                ArticleEntity("P2", null, "SAVON SANS CODE", prix = 800.0, dateImport = "2026-10-01T08:00:00"),
            )
        )
        db.artCodebarreDao().insertOrReplace(listOf(ArtCodebarreEntity("3600000000099", "P2", "2026-10-01T08:00:00")))
        idBrouillon = db.sessionDao().insert(
            SessionEntity(typeOperation = TypeOperation.INVENTAIRE, dateHeureDebut = "2026-10-20T08:00:00", lieu = "DEPOT")
        )
    }

    @After
    fun nettoyer() {
        surThreadPrincipal { store.clear() }
        db.close()
    }

    private fun viewModel(vararg arguments: Pair<String, String>): ArticleViewModel {
        val client = NirgescomClient(parametres)
        val scan = BarcodeScanService(db.articleDao(), db.artCodebarreDao())
        val stock = StockNirgescomService(client, parametres, db.stockDao())
        val enLigne = StockEnLigneService(client, parametres, db.magasinDao(), db.articleDao())
        return surThreadPrincipal {
            ViewModelProvider(
                store,
                viewModelFactory {
                    initializer { ArticleViewModel(SavedStateHandle(mapOf(*arguments)), scan, db.articleDao(), stock, enLigne) }
                }
            )[ArticleViewModel::class.java]
        }
    }

    private fun ArticleViewModel.attendre(delaiMs: Long = 5_000, condition: (EtatArticle) -> Boolean): EtatArticle {
        val fin = System.currentTimeMillis() + delaiMs
        while (System.currentTimeMillis() < fin) {
            val e = etat.value
            if (condition(e)) return e
            Thread.sleep(20)
        }
        fail("Condition jamais remplie en $delaiMs ms. Dernier état : ${etat.value}")
        error("inatteignable")
    }

    private fun aucuneLigneAjoutee() = runBlocking {
        assertEquals(0, db.ligneCollecteDao().countToutes())
        val brouillon = db.sessionDao().getById(idBrouillon)!!
        assertEquals(StatutSession.BROUILLON, brouillon.statut)
        assertEquals(0, brouillon.nbLignes)
    }

    @Test
    fun consulter_n_ajoute_jamais_rien_a_une_session() {
        val vm = viewModel()
        assertTrue(vm.ouvertSansArgument)

        surThreadPrincipal { vm.scanner("3600000000011") }
        val trouve = vm.attendre { it.fiche is FicheArticle.Trouvee }.fiche as FicheArticle.Trouvee
        assertEquals("P1", trouve.article.codeProduit)
        assertFalse(trouve.viaTableCB)
        assertEquals(InfoStock.Inconnu, trouve.stock)

        // Code secondaire : résolu en deux étapes.
        surThreadPrincipal { vm.scanner("3600000000099") }
        val viaCB = vm.attendre { (it.fiche as? FicheArticle.Trouvee)?.article?.codeProduit == "P2" }.fiche as FicheArticle.Trouvee
        assertTrue(viaCB.viaTableCB)

        surThreadPrincipal { vm.scanner("0000000000000") }
        assertEquals(FicheArticle.CodeInconnu("0000000000000"), vm.attendre { it.fiche is FicheArticle.CodeInconnu }.fiche)

        surThreadPrincipal { vm.rechercher("CRÈME") }
        val resultats = vm.attendre { it.resultats.isNotEmpty() }.resultats
        surThreadPrincipal { vm.choisir(resultats.first()) }
        vm.attendre { (it.fiche as? FicheArticle.Trouvee)?.article?.codeProduit == "P1" }

        aucuneLigneAjoutee()
    }

    @Test
    fun ouvert_sur_un_code_barre() {
        val parCodeBarre = viewModel(Routes.ARG_CODE_BARRE to "3600000000011")
        assertFalse(parCodeBarre.ouvertSansArgument)
        parCodeBarre.attendre { (it.fiche as? FicheArticle.Trouvee)?.article?.codeProduit == "P1" }
        aucuneLigneAjoutee()
    }

    @Test
    fun ouvert_sur_un_code_produit_inconnu() {
        val vm = viewModel(Routes.ARG_CODE_PRODUIT to "INCONNU")
        assertEquals(FicheArticle.ProduitInconnu("INCONNU"), vm.attendre { it.fiche is FicheArticle.ProduitInconnu }.fiche)
    }

    @Test
    fun article_sans_code_barre_principal_trouve_par_recherche_s_affiche() {
        val vm = viewModel()
        surThreadPrincipal { vm.rechercher("SAVON") }
        val article = vm.attendre { it.resultats.isNotEmpty() }.resultats.single()
        assertNull(article.codeBarrePrincipal)
        surThreadPrincipal { vm.choisir(article) }
        val etat = vm.attendre { it.fiche is FicheArticle.Trouvee }

        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                ContenuArticle(
                    etat = etat, modeScan = false, onOuvrirScan = {}, onCode = {}, onRecherche = {},
                    onChoisir = {}, onChargerTousDepots = {}, onBasculerZeros = {}, onRetour = {},
                )
            }
        }
        regle.onNodeWithTag(TagsArticle.NOM).assert(hasText("SAVON SANS CODE"))
        regle.onNodeWithTag(TagsArticle.CODE_BARRE_PRINCIPAL).assert(hasText("aucun"))
        regle.onNodeWithText("Stock inconnu").assertExists()
        aucuneLigneAjoutee()
    }

    @Test
    fun article_hors_catalogue_montre_code_et_tous_les_depots_sans_impasse() {
        val vm = viewModel(Routes.ARG_CODE_PRODUIT to "INCONNU")
        val etat = vm.attendre { it.fiche is FicheArticle.ProduitInconnu }
        // Aucun appel réseau implicite : « Dans tous les dépôts » attend le geste.
        assertEquals(StockTousDepots.NonDemande, etat.tousDepots)

        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                ContenuArticle(
                    etat = etat.copy(enLigneConfigure = true, nomEnLigne = "BAUME INCONNU"),
                    modeScan = false, onOuvrirScan = {}, onCode = {}, onRecherche = {},
                    onChoisir = {}, onChargerTousDepots = {}, onBasculerZeros = {}, onRetour = {},
                )
            }
        }
        regle.onNodeWithTag(TagsArticle.NOM).assert(hasText("BAUME INCONNU"))
        regle.onNodeWithText("INCONNU").assertExists()
        regle.onNodeWithTag(TagsArticle.HORS_CATALOGUE).assertExists()
        regle.onNodeWithText("Dans tous les dépôts").assertExists()
        regle.onNodeWithTag(TagsArticle.VOIR_TOUS_DEPOTS).assertExists()
        regle.onNodeWithText("Article introuvable", substring = true).assertDoesNotExist()
    }
}
