package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.remote.LigneRecetteDistante
import com.jdcosmetics.stockcollect.data.remote.RecettesDistantes
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Décisions de la consultation des recettes en ligne (TASK-26, SPEC §4.7). */
class RecettesEnLigneTest {

    private val aujourdhui = LocalDate.of(2026, 10, 21)

    private fun distante(
        code: String? = "220201C1",
        caisse: String? = "CAISSE FEUGANG",
        journee: String? = "2026-10-20",
        especes: Double? = 0.0,
        momo: Double? = 0.0,
        om: Double? = 0.0,
        cheque: Double? = 0.0,
        total: Double? = null,
    ) = LigneRecetteDistante(code, caisse, journee, especes, momo, om, cheque, total)

    private fun convertir(vararg lignes: LigneRecetteDistante) =
        RecettesEnLigne.convertir(PeriodeRapide.SEPT_JOURS.periode(aujourdhui), RecettesDistantes(lignes.toList()))

    // --- Période --------------------------------------------------------------------------------

    @Test
    fun `les raccourcis finissent aujourd'hui et comptent aujourd'hui`() {
        assertEquals(PeriodeRecettes(aujourdhui, aujourdhui), PeriodeRapide.AUJOURDHUI.periode(aujourdhui))
        assertEquals(7L, PeriodeRapide.SEPT_JOURS.periode(aujourdhui).nbJours)
        assertEquals(LocalDate.of(2026, 10, 15), PeriodeRapide.SEPT_JOURS.periode(aujourdhui).du)
        assertEquals(30L, PeriodeRapide.TRENTE_JOURS.periode(aujourdhui).nbJours)
        assertEquals(PeriodeRecettes(LocalDate.of(2026, 10, 1), aujourdhui), PeriodeRapide.CE_MOIS.periode(aujourdhui))
    }

    @Test
    fun `tous les raccourcis sont acceptes`() {
        PeriodeRapide.entries.forEach {
            assertNull(it.name, RecettesEnLigne.validerPeriode(it.periode(aujourdhui), DureeMaxRecettes.SANS_LIMITE))
            assertNull(it.name, RecettesEnLigne.validerPeriode(it.periode(aujourdhui), DureeMaxRecettes.UN_AN))
        }
    }

    @Test
    fun `une fin avant le debut est refusee avant tout appel, meme sans limite`() {
        val refus = RecettesEnLigne.validerPeriode(
            PeriodeRecettes(aujourdhui, aujourdhui.minusDays(1)),
            DureeMaxRecettes.SANS_LIMITE,
        )
        assertNotNull(refus)
        assertTrue(refus!!, "20/10/2026" in refus && "21/10/2026" in refus)
    }

    @Test
    fun `sans limite, aucune duree n'est refusee`() {
        val dixAns = PeriodeRecettes(LocalDate.of(2016, 1, 1), aujourdhui)
        assertNull(RecettesEnLigne.validerPeriode(dixAns, DureeMaxRecettes.SANS_LIMITE))
    }

    @Test
    fun `la periode est bornee par la duree reglee, bornes incluses`() {
        val troisMois = DureeMaxRecettes.TROIS_MOIS
        assertNull(RecettesEnLigne.validerPeriode(PeriodeRecettes(aujourdhui.minusDays(91), aujourdhui), troisMois))
        val refus = RecettesEnLigne.validerPeriode(PeriodeRecettes(aujourdhui.minusDays(92), aujourdhui), troisMois)
        assertNotNull(refus)
        // Le message cite la limite, ce qui est demandé, et où la changer.
        assertTrue(refus!!, "au plus 3 mois" in refus && "93 jours" in refus && "Réglages › Recettes" in refus)
    }

    @Test
    fun `millis UTC aller et retour, quel que soit le fuseau`() {
        val date = LocalDate.of(2025, 1, 2)
        assertEquals(1_735_776_000_000L, RecettesEnLigne.millisUtc(date))
        assertEquals(date, RecettesEnLigne.dateUtc(RecettesEnLigne.millisUtc(date)))
        // N'importe quelle heure du jour UTC retombe sur le même jour.
        assertEquals(date, RecettesEnLigne.dateUtc(RecettesEnLigne.millisUtc(date) + 23 * 3_600_000L))
    }

    // --- Conversion -----------------------------------------------------------------------------

    @Test
    fun `la ligne de la spec est reprise telle quelle`() {
        val r = RecettesEnLigne.recette(
            distante(journee = "2025-01-02", especes = 430375.0, om = 9500.0, total = 439875.0),
        )
        assertEquals("220201C1", r.codeCaisse)
        assertEquals("CAISSE FEUGANG", r.libelleCaisse)
        assertEquals(LocalDate.of(2025, 1, 2), r.journee)
        assertEquals(Montants(430375.0, 0.0, 9500.0, 0.0, 439875.0), r.montants)
    }

