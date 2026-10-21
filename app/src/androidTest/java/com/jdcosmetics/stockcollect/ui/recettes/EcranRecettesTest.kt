package com.jdcosmetics.stockcollect.ui.recettes

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jdcosmetics.stockcollect.data.prefs.Apparence
import com.jdcosmetics.stockcollect.domain.service.CaisseRecettes
import com.jdcosmetics.stockcollect.domain.service.DureeMaxRecettes
import com.jdcosmetics.stockcollect.domain.service.FiltresRecettes
import com.jdcosmetics.stockcollect.domain.service.Montants
import com.jdcosmetics.stockcollect.domain.service.PeriodeRapide
import com.jdcosmetics.stockcollect.domain.service.PeriodeRecettes
import com.jdcosmetics.stockcollect.domain.service.RecetteCaisse
import com.jdcosmetics.stockcollect.domain.service.RecettesConsultees
import com.jdcosmetics.stockcollect.domain.service.RecettesEnLigne
import com.jdcosmetics.stockcollect.domain.service.ResultatRecettes
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import com.jdcosmetics.stockcollect.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Écran Recettes (TASK-26, filtres TASK-27), rendu sans ViewModel ni réseau à partir d'un
 * [EtatRecettes] : les états (chargement, vide, erreur, non configuré), les totaux, le sélecteur
 * de période (flèches, feuille, dates précises) et la liste déroulante des caisses (recherche,
 * récentes, cent caisses).
 */
@RunWith(AndroidJUnit4::class)
class EcranRecettesTest {

    @get:Rule
    val regle = createComposeRule()

    private val aujourdhui = LocalDate.of(2026, 10, 21)
    private val initial = EtatRecettes.initial(configure = true, aujourdhui = aujourdhui)
    private val demo = ResultatRecettes.Succes(recettesDemo(aujourdhui))

    private companion object {
        const val AUJOURDHUI = "Aujourd'hui · mercredi 21 octobre"
        const val HIER = "Hier · mardi 20 octobre"
    }

