package com.jdcosmetics.stockcollect.domain.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Filtres de l'écran Recettes (TASK-27) : période, libellés, caisses. */
class FiltresRecettesTest {

    /** Un mercredi. */
    private val aujourdhui = LocalDate.of(2026, 10, 21)

    private fun d(a: Int, m: Int, j: Int) = LocalDate.of(a, m, j)
    private fun p(du: LocalDate, au: LocalDate) = PeriodeRecettes(du, au)
    private fun oct(j: Int) = d(2026, 10, j)

    // ---- Raccourcis -------------------------------------------------------------------------

    @Test
    fun `raccourcis de la feuille`() {
        assertEquals(p(oct(20), oct(20)), PeriodeRapide.HIER.periode(aujourdhui))
        assertEquals(p(oct(19), oct(21)), PeriodeRapide.CETTE_SEMAINE.periode(aujourdhui))
        assertEquals(p(d(2026, 9, 1), d(2026, 9, 30)), PeriodeRapide.MOIS_DERNIER.periode(aujourdhui))
        assertEquals(p(oct(1), oct(21)), PeriodeRapide.CE_MOIS.periode(aujourdhui))
        assertEquals(p(d(2026, 1, 1), oct(21)), PeriodeRapide.CETTE_ANNEE.periode(aujourdhui))
        assertEquals(p(d(2025, 1, 1), d(2025, 12, 31)), PeriodeRapide.ANNEE_DERNIERE.periode(aujourdhui))
        assertEquals(9, PeriodeRapide.entries.size)
    }

    @Test
    fun `raccourcis annuels, 1er janvier, 31 decembre et annees bissextiles`() {
        // Le 1er janvier, « Cette année » c'est aujourd'hui seulement.
        assertEquals(p(d(2026, 1, 1), d(2026, 1, 1)), PeriodeRapide.CETTE_ANNEE.periode(d(2026, 1, 1)))
        assertEquals(p(d(2025, 1, 1), d(2025, 12, 31)), PeriodeRapide.ANNEE_DERNIERE.periode(d(2026, 1, 1)))
        // Le 31 décembre, toute l'année.
        assertEquals(p(d(2026, 1, 1), d(2026, 12, 31)), PeriodeRapide.CETTE_ANNEE.periode(d(2026, 12, 31)))
        // Un 29 février : l'année dernière n'en a pas.
        assertEquals(p(d(2023, 1, 1), d(2023, 12, 31)), PeriodeRapide.ANNEE_DERNIERE.periode(d(2024, 2, 29)))
        assertEquals(366L, PeriodeRapide.ANNEE_DERNIERE.periode(d(2025, 6, 1)).nbJours)
        assertEquals(365L, PeriodeRapide.ANNEE_DERNIERE.periode(d(2026, 6, 1)).nbJours)
    }

    @Test
    fun `raccourcis interdits par la duree reglee`() {
        val annuels = setOf(PeriodeRapide.CETTE_ANNEE, PeriodeRapide.ANNEE_DERNIERE)
        PeriodeRapide.entries.forEach { r ->
            assertNull("$r", FiltresRecettes.refusRaccourci(r, aujourdhui, DureeMaxRecettes.SANS_LIMITE))
            assertNull("$r", FiltresRecettes.refusRaccourci(r, aujourdhui, DureeMaxRecettes.UN_AN))
            // La plus courte des limites laisse passer tout ce qui n'est pas annuel.
            if (r !in annuels) assertNull("$r", FiltresRecettes.refusRaccourci(r, aujourdhui, DureeMaxRecettes.UN_MOIS))
        }
        assertEquals(
            "limite réglée : 3 mois",
            FiltresRecettes.refusRaccourci(PeriodeRapide.ANNEE_DERNIERE, aujourdhui, DureeMaxRecettes.TROIS_MOIS),
        )
        assertEquals(
            "limite réglée : 6 mois",
            FiltresRecettes.refusRaccourci(PeriodeRapide.CETTE_ANNEE, aujourdhui, DureeMaxRecettes.SIX_MOIS),
        )
        // Début d'année : « Cette année » tient encore dans 1 mois.
        assertNull(FiltresRecettes.refusRaccourci(PeriodeRapide.CETTE_ANNEE, d(2026, 1, 20), DureeMaxRecettes.UN_MOIS))
        // Une année bissextile entière tient dans « 1 an ».
        assertNull(FiltresRecettes.refusRaccourci(PeriodeRapide.ANNEE_DERNIERE, d(2025, 3, 1), DureeMaxRecettes.UN_AN))
    }

