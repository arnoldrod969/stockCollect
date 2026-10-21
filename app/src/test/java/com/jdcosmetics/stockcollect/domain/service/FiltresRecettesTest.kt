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
        assertEquals(7, PeriodeRapide.entries.size)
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
                assertNull("$r $jour", RecettesEnLigne.validerPeriode(periode))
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
    fun `jamais de jour futur ni avant la date minimale`() {
        UnitePeriode.entries.forEach { unite ->
            PeriodeRapide.entries.forEach { r ->
                var periode: PeriodeRecettes? = r.periode(aujourdhui)
                repeat(5) { periode = periode?.let { decaler(it, unite, -1) } }
                var pas = 0
                while (periode != null && pas < 20) {
                    assertFalse("$unite $r $periode", periode!!.au.isAfter(aujourdhui))
                    assertFalse("$unite $r $periode", periode!!.du.isAfter(periode!!.au))
                    periode = decaler(periode!!, unite, 1)
                    pas++
                }
                assertTrue("$unite $r : s'arrête", pas < 20)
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
    fun `dates precises validees avant tout appel`() {
        assertNull(FiltresRecettes.validerDates(oct(1), oct(21), aujourdhui))
        assertNull(FiltresRecettes.validerDates(oct(21), oct(21), aujourdhui))
        assertEquals(FiltresRecettes.MESSAGE_DATE_FUTURE, FiltresRecettes.validerDates(oct(20), oct(22), aujourdhui))
        assertTrue(FiltresRecettes.validerDates(oct(12), oct(10), aujourdhui)!!.contains("précède"))
        assertTrue(FiltresRecettes.validerDates(aujourdhui.minusDays(92), aujourdhui, aujourdhui)!!.contains("92 jours"))
        assertNull(FiltresRecettes.validerDates(aujourdhui.minusDays(91), aujourdhui, aujourdhui))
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