    /** Largeur de téléphone : filtres sous le bandeau, totaux et journées dans la liste. */
    private fun afficher(
        etat: EtatRecettes,
        onConnexion: () -> Unit = {},
        onActualiser: () -> Unit = {},
        onCaisse: (CaisseRecettes?) -> Unit = {},
    ) {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                Box(Modifier.width(400.dp)) {
                    ContenuRecettes(
                        etat = etat,
                        onRetour = {}, onConnexion = onConnexion,
                        onPeriodeRapide = {}, onPeriode = { _, _ -> }, onCaisse = onCaisse,
                        onActualiser = onActualiser,
                        windowInsetsBandeau = WindowInsets(0),
                    )
                }
            }
        }
    }

    /** L'écran avec un état que les rappels font évoluer comme le ferait le ViewModel. */
    private fun afficherInteractif(
        depart: EtatRecettes,
        raccourcis: MutableList<PeriodeRapide> = mutableListOf(),
        caissesChoisies: MutableList<CaisseRecettes?> = mutableListOf(),
    ) {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                var etat by remember { mutableStateOf(depart) }
                Box(Modifier.width(400.dp)) {
                    ContenuRecettes(
                        etat = etat,
                        onRetour = {}, onConnexion = {},
                        onPeriodeRapide = { rapide ->
                            raccourcis += rapide
                            etat = etat.copy(periode = rapide.periode(aujourdhui), unite = rapide.unite, enCours = true)
                        },
                        onPeriode = { du, au ->
                            val periode = PeriodeRecettes(du, au)
                            etat = etat.copy(periode = periode, unite = FiltresRecettes.uniteDe(periode, aujourdhui))
                        },
                        onDecaler = { sens ->
                            FiltresRecettes.decaler(etat.periode, etat.unite, sens, aujourdhui)?.let {
                                etat = etat.copy(periode = it, enCours = true)
                            }
                        },
                        onCaisse = { caisse ->
                            caissesChoisies += caisse
                            etat = etat.copy(
                                caisse = caisse,
                                caissesRecentes = caisse?.let { FiltresRecettes.ajouterRecente(etat.caissesRecentes, it) }
                                    ?: etat.caissesRecentes,
                            )
                        },
                        onActualiser = {},
                        windowInsetsBandeau = WindowInsets(0),
                    )
                }
            }
        }
    }

    // ---- États ----------------------------------------------------------------------------

    @Test
    fun chargement_sans_resultat() {
        afficher(initial.copy(enCours = true))
        regle.onNodeWithTag(TagsRecettes.CHARGEMENT).assertIsDisplayed()
        regle.onNodeWithText("du 15/10 au 21/10 · toutes les caisses").assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.CHIFFRE_TOTAL).assertDoesNotExist()
    }

    @Test
    fun non_configure_mene_a_la_connexion() {
        var connexions = 0
        afficher(initial.copy(configure = false), onConnexion = { connexions++ })
        regle.onNodeWithTag(TagsRecettes.NON_CONFIGURE).assertIsDisplayed()
        regle.onNodeWithText("Régler la connexion").performClick()
        assertEquals(1, connexions)
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).assertDoesNotExist()
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).assertDoesNotExist()
    }

    @Test
    fun periode_vide_le_dit() {
        afficher(initial.copy(resultat = ResultatRecettes.Succes(RecettesConsultees(initial.periode, emptyList()))))
        regle.onNodeWithTag(TagsRecettes.VIDE).assertIsDisplayed()
        regle.onNodeWithText(RecettesEnLigne.MESSAGE_VIDE).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.TOTAUX).assertDoesNotExist()
    }

    @Test
    fun erreur_reessayable_propose_reessayer() {
        var essais = 0
        afficher(
            initial.copy(resultat = ResultatRecettes.Echec("Serveur injoignable", "Vérifiez le WiFi.", reessayable = true)),
            onActualiser = { essais++ },
        )
        regle.onNodeWithText("Serveur injoignable").assertIsDisplayed()
        regle.onNodeWithText("Réessayer").performClick()
        assertEquals(1, essais)
    }

    @Test
    fun erreur_serveur_ne_propose_pas_de_reessayer() {
        afficher(
            initial.copy(
                resultat = ResultatRecettes.Echec("Serveur mal configuré", "Prévenez le service informatique.", reessayable = false),
            ),
        )
        regle.onNodeWithText("Serveur mal configuré").assertIsDisplayed()
        regle.onNodeWithText("Réessayer").assertDoesNotExist()
    }

    @Test
    fun periode_refusee_est_expliquee() {
        afficher(initial.copy(resultat = demo, refusPeriode = "Période trop longue : au plus 3 mois (93 jours demandés) — modifiable dans Réglages › Recettes."))
        regle.onNodeWithText("Période refusée").assertIsDisplayed()
        regle.onNodeWithText("Période trop longue : au plus 3 mois (93 jours demandés) — modifiable dans Réglages › Recettes.").assertIsDisplayed()
    }

    // ---- Période --------------------------------------------------------------------------

    @Test
    fun les_fleches_decalent_la_periode() {
        afficherInteractif(initial.copy(resultat = demo))
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).assert(hasContentDescription("15 – 21 oct.", substring = true))
        // La période finit aujourd'hui : rien après.
        regle.onNodeWithTag(TagsRecettes.PERIODE_SUIVANTE).assertIsNotEnabled()

        regle.onNodeWithTag(TagsRecettes.PERIODE_PRECEDENTE).performClick()
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).assert(hasContentDescription("8 – 14 oct.", substring = true))
        regle.onNodeWithText("du 08/10 au 14/10 · toutes les caisses").assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.PERIODE_SUIVANTE).assertIsEnabled().performClick()
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).assert(hasContentDescription("15 – 21 oct.", substring = true))
        regle.onNodeWithTag(TagsRecettes.PERIODE_SUIVANTE).assertIsNotEnabled()
    }

    @Test
    fun la_feuille_propose_les_raccourcis() {
        val raccourcis = mutableListOf<PeriodeRapide>()
        afficherInteractif(initial.copy(resultat = demo), raccourcis = raccourcis)
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).performClick()
        regle.onNodeWithTag(TagsRecettes.FEUILLE_PERIODE).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.raccourci(PeriodeRapide.SEPT_JOURS)).assertIsSelected()
        regle.onNodeWithTag(TagsRecettes.CHAMP_DU).assert(hasContentDescription("Du : 15/10/2026"))
        regle.onNodeWithTag(TagsRecettes.CHAMP_AU).assert(hasContentDescription("Au : 21/10/2026"))

        regle.onNodeWithTag(TagsRecettes.raccourci(PeriodeRapide.MOIS_DERNIER)).performClick()
        regle.waitForIdle()
        assertEquals(listOf(PeriodeRapide.MOIS_DERNIER), raccourcis)
        regle.onNodeWithTag(TagsRecettes.FEUILLE_PERIODE).assertDoesNotExist()
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).assert(hasContentDescription("Septembre", substring = true))
        regle.onNodeWithText("du 01/09 au 30/09 · toutes les caisses").assertIsDisplayed()
        // Un mois : la flèche suivante mène au mois en cours, arrêté aujourd'hui.
        regle.onNodeWithTag(TagsRecettes.PERIODE_SUIVANTE).performClick()
        regle.onNodeWithText("du 01/10 au 21/10 · toutes les caisses").assertIsDisplayed()
    }

    @Test
    fun dates_precises_au_avant_du_refusees() {
        var applique = 0
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                DatesPrecises(
                    du = LocalDate.of(2026, 10, 12), au = LocalDate.of(2026, 10, 10), aujourdhui = aujourdhui,
                    dureeMax = DureeMaxRecettes.SANS_LIMITE,
                    onDu = {}, onAu = {}, onAppliquer = { applique++ },
                )
            }
        }
        regle.onNodeWithTag(TagsRecettes.ERREUR_DATES).assertIsDisplayed()
            .assert(hasText("précède", substring = true))
        regle.onNodeWithTag(TagsRecettes.APPLIQUER).assertIsNotEnabled()
        assertEquals(0, applique)
    }

    @Test
    fun dates_precises_trop_longues_puis_valides() {
        var applique = 0
        var au by mutableStateOf(aujourdhui)
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                DatesPrecises(
                    du = aujourdhui.minusDays(92), au = au, aujourdhui = aujourdhui,
                    dureeMax = DureeMaxRecettes.TROIS_MOIS,
                    onDu = {}, onAu = { au = it }, onAppliquer = { applique++ },
                )
            }
        }
        regle.onNodeWithTag(TagsRecettes.ERREUR_DATES)
            .assert(hasText("au plus 3 mois", substring = true))
            .assert(hasText("Réglages › Recettes", substring = true))
        regle.onNodeWithTag(TagsRecettes.APPLIQUER).assertIsNotEnabled()

        // Ce que ferait le calendrier « Au » : une date un jour plus tôt, 92 jours tout juste.
        au = aujourdhui.minusDays(1)
        regle.onNodeWithTag(TagsRecettes.ERREUR_DATES).assertDoesNotExist()
        regle.onNodeWithTag(TagsRecettes.APPLIQUER).assertIsEnabled().performClick()
        assertEquals(1, applique)
    }

    @Test
    fun dates_precises_sans_limite_acceptent_plusieurs_annees() {
        regle.setContent {
            StockCollectTheme(apparence = Apparence.PAR_DEFAUT, sombre = false) {
                DatesPrecises(
                    du = LocalDate.of(2023, 1, 1), au = aujourdhui, aujourdhui = aujourdhui,
                    dureeMax = DureeMaxRecettes.SANS_LIMITE,
                    onDu = {}, onAu = {}, onAppliquer = {},
                )
            }
        }
        regle.onNodeWithTag(TagsRecettes.ERREUR_DATES).assertDoesNotExist()
        regle.onNodeWithTag(TagsRecettes.APPLIQUER).assertIsEnabled()
    }

    @Test
    fun raccourcis_annuels_desactives_par_la_limite() {
        val raccourcis = mutableListOf<PeriodeRapide>()
        afficherInteractif(initial.copy(resultat = demo, dureeMax = DureeMaxRecettes.TROIS_MOIS), raccourcis = raccourcis)
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).performClick()
        val annee = TagsRecettes.raccourci(PeriodeRapide.ANNEE_DERNIERE)
        regle.onNodeWithTag(annee).performScrollTo()
        regle.onNodeWithTag(annee).assertIsNotEnabled()
            .assert(hasText("limite réglée : 3 mois", substring = true))
        regle.onNodeWithTag(TagsRecettes.raccourci(PeriodeRapide.CETTE_ANNEE)).assertIsNotEnabled()
        regle.onNodeWithTag(TagsRecettes.raccourci(PeriodeRapide.MOIS_DERNIER)).assertIsEnabled()
        regle.onNodeWithTag(annee).performClick()
        regle.waitForIdle()
        assertEquals(emptyList<PeriodeRapide>(), raccourcis)
    }

    @Test
    fun annee_derniere_sans_limite_puis_fleche_annuelle() {
        afficherInteractif(initial.copy(resultat = demo))
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).performClick()
        val annee = TagsRecettes.raccourci(PeriodeRapide.ANNEE_DERNIERE)
        regle.onNodeWithTag(annee).performScrollTo()
        regle.onNodeWithTag(annee).assertIsEnabled().assert(hasText("2025", substring = true)).performClick()
        regle.waitForIdle()
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).assert(hasContentDescription("2025", substring = true))
        // La flèche « › » mène à l'année en cours, arrêtée aujourd'hui.
        regle.onNodeWithTag(TagsRecettes.PERIODE_SUIVANTE).performClick()
        regle.onNodeWithTag(TagsRecettes.PERIODE_LIBELLE).assert(hasContentDescription("2026", substring = true))
        regle.onNodeWithTag(TagsRecettes.PERIODE_SUIVANTE).assertIsNotEnabled()
    }

    @Test
    fun periode_hors_limite_fleches_inactives_et_expliquee() {
        val anneeDerniere = PeriodeRapide.ANNEE_DERNIERE
        afficher(
            initial.copy(
                resultat = demo,
                periode = anneeDerniere.periode(aujourdhui),
                unite = anneeDerniere.unite,
                dureeMax = DureeMaxRecettes.SIX_MOIS,
            ),
        )
        regle.onNodeWithTag(TagsRecettes.HORS_LIMITE).assertIsDisplayed()
            .assert(hasText("6 mois", substring = true))
        regle.onNodeWithTag(TagsRecettes.PERIODE_PRECEDENTE).assertIsNotEnabled()
        regle.onNodeWithTag(TagsRecettes.PERIODE_SUIVANTE).assertIsNotEnabled()
    }

    // ---- Caisse ---------------------------------------------------------------------------

    @Test
    fun totaux_journees_et_filtre_par_caisse() {
        val choisies = mutableListOf<CaisseRecettes?>()
        afficherInteractif(initial.copy(resultat = demo), caissesChoisies = choisies)
        val toutes = demo.recettes.selection(null).totaux.total
        regle.onNodeWithTag(TagsRecettes.CHIFFRE_TOTAL).assert(hasText(FormatUtils.formatMontant(toutes)))
        regle.onNodeWithTag(TagsRecettes.TOTAUX).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).assert(hasText("Toutes les caisses"))
        // La liste est paresseuse : on y fait défiler jusqu'à la journée cherchée.
        regle.onNodeWithTag(TagsRecettes.LISTE).performScrollToNode(hasText(AUJOURDHUI, substring = true))

        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performClick()
        regle.onNodeWithTag(TagsRecettes.CAISSE_TOUTES).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.caisse("DEMOC2")).performClick()
        assertEquals("DEMOC2", choisies.single()?.code)
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).assert(hasText("CAISSE DEMO GARE (DEMOC2)"))
        regle.onNodeWithText("du 15/10 au 21/10 · CAISSE DEMO GARE").assertIsDisplayed()
        val gare = demo.recettes.selection("DEMOC2").totaux.total
        regle.onNodeWithTag(TagsRecettes.CHIFFRE_TOTAL).assert(hasText(FormatUtils.formatMontant(gare)))
        // La caisse de la gare n'a encaissé qu'hier.
        regle.onNodeWithTag(TagsRecettes.LISTE).performScrollToNode(hasText(HIER, substring = true))
        regle.onNodeWithText(AUJOURDHUI, substring = true).assertDoesNotExist()

        // Rouvert, le menu la range désormais dans les récentes.
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performClick()
        regle.onNodeWithTag(TagsRecettes.TITRE_RECENTES).assertExists()
        regle.onNodeWithTag(TagsRecettes.recente("DEMOC2")).assertExists()
        regle.onNodeWithTag(TagsRecettes.CAISSE_TOUTES).performClick()
        regle.onNodeWithText("du 15/10 au 21/10 · toutes les caisses").assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).assert(hasText("Toutes les caisses"))
    }

    @Test
    fun cent_caisses_se_cherchent_par_nom_ou_code() {
        val lignes = (1..100).map { i ->
            val montant = i * 1000.0
            RecetteCaisse(
                "C%03d".format(i), "CAISSE N$i ÉTAGE", aujourdhui, aujourdhui.toString(),
                Montants(montant, 0.0, 0.0, 0.0, montant),
            )
        }
        val choisies = mutableListOf<CaisseRecettes?>()
        afficherInteractif(
            initial.copy(resultat = ResultatRecettes.Succes(RecettesConsultees(initial.periode, lignes))),
            caissesChoisies = choisies,
        )
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performClick()
        // Les plus grosses recettes d'abord.
        regle.onNodeWithTag(TagsRecettes.caisse("C100")).assertIsDisplayed()

        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performTextInput("c042")
        regle.onNodeWithTag(TagsRecettes.caisse("C042")).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.caisse("C100")).assertDoesNotExist()
        regle.onNodeWithTag(TagsRecettes.CAISSE_TOUTES).assertDoesNotExist()
        regle.onNodeWithTag(TagsRecettes.caisse("C042")).performClick()
        assertEquals("C042", choisies.single()?.code)
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).assert(hasText("CAISSE N42 ÉTAGE (C042)"))

        // Par le nom, sans accent ni majuscule.
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performClick()
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performTextInput("n7 etage")
        regle.onNodeWithTag(TagsRecettes.caisse("C007")).assertIsDisplayed()

        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performTextInput("zzz")
        regle.onNodeWithTag(TagsRecettes.AUCUNE_CAISSE).assertIsDisplayed()
            .assert(hasText("Aucune caisse ne correspond"))
    }

    @Test
    fun caisses_recentes_meme_sans_recette_sur_la_periode() {
        val fermee = CaisseRecettes("C9", "CAISSE FERMEE")
        val choisies = mutableListOf<CaisseRecettes?>()
        afficher(
            initial.copy(resultat = demo, caissesRecentes = listOf(fermee, CaisseRecettes("DEMOC1", "CAISSE DEMO CENTRE"))),
            onCaisse = { choisies += it },
        )
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performClick()
        regle.onNodeWithTag(TagsRecettes.TITRE_RECENTES).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.recente("DEMOC1")).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.recente("C9")).assert(hasText("Aucune recette", substring = true))
        regle.onNodeWithTag(TagsRecettes.recente("C9")).performClick()
        assertEquals(listOf<CaisseRecettes?>(fermee), choisies)
    }

    @Test
    fun sans_recentes_pas_de_titre() {
        afficher(initial.copy(resultat = demo))
        regle.onNodeWithTag(TagsRecettes.CHAMP_CAISSE).performClick()
        regle.onNodeWithTag(TagsRecettes.CAISSE_TOUTES).assertIsDisplayed()
        regle.onNodeWithTag(TagsRecettes.TITRE_RECENTES).assertDoesNotExist()
        regle.onNodeWithTag(TagsRecettes.caisse("DEMOC1")).assertIsDisplayed()
    }
}