    @Test
    fun `duree maximale lue depuis sa cle, sans limite par defaut`() {
        assertEquals(DureeMaxRecettes.SANS_LIMITE, DureeMaxRecettes.depuisCle(null))
        assertEquals(DureeMaxRecettes.SANS_LIMITE, DureeMaxRecettes.depuisCle(""))
        assertEquals(DureeMaxRecettes.SANS_LIMITE, DureeMaxRecettes.depuisCle("DEUX_ANS"))
        assertEquals(DureeMaxRecettes.TROIS_MOIS, DureeMaxRecettes.depuisCle("TROIS_MOIS"))
        DureeMaxRecettes.entries.forEach { assertEquals(it, DureeMaxRecettes.depuisCle(it.name)) }
        assertEquals(
            listOf("Sans limite", "1 mois", "3 mois", "6 mois", "1 an"),
            DureeMaxRecettes.entries.map { it.libelle },
        )
    }

    @Test
    fun `chaque limite couvre ce que son libelle promet`() {
        // 1 mois : le plus long des mois civils.
        assertFalse(DureeMaxRecettes.UN_MOIS.depassePar(p(d(2026, 1, 1), d(2026, 1, 31))))
        assertTrue(DureeMaxRecettes.UN_MOIS.depassePar(p(d(2026, 1, 1), d(2026, 2, 1))))
        // 3 mois : juillet à septembre (92 jours).
        assertFalse(DureeMaxRecettes.TROIS_MOIS.depassePar(p(d(2026, 7, 1), d(2026, 9, 30))))
        // 6 mois : juillet à décembre (184 jours).
        assertFalse(DureeMaxRecettes.SIX_MOIS.depassePar(p(d(2026, 7, 1), d(2026, 12, 31))))
        assertTrue(DureeMaxRecettes.SIX_MOIS.depassePar(p(d(2026, 6, 30), d(2026, 12, 31))))
        // 1 an : une année bissextile entière, pas un jour de plus.
        assertFalse(DureeMaxRecettes.UN_AN.depassePar(p(d(2024, 1, 1), d(2024, 12, 31))))
        assertTrue(DureeMaxRecettes.UN_AN.depassePar(p(d(2024, 1, 1), d(2025, 1, 1))))
        assertFalse(DureeMaxRecettes.SANS_LIMITE.depassePar(p(FiltresRecettes.DATE_MIN, aujourdhui)))
    }

    @Test
    fun `la semaine commence le lundi`() {
        // Un lundi : la semaine, c'est aujourd'hui seulement.
        assertEquals(p(oct(19), oct(19)), PeriodeRapide.CETTE_SEMAINE.periode(oct(19)))
        // Un dimanche : du lundi précédent au dimanche.
        assertEquals(p(oct(19), oct(25)), PeriodeRapide.CETTE_SEMAINE.periode(oct(25)))
        // À cheval sur deux mois.
        assertEquals(p(d(2026, 9, 28), oct(2)), PeriodeRapide.CETTE_SEMAINE.periode(oct(2)))
    }

    @Test
    fun `mois dernier, fins de mois et annees bissextiles`() {
        assertEquals(p(d(2025, 12, 1), d(2025, 12, 31)), PeriodeRapide.MOIS_DERNIER.periode(d(2026, 1, 15)))
        assertEquals(p(d(2024, 2, 1), d(2024, 2, 29)), PeriodeRapide.MOIS_DERNIER.periode(d(2024, 3, 31)))
        assertEquals(p(d(2025, 2, 1), d(2025, 2, 28)), PeriodeRapide.MOIS_DERNIER.periode(d(2025, 3, 31)))
        assertEquals(p(d(2000, 2, 1), d(2000, 2, 29)), PeriodeRapide.MOIS_DERNIER.periode(d(2000, 3, 1)))
        assertEquals(p(d(2100, 2, 1), d(2100, 2, 28)), PeriodeRapide.MOIS_DERNIER.periode(d(2100, 3, 1)))
    }