    @Test
    fun `un montant nul ou non fini compte pour zero et le total manquant est la somme`() {
        val r = RecettesEnLigne.recette(
            distante(especes = null, momo = 1000.5, om = Double.NaN, cheque = 250.25, total = null),
        )
        assertEquals(Montants(0.0, 1000.5, 0.0, 250.25, 1250.75), r.montants)
    }

    @Test
    fun `le total de l'API fait foi pour une ligne`() {
        // Calculé en décimal côté serveur : pas de dérive de Double à reproduire.
        assertEquals(0.3, RecettesEnLigne.recette(distante(especes = 0.1, momo = 0.2, total = 0.3)).montants.total, 0.0)
    }

    @Test
    fun `aucune ligne n'est ecartee, meme sans code ni journee lisible`() {
        val sansCode = RecettesEnLigne.recette(distante(code = null, caisse = null, especes = 500.0))
        assertEquals("", sansCode.codeCaisse)
        assertEquals(RecettesEnLigne.LIBELLE_SANS_CODE, sansCode.libelleCaisse)
        val illisible = RecettesEnLigne.recette(distante(journee = "31/02/2025"))
        assertNull(illisible.journee)
        assertEquals("31/02/2025", illisible.journeeBrute)
        assertEquals("220201C1", RecettesEnLigne.recette(distante(caisse = "  ")).libelleCaisse)
    }

    // --- Agrégation -----------------------------------------------------------------------------

    @Test
    fun `totaux par moyen de paiement arrondis au centime`() {
        val recettes = convertir(
            distante(especes = 0.1, momo = 0.0, total = 0.1),
            distante(code = "C2", especes = 0.2, total = 0.2),
            distante(code = "C3", om = 1500.0, cheque = 2000.0, total = 3500.0),
        )
        val totaux = recettes.selection(null).totaux
        assertEquals(Montants(0.3, 0.0, 1500.0, 2000.0, 3500.3), totaux)
    }

    @Test
    fun `journees de la plus recente a la plus ancienne, caisses par nom, total par jour`() {
        val recettes = convertir(
            distante(code = "C2", caisse = "CAISSE GARE", journee = "2026-10-19", especes = 100.0, total = 100.0),
            distante(code = "C1", caisse = "caisse centre", journee = "2026-10-20", especes = 50.0, total = 50.0),
            distante(code = "C2", caisse = "CAISSE GARE", journee = "2026-10-20", momo = 25.0, total = 25.0),
            distante(code = "C9", caisse = "CAISSE X", journee = "texte", especes = 1.0, total = 1.0),
        )
        val jours = recettes.selection(null).jours
        assertEquals(listOf(LocalDate.of(2026, 10, 20), LocalDate.of(2026, 10, 19), null), jours.map { it.journee })
        assertEquals(listOf("C1", "C2"), jours[0].caisses.map { it.codeCaisse })
        assertEquals(75.0, jours[0].total.total, 0.0)
        assertEquals(25.0, jours[0].total.momo, 0.0)
        assertEquals("texte", jours[2].journeeBrute)
    }

    @Test
    fun `le filtre par caisse est local et garde la liste des caisses complete`() {
        val recettes = convertir(
            distante(code = "C2", caisse = "CAISSE GARE", especes = 100.0, total = 100.0),
            distante(code = "C1", caisse = "CAISSE CENTRE", especes = 50.0, total = 50.0),
            distante(code = "C1", caisse = "CAISSE CENTRE", journee = "2026-10-19", especes = 10.0, total = 10.0),
        )
        assertEquals(listOf("C1", "C2"), recettes.caisses.map { it.code })
        val c1 = recettes.selection("C1")
        assertEquals(2, c1.nbLignes)
        assertEquals(60.0, c1.totaux.total, 0.0)
        assertEquals(2, c1.jours.size)
        assertTrue(recettes.selection("INCONNUE").estVide)
        assertEquals(3, recettes.selection(null).nbLignes)
    }

    @Test
    fun `periode sans recette est une selection vide, pas une erreur`() {
        val s = convertir().selection(null)
        assertTrue(s.estVide)
        assertEquals(Montants.ZERO, s.totaux)
        assertTrue(s.jours.isEmpty())
    }

    // --- Libellés -------------------------------------------------------------------------------

