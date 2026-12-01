package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.domain.service.SyncService
import com.jdcosmetics.stockcollect.data.remote.InventairesOdooClient
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jdcosmetics.stockcollect.EnregistreurLiveData
import com.jdcosmetics.stockcollect.attendre
import com.jdcosmetics.stockcollect.data.db.StockCollectDatabase
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.db.entity.StockEntity
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.prefs.PreferencesSaisie
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.repository.SessionRepository
import com.jdcosmetics.stockcollect.domain.service.BarcodeScanService
import com.jdcosmetics.stockcollect.domain.service.StockNirgescomService
import com.jdcosmetics.stockcollect.surThreadPrincipal
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * TASK-5 #1 et #2, sur une base Room en mémoire et les vrais dispatchers.
 *
 * #1 : un changement de session ne laisse pas l'ancien collecteur de lignes publier.
 * #2 : `creerSession` ne reprend un brouillon que du type demandé ; sinon il rend la main.
 */
@RunWith(AndroidJUnit4::class)
class SaisieViewModelTest {

    private lateinit var db: StockCollectDatabase
    private lateinit var store: ViewModelStore
    private lateinit var vm: SaisieViewModel
    private lateinit var parametres: ParametresSync
    private lateinit var reglagesAvant: List<String>

    @Before
    fun preparer() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, StockCollectDatabase::class.java).build()
        val repository = SessionRepository(db.sessionDao(), db.ligneCollecteDao(), db.articleDao(), db.articleOdooDao())
        parametres = ParametresSync(context)
        reglagesAvant = listOf(parametres.magasinCode, parametres.stockMagasinCode, parametres.stockArreteLe)
        // Jamais appelé en réseau ici : la saisie ne lit que la copie locale du stock.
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
                }
            )[SaisieViewModel::class.java]
        }
        runBlocking {
            db.articleDao().insertOrReplace(listOf(article("P1"), article("P2")))
        }
    }

    @After
    fun nettoyer() {
        surThreadPrincipal { store.clear() }   // annule viewModelScope, donc les collecteurs
        // Préférences réelles de l'appareil : remises comme on les a trouvées.
        parametres.magasinCode = reglagesAvant[0]
        parametres.stockMagasinCode = reglagesAvant[1]
        parametres.stockArreteLe = reglagesAvant[2]
        db.close()
    }

    // ---- #1 : observerLignes ----

    @Test
    fun changerDeSession_lAncienCollecteurNePubliePlus() {
        val a = session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00")
        val b = session(TypeOperation.INVENTAIRE, "2026-09-11T08:00:00")
        ligne(a, "P1", 1.0)
        ligne(b, "P1", 2.0)

        surThreadPrincipal { vm.chargerSessionExistante(a) }
        vm.lignes.attendre { it.isNotEmpty() && it.all { l -> l.idSession == a } }
        surThreadPrincipal { vm.chargerSessionExistante(b) }
        vm.lignes.attendre { it.isNotEmpty() && it.all { l -> l.idSession == b } }

        val publiees = EnregistreurLiveData(vm.lignes)
        // Une écriture dans A invalide la table : un collecteur de A resté vivant republierait
        // la liste de A par-dessus celle de B. C'était le cas avant l'annulation du Job.
        ligne(a, "P2", 5.0)
        ligne(b, "P2", 7.0)
        vm.lignes.attendre { it.size == 2 && it.all { l -> l.idSession == b } }
        Thread.sleep(500)   // laisse à une éventuelle émission tardive de A le temps d'arriver
        publiees.arreter()

        assertTrue(
            "Une liste de la session A a été publiée alors que B est ouverte : ${publiees.valeurs}",
            publiees.valeurs.none { liste -> liste.any { it.idSession == a } }
        )
    }

    @Test
    fun deuxChargementsRapproches_leDernierLEmporte() {
        val a = session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00")
        val b = session(TypeOperation.INVENTAIRE, "2026-09-11T08:00:00")
        ligne(a, "P1", 1.0)
        ligne(b, "P1", 2.0)

        // Dans le même passage du thread principal : aucune lecture n'a encore pu revenir.
        surThreadPrincipal {
            vm.chargerSessionExistante(a)
            vm.chargerSessionExistante(b)
        }
        vm.lignes.attendre { it.isNotEmpty() && it.all { l -> l.idSession == b } }
        vm.sessionCourante.attendre { it?.idSession == b }
        Thread.sleep(500)

        assertEquals(b, vm.getIdSessionCourante())
        assertEquals(b, surThreadPrincipal { vm.sessionCourante.value }?.idSession)
        assertTrue(surThreadPrincipal { vm.lignes.value }!!.all { it.idSession == b })
    }

    // ---- TASK-20 : stock à côté de chaque ligne ----

    @Test
    fun stockDesLignes_luDansLaCopieLocale_inconnuSansLigneDeStock() {
        parametres.magasinCode = "22020104"
        parametres.stockMagasinCode = "22020104"
        parametres.stockArreteLe = "2026-09-25T14:20:00"
        runBlocking { db.stockDao().remplacerTout(listOf(StockEntity("P1", 12.0))) }
        val a = session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00")
        ligne(a, "P1", 1.0)
        ligne(a, "P2", 3.0)

        surThreadPrincipal { vm.chargerSessionExistante(a) }
        val stock = vm.stockLignes.attendre { it.size == 2 }

        // Libellé court sur la ligne ; la date de la copie n'est affichée qu'une fois, au-dessus.
        assertEquals("Stock 12", stock.getValue("P1"))
        assertTrue(vm.dateStockLignes.value.orEmpty(), vm.dateStockLignes.value.orEmpty().startsWith("Stock Nirgescom au 25/09"))
        // Pas de ligne de stock : inconnu, jamais 0.
        assertEquals("Stock inconnu", stock.getValue("P2"))
    }

    @Test
    fun stockDesLignes_copieDUnAutreDepot_inconnu() {
        parametres.magasinCode = "22020104"
        parametres.stockMagasinCode = "22020101"
        parametres.stockArreteLe = "2026-09-25T14:20:00"
        runBlocking { db.stockDao().remplacerTout(listOf(StockEntity("P1", 12.0))) }
        val a = session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00")
        ligne(a, "P1", 1.0)

        surThreadPrincipal { vm.chargerSessionExistante(a) }
        val stock = vm.stockLignes.attendre { it.isNotEmpty() }

        assertEquals("Stock inconnu", stock.getValue("P1"))
    }

    // ---- Revue TASK-19 : un prix non envoyable n'entre pas, une commande non envoyable ne se clôture pas ----

    private fun commande(): Long = runBlocking {
        db.sessionDao().insert(
            SessionEntity(
                typeOperation = TypeOperation.COMMANDE, dateHeureDebut = "2026-09-25T09:00:00",
                lieu = "DEPOT SUPER MARCHE PREVA", nomClient = "Mme Ngo",
                numDocument = "CMD-22020104-T2-20260925-0001"
            )
        )
    }

    @Test
    fun preCommande_prixAQuatreDecimales_ajoutRefuse() {
        val prixInvalide = article("P9").copy(prix = 1666.6667)
        runBlocking { db.articleDao().insertOrReplace(listOf(prixInvalide)) }
        val c = commande()
        surThreadPrincipal { vm.chargerSessionExistante(c) }
        vm.sessionCourante.attendre { it?.idSession == c }

        surThreadPrincipal { vm.ajouterLigne(prixInvalide, null, 1.0) }

        val message = vm.ajoutRefuse.attendre { it != null }
        assertTrue(message, message!!.contains("P9"))
        Thread.sleep(300)
        assertTrue(runBlocking { db.ligneCollecteDao().getLignesBySessionSync(c) }.isEmpty())
    }

    @Test
    fun preCommande_prixFigeNonEnvoyable_clotureRefusee_resteBrouillon() {
        val c = commande()
        runBlocking {
            db.ligneCollecteDao().insert(
                LigneCollecteEntity(
                    idSession = c, codeProduit = "P1", nomProduitSnap = "Article P1",
                    quantite = 1.0, dateSaisie = "2026-09-25T09:10:00", prixVenteSnap = 1.2345
                )
            )
        }
        surThreadPrincipal { vm.chargerSessionExistante(c) }
        vm.sessionCourante.attendre { it?.idSession == c }

        surThreadPrincipal { vm.cloturer() }

        val etat = vm.uiState.attendre { it.estFinal() }
        assertTrue(etat.toString(), etat is SaisieUiState.Erreur)
        assertEquals(StatutSession.BROUILLON, runBlocking { db.sessionDao().getById(c) }!!.statut)
    }

    // ---- #2 : creerSession et le type du brouillon ----

    @Test
    fun brouillonDUnAutreType_nEstPasRepris() {
        val entree = session(TypeOperation.ENTREE, "2026-09-10T08:00:00")

        surThreadPrincipal { vm.creerSession(TypeOperation.INVENTAIRE, "comptage rayon A") }
        val etat = vm.uiState.attendre { it.estFinal() }

        assertEquals(
            SaisieUiState.BrouillonAutreType(
                idSession = entree,
                typeBrouillon = TypeOperation.ENTREE,
                typeDemande = TypeOperation.INVENTAIRE
            ),
            etat
        )
        // Ni reprise ni création : c'est à l'utilisateur de choisir.
        assertEquals(1, runBlocking { db.sessionDao().count() })
        assertEquals(-1L, vm.getIdSessionCourante())
        assertNull(surThreadPrincipal { vm.sessionCourante.value })
    }

    @Test
    fun brouillonDuMemeType_estRepris_memeMasqueParUnAutreTypePlusRecent() {
        val inventaire = session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00")
        session(TypeOperation.ENTREE, "2026-09-20T08:00:00")   // plus récent, autre type

        surThreadPrincipal { vm.creerSession(TypeOperation.INVENTAIRE, null) }
        val etat = vm.uiState.attendre { it.estFinal() }

        assertEquals(SaisieUiState.SessionCreee(inventaire), etat)
        assertEquals(2, runBlocking { db.sessionDao().count() })
        assertEquals(inventaire, vm.getIdSessionCourante())
    }

    @Test
    fun aucunBrouillon_creeUneSessionDuTypeDemande() {
        // Une session close du même type ne compte pas comme brouillon.
        session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00", StatutSession.CLOTUREE)

        surThreadPrincipal { vm.creerSession(TypeOperation.INVENTAIRE, "obs") }
        val etat = vm.uiState.attendre { it.estFinal() }

        assertTrue("État inattendu : $etat", etat is SaisieUiState.SessionCreee)
        val creee = runBlocking { db.sessionDao().getById((etat as SaisieUiState.SessionCreee).idSession) }
        assertNotNull(creee)
        assertEquals(TypeOperation.INVENTAIRE, creee!!.typeOperation)
        assertEquals(StatutSession.BROUILLON, creee.statut)
        assertEquals("obs", creee.observations)
        assertNotNull("L'UUID est posé à la création", creee.uuidSession)
        assertEquals(2, runBlocking { db.sessionDao().count() })
    }

    @Test
    fun reprendreBrouillon_ouvreLeBrouillonChoisiParLUtilisateur() {
        val entree = session(TypeOperation.ENTREE, "2026-09-10T08:00:00")
        surThreadPrincipal { vm.creerSession(TypeOperation.INVENTAIRE, null) }
        vm.uiState.attendre { it is SaisieUiState.BrouillonAutreType }

        surThreadPrincipal { vm.reprendreBrouillon(entree) }
        val etat = vm.uiState.attendre { it is SaisieUiState.SessionCreee }

        assertEquals(SaisieUiState.SessionCreee(entree), etat)
        assertEquals(
            TypeOperation.ENTREE,
            vm.sessionCourante.attendre { it != null }!!.typeOperation
        )
        assertEquals(1, runBlocking { db.sessionDao().count() })
    }

    // ---- TASK-19 : une pré-commande en cours ne se reprend pas en silence ----

    @Test
    fun preCommandeEnCours_nEstPasRepriseEnSilence() {
        val enCours = runBlocking {
            db.sessionDao().insert(
                SessionEntity(
                    typeOperation = TypeOperation.COMMANDE,
                    dateHeureDebut = "2026-09-10T08:00:00",
                    nomClient = "Mme Ngo Bakang",
                    numDocument = "CMD-22020104-T2-20260910-0001"
                )
            )
        }

        // Un autre client : reprendre la commande de Mme Ngo Bakang mêlerait les deux.
        surThreadPrincipal { vm.creerSession(TypeOperation.COMMANDE, null, "M. Atangana") }
        val etat = vm.uiState.attendre { it.estFinal() }

        assertEquals(
            SaisieUiState.BrouillonCommandeEnCours(
                idSession = enCours,
                nomClient = "Mme Ngo Bakang",
                numDocument = "CMD-22020104-T2-20260910-0001"
            ),
            etat
        )
        assertEquals(1, runBlocking { db.sessionDao().count() })
        assertEquals(-1L, vm.getIdSessionCourante())
    }

    @Test
    fun preCommandeSansClient_estRefusee() {
        surThreadPrincipal { vm.creerSession(TypeOperation.COMMANDE, null, "   ") }
        val etat = vm.uiState.attendre { it.estFinal() }

        assertTrue("État inattendu : $etat", etat is SaisieUiState.Erreur)
        assertTrue((etat as SaisieUiState.Erreur).message, etat.message.contains("client"))
        assertEquals(0, runBlocking { db.sessionDao().count() })
    }

    // ---- TASK-31 : abandon d'un brouillon ----

    @Test
    fun abandonner_marqueAbandonnee_gardeLesLignes_etNEstPlusRepris() {
        val id = session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00")
        ligne(id, "P1", 3.0)
        surThreadPrincipal { vm.chargerSessionExistante(id) }
        vm.sessionCourante.attendre { it?.idSession == id }

        surThreadPrincipal { vm.abandonner() }
        assertEquals(SaisieUiState.SessionAbandonnee, vm.uiState.attendre { it.estFinal() })

        val abandonnee = runBlocking { db.sessionDao().getById(id) }!!
        assertEquals(StatutSession.ABANDONNEE, abandonnee.statut)
        assertNotNull("Date de l'abandon", abandonnee.dateHeureCloture)
        assertEquals("Les lignes restent comme trace", 1, runBlocking { db.ligneCollecteDao().countBySession(id) })
        // Le ViewModel l'a oubliée.
        assertEquals(-1L, vm.getIdSessionCourante())
        assertNull(surThreadPrincipal { vm.sessionCourante.value })

        // Une nouvelle session du même type ne la reprend pas : elle en crée une autre.
        surThreadPrincipal { vm.resetState() }
        surThreadPrincipal { vm.creerSession(TypeOperation.INVENTAIRE, null) }
        val etat = vm.uiState.attendre { it.estFinal() }
        assertTrue("État inattendu : $etat", etat is SaisieUiState.SessionCreee)
        assertTrue(id != (etat as SaisieUiState.SessionCreee).idSession)
        assertEquals(2, runBlocking { db.sessionDao().count() })
    }

    @Test
    fun abandonner_uneSessionCloturee_estRefuse_etNeChangeRien() {
        val id = session(TypeOperation.INVENTAIRE, "2026-09-10T08:00:00", StatutSession.CLOTUREE)
        surThreadPrincipal { vm.chargerSessionExistante(id) }
        vm.sessionCourante.attendre { it?.idSession == id }

        surThreadPrincipal { vm.abandonner() }
        val etat = vm.uiState.attendre { it.estFinal() }
        assertTrue("État inattendu : $etat", etat is SaisieUiState.AbandonImpossible)
        assertEquals(StatutSession.CLOTUREE, runBlocking { db.sessionDao().getById(id) }!!.statut)
    }

    // ---- Outils ----

    private fun SaisieUiState.estFinal() =
        this !is SaisieUiState.Idle && this !is SaisieUiState.Loading

    private fun article(code: String) = ArticleEntity(
        codeProduit = code,
        nomProduit = "Article $code",
        dateImport = "2026-09-01T00:00:00"
    )

    private fun session(
        type: String,
        debut: String,
        statut: String = StatutSession.BROUILLON
    ): Long = runBlocking {
        db.sessionDao().insert(
            SessionEntity(typeOperation = type, dateHeureDebut = debut, statut = statut)
        )
    }

    private fun ligne(idSession: Long, codeProduit: String, quantite: Double): Long = runBlocking {
        db.ligneCollecteDao().insert(
            LigneCollecteEntity(
                idSession = idSession,
                codeProduit = codeProduit,
                nomProduitSnap = "Article $codeProduit",
                quantite = quantite,
                dateSaisie = "2026-09-10T08:00:00"
            )
        )
    }
}