    @Test
    fun `aucun raccourci n'est refuse ni ne contient de jour futur`() {
        listOf(aujourdhui, d(2024, 2, 29), d(2026, 1, 1), d(2026, 12, 31), oct(19)).forEach { jour ->
            PeriodeRapide.entries.forEach { r ->
                val periode = r.periode(jour)
                assertNull("$r $jour", RecettesEnLigne.validerPeriode(periode, DureeMaxRecettes.SANS_LIMITE))
                assertFalse("$r $jour", periode.au.isAfter(jour))
            }
        }
    }

    @Test
    fun `raccourci reconnu par sa periode et son unite`() {
        assertEquals(
            PeriodeRapide.SEPT_JOURS,
            FiltresRecettes.raccourci(p(oct(15), oct(21)), UnitePeriode.JOURS, aujourdhui),
        )
        assertEquals(
            PeriodeRapide.MOIS_DERNIER,
            FiltresRecettes.raccourci(p(d(2026, 9, 1), d(2026, 9, 30)), UnitePeriode.MOIS, aujourdhui),
        )
        assertNull(FiltresRecettes.raccourci(p(oct(8), oct(14)), UnitePeriode.JOURS, aujourdhui))
        // Même dates, autre unité : pas le même raccourci.
        assertNull(FiltresRecettes.raccourci(p(oct(15), oct(21)), UnitePeriode.MOIS, aujourdhui))
    }

    @Test
    fun `unite d'une periode choisie par ses dates`() {
        assertEquals(UnitePeriode.MOIS, FiltresRecettes.uniteDe(p(d(2026, 8, 1), d(2026, 8, 31)), aujourdhui))
        assertEquals(UnitePeriode.MOIS, FiltresRecettes.uniteDe(p(oct(1), oct(21)), aujourdhui))
        assertEquals(UnitePeriode.SEMAINE, FiltresRecettes.uniteDe(p(oct(19), oct(21)), aujourdhui))
        assertEquals(UnitePeriode.JOURS, FiltresRecettes.uniteDe(p(oct(3), oct(12)), aujourdhui))
        assertEquals(UnitePeriode.JOURS, FiltresRecettes.uniteDe(p(oct(15), oct(21)), aujourdhui))
        // Une année entière, l'année en cours jusqu'à aujourd'hui.
        assertEquals(UnitePeriode.ANNEE, FiltresRecettes.uniteDe(p(d(2023, 1, 1), d(2023, 12, 31)), aujourdhui))
        assertEquals(UnitePeriode.ANNEE, FiltresRecettes.uniteDe(p(d(2026, 1, 1), oct(21)), aujourdhui))
        assertEquals(
            PeriodeRapide.ANNEE_DERNIERE,
            FiltresRecettes.raccourci(p(d(2025, 1, 1), d(2025, 12, 31)), UnitePeriode.ANNEE, aujourdhui),
        )
    }

    // ---- Flèches ----------------------------------------------------------------------------

    private fun decaler(periode: PeriodeRecettes, unite: UnitePeriode, sens: Int, jour: LocalDate = aujourdhui) =
        FiltresRecettes.decaler(periode, unite, sens, jour)

    @Test
    fun `un jour decale d'un jour`() {
        val auj = p(aujourdhui, aujourdhui)
        assertEquals(p(oct(20), oct(20)), decaler(auj, UnitePeriode.JOURS, -1))
        assertNull(decaler(auj, UnitePeriode.JOURS, 1))
        assertEquals(auj, decaler(p(oct(20), oct(20)), UnitePeriode.JOURS, 1))
    }

    @Test
    fun `sept jours decalent de sept jours`() {
        val sept = p(oct(15), oct(21))
        assertEquals(p(oct(8), oct(14)), decaler(sept, UnitePeriode.JOURS, -1))
        assertEquals(sept, decaler(p(oct(8), oct(14)), UnitePeriode.JOURS, 1))
        assertNull(decaler(sept, UnitePeriode.JOURS, 1))
    }

    @Test
    fun `une periode libre decale de sa duree et s'arrete aujourd'hui`() {
        // 10 jours.
        assertEquals(p(d(2026, 9, 23), oct(2)), decaler(p(oct(3), oct(12)), UnitePeriode.JOURS, -1))
        // Vers l'avant, elle ne dépasse jamais aujourd'hui : même durée, finie aujourd'hui.
        assertEquals(p(oct(12), oct(21)), decaler(p(oct(3), oct(12)), UnitePeriode.JOURS, 1))
        assertEquals(p(oct(15), oct(21)), decaler(p(oct(10), oct(16)), UnitePeriode.JOURS, 1))
    }