    @Test
    fun `contexte du bandeau`() {
        val p = PeriodeRapide.SEPT_JOURS.periode(aujourdhui)
        assertEquals("du 15/10 au 21/10 · toutes les caisses", RecettesEnLigne.contexte(p, null, aujourdhui))
        assertEquals(
            "le 21/10 · CAISSE FEUGANG",
            RecettesEnLigne.contexte(PeriodeRecettes(aujourdhui, aujourdhui), CaisseRecettes("C1", "CAISSE FEUGANG"), aujourdhui),
        )
        assertEquals(
            "du 20/12/2025 au 05/01/2026",
            RecettesEnLigne.descriptionPeriode(PeriodeRecettes(LocalDate.of(2025, 12, 20), LocalDate.of(2026, 1, 5)), aujourdhui),
        )
    }

    @Test
    fun `en-tete de journee`() {
        fun jour(d: LocalDate?) = JourneeRecettes(d, d?.toString() ?: "??", emptyList(), Montants.ZERO)
        assertEquals("Aujourd'hui · mercredi 21 octobre", RecettesEnLigne.libelleJour(jour(aujourdhui), aujourdhui))
        assertEquals("Hier · mardi 20 octobre", RecettesEnLigne.libelleJour(jour(aujourdhui.minusDays(1)), aujourdhui))
        assertEquals("Lundi 19 octobre", RecettesEnLigne.libelleJour(jour(LocalDate.of(2026, 10, 19)), aujourdhui))
        assertEquals("Jeudi 2 janvier 2025", RecettesEnLigne.libelleJour(jour(LocalDate.of(2025, 1, 2)), aujourdhui))
        assertEquals("??", RecettesEnLigne.libelleJour(jour(null), aujourdhui))
    }

    @Test
    fun `detail des moyens non nuls`() {
        assertEquals(
            "Espèces ${FormatUtils.formatMontant(430375.0)} · Orange Money ${FormatUtils.formatMontant(9500.0)}",
            RecettesEnLigne.detailMoyens(Montants(430375.0, 0.0, 9500.0, 0.0, 439875.0)),
        )
        assertEquals("Chèque 250", RecettesEnLigne.detailMoyens(Montants(0.0, 0.0, 0.0, 250.0, 250.0)))
        assertEquals("Aucun encaissement", RecettesEnLigne.detailMoyens(Montants.ZERO))
    }

    @Test
    fun `resume de la selection`() {
        val s = convertir(
            distante(code = "C1"),
            distante(code = "C2"),
            distante(code = "C1", journee = "2026-10-19"),
        ).selection(null)
        assertEquals("3 recettes sur 2 journées", RecettesEnLigne.resumeSelection(s))
        assertEquals("1 recette sur 1 journée", RecettesEnLigne.resumeSelection(s.copy(nbLignes = 1, jours = s.jours.take(1))))
    }

    // --- Échecs ---------------------------------------------------------------------------------

    @Test
    fun `500 renvoie vers l'informatique et ne se reessaie pas`() {
        val e = RecettesEnLigne.echec(ResultatReferentiel.ConfigurationServeur("Vue recette_periode absente"))
        assertFalse(e.reessayable)
        assertTrue("service informatique" in e.message)
        assertTrue("Vue recette_periode absente" in e.message)
    }

    @Test
    fun `503 et reseau se reessaient`() {
        assertTrue(RecettesEnLigne.echec(ResultatReferentiel.Indisponible("base")).reessayable)
        assertTrue(RecettesEnLigne.echec(ResultatReferentiel.Injoignable("timeout")).reessayable)
    }

    @Test
    fun `422 montre le message du serveur`() {
        val e = RecettesEnLigne.echec(ResultatReferentiel.ParametreRefuse("au : doit etre posterieur ou egal a du"))
        assertFalse(e.reessayable)
        assertTrue(e.message.endsWith("au : doit etre posterieur ou egal a du"))
    }

    @Test
    fun `cle refusee, 304 et reponse illisible`() {
        assertFalse(RecettesEnLigne.echec(ResultatReferentiel.CleRefusee("Cle inconnue")).reessayable)
        assertTrue("Code 304" in RecettesEnLigne.echec(ResultatReferentiel.Inchange).message)
        assertTrue("Code 200" in RecettesEnLigne.echec(ResultatReferentiel.ReponseInattendue(200, "Réponse illisible.")).message)
    }

    @Test
    fun `format du montant sans unite`() {
        assertEquals(FormatUtils.formatMontant(1500.0) + " FCFA", FormatUtils.formatPrix(1500.0))
        assertEquals("0", FormatUtils.formatMontant(-0.2))
        assertEquals("250", FormatUtils.formatMontant(250.0))
    }

    @Test
    fun ordreNaturel_lesNombresSeComparentCommeDesNombres() {
        val tries = listOf("CAISSE 10", "caisse 2", "CAISSE 1", "CAISSE B", "CAISSE A 3").sortedWith(RecettesEnLigne.ORDRE_NATUREL)
        assertEquals(listOf("CAISSE 1", "caisse 2", "CAISSE 10", "CAISSE A 3", "CAISSE B"), tries)
    }
}