    @Test
    fun `un mois decale d'un mois civil`() {
        val ceMois = p(oct(1), oct(21))
        assertEquals(p(d(2026, 9, 1), d(2026, 9, 30)), decaler(ceMois, UnitePeriode.MOIS, -1))
        assertNull(decaler(ceMois, UnitePeriode.MOIS, 1))
        // Le mois suivant, s'il est en cours, s'arrête aujourd'hui.
        assertEquals(ceMois, decaler(p(d(2026, 9, 1), d(2026, 9, 30)), UnitePeriode.MOIS, 1))
        assertEquals(p(d(2026, 8, 1), d(2026, 8, 31)), decaler(p(d(2026, 9, 1), d(2026, 9, 30)), UnitePeriode.MOIS, -1))
        // Fin février, années bissextiles, changement d'année.
        assertEquals(p(d(2024, 2, 1), d(2024, 2, 29)), decaler(p(d(2024, 3, 1), d(2024, 3, 31)), UnitePeriode.MOIS, -1))
        assertEquals(p(d(2025, 2, 1), d(2025, 2, 28)), decaler(p(d(2025, 1, 1), d(2025, 1, 31)), UnitePeriode.MOIS, 1))
        assertEquals(p(d(2025, 12, 1), d(2025, 12, 31)), decaler(p(d(2026, 1, 1), d(2026, 1, 31)), UnitePeriode.MOIS, -1))
    }

    @Test
    fun `une semaine decale d'une semaine civile`() {
        val semaine = p(oct(19), oct(21))
        assertEquals(p(oct(12), oct(18)), decaler(semaine, UnitePeriode.SEMAINE, -1))
        assertNull(decaler(semaine, UnitePeriode.SEMAINE, 1))
        assertEquals(semaine, decaler(p(oct(12), oct(18)), UnitePeriode.SEMAINE, 1))
        assertEquals(p(d(2026, 9, 28), oct(4)), decaler(p(oct(5), oct(11)), UnitePeriode.SEMAINE, -1))
    }

    @Test
    fun `une annee decale d'une annee civile, sans jour futur`() {
        val cetteAnnee = p(d(2026, 1, 1), oct(21))
        assertEquals(p(d(2025, 1, 1), d(2025, 12, 31)), decaler(cetteAnnee, UnitePeriode.ANNEE, -1))
        assertNull(decaler(cetteAnnee, UnitePeriode.ANNEE, 1))
        // L'année suivante, si elle est en cours, s'arrête aujourd'hui.
        assertEquals(cetteAnnee, decaler(p(d(2025, 1, 1), d(2025, 12, 31)), UnitePeriode.ANNEE, 1))
        // Années bissextiles : 2024 a 366 jours, 2023 365.
        assertEquals(p(d(2024, 1, 1), d(2024, 12, 31)), decaler(p(d(2025, 1, 1), d(2025, 12, 31)), UnitePeriode.ANNEE, -1))
        assertEquals(p(d(2023, 1, 1), d(2023, 12, 31)), decaler(p(d(2024, 1, 1), d(2024, 12, 31)), UnitePeriode.ANNEE, -1))
        // Rien avant la date minimale (2020).
        assertNull(decaler(p(d(2020, 1, 1), d(2020, 12, 31)), UnitePeriode.ANNEE, -1))
        // Le 1er janvier : « › » depuis l'année dernière mène à aujourd'hui seulement.
        assertEquals(
            p(d(2026, 1, 1), d(2026, 1, 1)),
            decaler(p(d(2025, 1, 1), d(2025, 12, 31)), UnitePeriode.ANNEE, 1, d(2026, 1, 1)),
        )
    }

    @Test
    fun `une fleche qui depasserait la duree reglee est inactive`() {
        val anneeDerniere = p(d(2025, 1, 1), d(2025, 12, 31))
        assertNull(FiltresRecettes.decaler(anneeDerniere, UnitePeriode.ANNEE, -1, aujourdhui, DureeMaxRecettes.TROIS_MOIS))
        assertNull(FiltresRecettes.decaler(anneeDerniere, UnitePeriode.ANNEE, 1, aujourdhui, DureeMaxRecettes.TROIS_MOIS))
        assertNotNull(FiltresRecettes.decaler(anneeDerniere, UnitePeriode.ANNEE, -1, aujourdhui, DureeMaxRecettes.UN_AN))
        // Les flèches habituelles ne sont pas touchées par la plus courte des limites.
        assertEquals(
            p(d(2026, 8, 1), d(2026, 8, 31)),
            FiltresRecettes.decaler(p(d(2026, 9, 1), d(2026, 9, 30)), UnitePeriode.MOIS, -1, aujourdhui, DureeMaxRecettes.UN_MOIS),
        )
        // La période affichée elle-même dépasse la limite (abaissée depuis) : on le dit.
        val message = FiltresRecettes.horsLimite(anneeDerniere, DureeMaxRecettes.TROIS_MOIS)
        assertTrue(message!!, "3 mois" in message && "Réglages › Recettes" in message)
        assertNull(FiltresRecettes.horsLimite(anneeDerniere, DureeMaxRecettes.SANS_LIMITE))
    }

    @Test
    fun `jamais de jour futur ni avant la date minimale`() {
        UnitePeriode.entries.forEach { unite ->
            PeriodeRapide.entries.forEach { r ->
                var periode: PeriodeRecettes? = r.periode(aujourdhui)
                repeat(5) { periode = periode?.let { decaler(it, unite, -1) } }
                var pas = 0
                while (periode != null && pas < 200) {
                    assertFalse("$unite $r $periode", periode!!.au.isAfter(aujourdhui))
                    assertFalse("$unite $r $periode", periode!!.du.isAfter(periode!!.au))
                    periode = decaler(periode!!, unite, 1)
                    pas++
                }
                assertTrue("$unite $r : s'arrête", pas < 200)
            }
        }
        val debut = FiltresRecettes.DATE_MIN
        assertNull(decaler(p(debut, debut), UnitePeriode.JOURS, -1, debut.plusDays(3)))
        assertNull(decaler(p(debut, debut.plusDays(30)), UnitePeriode.MOIS, -1, debut.plusDays(60)))
        assertNotNull(decaler(p(debut.plusDays(1), debut.plusDays(1)), UnitePeriode.JOURS, -1, debut.plusDays(3)))
    }

    // ---- Libellés ---------------------------------------------------------------------------

    @Test
    fun `libelle du selecteur`() {
        fun l(du: LocalDate, au: LocalDate) = FiltresRecettes.libellePeriode(p(du, au), aujourdhui)
        assertEquals("Aujourd'hui", l(aujourdhui, aujourdhui))
        assertEquals("Hier", l(oct(20), oct(20)))
        assertEquals("jeu. 15 oct.", l(oct(15), oct(15)))
        assertEquals("15 – 21 oct.", l(oct(15), oct(21)))
        assertEquals("28 sept. – 4 oct.", l(d(2026, 9, 28), oct(4)))
        assertEquals("1er – 21 oct.", l(oct(1), oct(21)))
        assertEquals("Septembre", l(d(2026, 9, 1), d(2026, 9, 30)))
    }

    @Test
    fun `l'annee n'est ecrite que hors de l'annee en cours`() {
        fun l(du: LocalDate, au: LocalDate) = FiltresRecettes.libellePeriode(p(du, au), aujourdhui)
        assertEquals("Février 2025", l(d(2025, 2, 1), d(2025, 2, 28)))
        assertEquals("20 déc. 2025 – 5 janv. 2026", l(d(2025, 12, 20), d(2026, 1, 5)))
        assertEquals("jeu. 2 janv. 2025", l(d(2025, 1, 2), d(2025, 1, 2)))
        assertEquals("3 – 9 mars 2025", l(d(2025, 3, 3), d(2025, 3, 9)))
        assertEquals("15/10/2026", FiltresRecettes.libelleChamp(oct(15)))
    }

    @Test
    fun `libelle d'une annee`() {
        fun l(du: LocalDate, au: LocalDate, relatif: Boolean = true) =
            FiltresRecettes.libellePeriode(p(du, au), aujourdhui, relatif)
        assertEquals("2025", l(d(2025, 1, 1), d(2025, 12, 31)))
        assertEquals("2024", l(d(2024, 1, 1), d(2024, 12, 31)))
        assertEquals("2025", l(d(2025, 1, 1), d(2025, 12, 31), relatif = false))
        // L'année en cours jusqu'à aujourd'hui ; sous le raccourci, les dates.
        assertEquals("2026", l(d(2026, 1, 1), oct(21)))
        assertEquals("1er janv. – 21 oct.", l(d(2026, 1, 1), oct(21), relatif = false))
        // En janvier, du 1er à aujourd'hui, c'est un mois en cours, pas une année.
        assertEquals(
            "1er – 20 janv.",
            FiltresRecettes.libellePeriode(p(d(2026, 1, 1), d(2026, 1, 20)), d(2026, 1, 20)),
        )
    }

    @Test
    fun `dates precises validees avant tout appel`() {
        val sans = DureeMaxRecettes.SANS_LIMITE
        assertNull(FiltresRecettes.validerDates(oct(1), oct(21), aujourdhui, sans))
        assertNull(FiltresRecettes.validerDates(oct(21), oct(21), aujourdhui, sans))
        assertEquals(FiltresRecettes.MESSAGE_DATE_FUTURE, FiltresRecettes.validerDates(oct(20), oct(22), aujourdhui, sans))
        assertTrue(FiltresRecettes.validerDates(oct(12), oct(10), aujourdhui, sans)!!.contains("précède"))
        // Sans limite, même plusieurs années.
        assertNull(FiltresRecettes.validerDates(FiltresRecettes.DATE_MIN, aujourdhui, aujourdhui, sans))
    }

    @Test
    fun `dates precises bornees par la duree reglee`() {
        val troisMois = DureeMaxRecettes.TROIS_MOIS
        val refus = FiltresRecettes.validerDates(aujourdhui.minusDays(92), aujourdhui, aujourdhui, troisMois)
        assertTrue(refus!!, "au plus 3 mois" in refus && "Réglages › Recettes" in refus)
        assertNull(FiltresRecettes.validerDates(aujourdhui.minusDays(91), aujourdhui, aujourdhui, troisMois))
        // Un jour futur reste le premier refus, quelle que soit la limite.
        assertEquals(
            FiltresRecettes.MESSAGE_DATE_FUTURE,
            FiltresRecettes.validerDates(d(2025, 1, 1), oct(22), aujourdhui, DureeMaxRecettes.UN_MOIS),
        )
        // 1 an : 2024 entière (bissextile) passe, un jour de plus non.
        assertNull(FiltresRecettes.validerDates(d(2024, 1, 1), d(2024, 12, 31), aujourdhui, DureeMaxRecettes.UN_AN))
        assertNotNull(FiltresRecettes.validerDates(d(2024, 1, 1), d(2025, 1, 1), aujourdhui, DureeMaxRecettes.UN_AN))
    }

    // ---- Caisses ----------------------------------------------------------------------------

    private fun ligne(code: String, nom: String?, total: Double, jour: LocalDate = oct(20)) =
        RecetteCaisse(code, nom, jour, jour.toString(), Montants(total, 0.0, 0.0, 0.0, total))

    private val lignes = listOf(
        ligne("C1", "CAISSE CENTRE", 100.0),
        ligne("C2", "CAISSE GARE", 300.0),
        ligne("C1", "CAISSE CENTRE", 250.0, oct(19)),
        ligne("C3", "CAISSE ÉTOILE", 300.0),
    )

    @Test
    fun `caisses de la plus grosse recette a la plus petite`() {
        val caisses = FiltresRecettes.caissesParMontant(lignes, null)
        // C1 : 350 ; C2 et C3 : 300, départagées par libellé.
        assertEquals(listOf("C1", "C2", "C3"), caisses.map { it.caisse.code })
        assertEquals(listOf(350.0, 300.0, 300.0), caisses.map { it.total })
        assertTrue(caisses.all { it.presente })
    }

    @Test
    fun `une caisse choisie sans recette sur la periode reste proposee`() {
        val absente = CaisseRecettes("C7", "CAISSE FERMEE")
        val caisses = FiltresRecettes.caissesParMontant(lignes, absente)
        assertEquals(CaisseMontant(absente, 0.0, presente = false), caisses.last())
        assertEquals(3, FiltresRecettes.caissesParMontant(lignes, CaisseRecettes("C2", null)).size)
        assertTrue(FiltresRecettes.caissesParMontant(emptyList(), null).isEmpty())
    }

    @Test
    fun `recherche par nom ou code, sans accents ni casse`() {
        val etoile = CaisseRecettes("220201C3", "CAISSE ÉTOILE")
        assertTrue(FiltresRecettes.correspond(etoile, "etoile"))
        assertTrue(FiltresRecettes.correspond(etoile, "  Étoi "))
        assertTrue(FiltresRecettes.correspond(etoile, "c3"))
        assertTrue(FiltresRecettes.correspond(etoile, ""))
        assertFalse(FiltresRecettes.correspond(etoile, "gare"))
        assertTrue(FiltresRecettes.correspond(CaisseRecettes("", null), "sans code"))
    }

    @Test
    fun `la recherche couvre aussi les recentes absentes de la periode`() {
        val caisses = FiltresRecettes.caissesParMontant(lignes, null)
        val recentes = FiltresRecettes.recentes(
            listOf(CaisseRecettes("C2", "CAISSE GARE"), CaisseRecettes("C9", "CAISSE GARE ROUTIERE")),
            caisses,
        )
        assertEquals(listOf(true, false), recentes.map { it.presente })
        assertEquals(300.0, recentes[0].total, 0.0)
        assertEquals(listOf("C2", "C9"), FiltresRecettes.rechercher(caisses, recentes, "gare").map { it.caisse.code })
        assertTrue(FiltresRecettes.rechercher(caisses, recentes, "introuvable").isEmpty())
    }

    @Test
    fun `cent caisses se cherchent`() {
        val cent = (1..100).map { ligne("C%03d".format(it), "CAISSE $it", it.toDouble()) }
        val caisses = FiltresRecettes.caissesParMontant(cent, null)
        assertEquals(100, caisses.size)
        assertEquals("C100", caisses.first().caisse.code)
        assertEquals(listOf("C042"), FiltresRecettes.rechercher(caisses, emptyList(), "c042").map { it.caisse.code })
    }

    @Test
    fun `caisses recentes, trois au plus, la derniere en tete`() {
        val a = CaisseRecettes("A", "CAISSE A")
        val b = CaisseRecettes("B", null)
        val c = CaisseRecettes("C", "CAISSE C")
        val dd = CaisseRecettes("D", "CAISSE D")
        var recentes = emptyList<CaisseRecettes>()
        listOf(a, b, c, dd).forEach { recentes = FiltresRecettes.ajouterRecente(recentes, it) }
        assertEquals(listOf(dd, c, b), recentes)
        // Rechoisie : remonte en tête une seule fois, avec son nom le plus récent.
        val bNommee = CaisseRecettes("B", "CAISSE B")
        assertEquals(listOf(bNommee, dd, c), FiltresRecettes.ajouterRecente(recentes, bNommee))
    }

    @Test
    fun `libelle du champ caisse`() {
        assertEquals("Toutes les caisses", FiltresRecettes.libelleChoix(null))
        assertEquals("CAISSE GARE (C2)", FiltresRecettes.libelleChoix(CaisseRecettes("C2", "CAISSE GARE")))
        assertEquals("C2", FiltresRecettes.libelleChoix(CaisseRecettes("C2", null)))
        assertEquals("CAISSE GARE", FiltresRecettes.libelleChoix(CaisseRecettes("", "CAISSE GARE")))
        assertEquals(RecettesEnLigne.LIBELLE_SANS_CODE, FiltresRecettes.libelleChoix(CaisseRecettes("", null)))
    }

    @Test
    fun libellePeriode_nonRelatif_ecritLaDate() {
        val aujourdhui = java.time.LocalDate.of(2026, 10, 21)
        assertEquals("Aujourd'hui", FiltresRecettes.libellePeriode(PeriodeRecettes(aujourdhui, aujourdhui), aujourdhui))
        assertEquals("mer. 21 oct.", FiltresRecettes.libellePeriode(PeriodeRecettes(aujourdhui, aujourdhui), aujourdhui, relatif = false))
        val hier = aujourdhui.minusDays(1)
        assertEquals("mar. 20 oct.", FiltresRecettes.libellePeriode(PeriodeRecettes(hier, hier), aujourdhui, relatif = false))
    }
}
