package com.jdcosmetics.stockcollect.domain.service

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Ce que décalent les flèches ‹ › du sélecteur de période : la durée de la période en jours, une
 * semaine du lundi au dimanche, ou un mois civil.
 */
enum class UnitePeriode { JOURS, SEMAINE, MOIS }

/**
 * Une caisse proposée par la feuille « Caisse », avec ce qu'elle a encaissé sur la période.
 *
 * @property presente faux pour une caisse sans aucune recette sur la période (la caisse choisie,
 *   une caisse récente) : elle reste proposée, son [total] vaut 0.
 */
data class CaisseMontant(val caisse: CaisseRecettes, val total: Double, val presente: Boolean)

/**
 * Filtres de l'écran Recettes (TASK-27) : arithmétique et libellés de période, liste et recherche
 * des caisses, caisses récentes. Fonctions pures, testées en JVM (`FiltresRecettesTest`).
 *
 * Règles :
 * - aucune période produite ne contient un jour futur ;
 * - les flèches décalent de la durée de la période (un jour, 7 jours…), d'une semaine civile
 *   (lundi → dimanche) ou d'un mois civil ; vers l'avant, une période qui dépasserait aujourd'hui
 *   s'arrête aujourd'hui, et « › » est inactif quand la période finit déjà aujourd'hui ;
 * - rien avant [DATE_MIN] (les recettes de Nirgescom commencent en 2023).
 */
object FiltresRecettes {

    /** Première date proposée : les recettes de Nirgescom commencent en 2023, un peu de marge. */
    val DATE_MIN: LocalDate = LocalDate.of(2020, 1, 1)

    /** Nombre de caisses récentes retenues sur la tablette. */
    const val MAX_RECENTES = 3

    const val MESSAGE_DATE_FUTURE = "Choisissez des dates passées : les recettes de demain n'existent pas encore."

    private val FORMAT_MOIS_COURT = DateTimeFormatter.ofPattern("MMM", Locale.FRENCH)
    private val FORMAT_MOIS = DateTimeFormatter.ofPattern("MMMM", Locale.FRENCH)
    private val FORMAT_JOUR_SEMAINE = DateTimeFormatter.ofPattern("EEE", Locale.FRENCH)
    private val FORMAT_CHAMP = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRENCH)

    // ---- Période ---------------------------------------------------------------------------

    /** Le lundi de la semaine de [date] (la date elle-même si c'est un lundi). */
    fun lundi(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Le mois civil de [date], du 1er au dernier jour. */
    fun moisEntier(date: LocalDate): PeriodeRecettes =
        PeriodeRecettes(date.withDayOfMonth(1), date.withDayOfMonth(date.lengthOfMonth()))

    fun estMoisEntier(periode: PeriodeRecettes): Boolean = moisEntier(periode.du) == periode

    /** Le raccourci qui donne exactement [periode] avec cette [unite], s'il y en a un. */
    fun raccourci(periode: PeriodeRecettes, unite: UnitePeriode, aujourdhui: LocalDate): PeriodeRapide? =
        PeriodeRapide.entries.firstOrNull { it.unite == unite && it.periode(aujourdhui) == periode }

    /**
     * L'unité d'une période choisie par ses dates : celle du raccourci identique s'il y en a un,
     * le mois pour un mois civil entier, sinon sa durée en jours.
     */
    fun uniteDe(periode: PeriodeRecettes, aujourdhui: LocalDate): UnitePeriode =
        PeriodeRapide.entries.firstOrNull { it.periode(aujourdhui) == periode }?.unite
            ?: if (estMoisEntier(periode)) UnitePeriode.MOIS else UnitePeriode.JOURS

    /**
     * La période voisine de [periode] : [sens] < 0 la précédente, > 0 la suivante. `null` quand il
     * n'y en a pas (« › » alors que la période finit aujourd'hui, « ‹ » avant [DATE_MIN]).
     */
    fun decaler(periode: PeriodeRecettes, unite: UnitePeriode, sens: Int, aujourdhui: LocalDate): PeriodeRecettes? {
        if (sens == 0) return periode
        if (sens > 0 && !periode.au.isBefore(aujourdhui)) return null
        val resultat = when (unite) {
            UnitePeriode.JOURS -> {
                val n = periode.nbJours
                if (sens < 0) {
                    PeriodeRecettes(periode.du.minusDays(n), periode.au.minusDays(n))
                } else {
                    val au = minOf(periode.au.plusDays(n), aujourdhui)
                    PeriodeRecettes(au.minusDays(n - 1), au)
                }
            }
            UnitePeriode.SEMAINE -> {
                val du = lundi(periode.du).plusWeeks(if (sens < 0) -1 else 1)
                PeriodeRecettes(du, minOf(du.plusDays(6), aujourdhui))
            }
            UnitePeriode.MOIS -> {
                val du = periode.du.withDayOfMonth(1).plusMonths(if (sens < 0) -1 else 1)
                PeriodeRecettes(du, minOf(moisEntier(du).au, aujourdhui))
            }
        }
        return resultat.takeUnless { it.du.isBefore(DATE_MIN) || it.du.isAfter(aujourdhui) }
    }

    /**
     * Les dates « Du » et « Au » de la feuille : `null` si elles peuvent être appliquées, sinon
     * pourquoi pas (jour futur, fin avant le début, plus de [RecettesEnLigne.JOURS_MAX] jours).
     */
    fun validerDates(du: LocalDate, au: LocalDate, aujourdhui: LocalDate): String? =
        if (du.isAfter(aujourdhui) || au.isAfter(aujourdhui)) MESSAGE_DATE_FUTURE
        else RecettesEnLigne.validerPeriode(PeriodeRecettes(du, au))

    /**
     * Libellé du sélecteur : « Aujourd'hui », « Hier », « mer. 15 oct. », « 15 – 21 oct. »,
     * « 28 sept. – 4 oct. », « Septembre » pour un mois entier. L'année n'est écrite que hors de
     * l'année en cours. [relatif] à `false` écrit toujours la date (« mer. 21 oct. ») : sous les
     * raccourcis « Aujourd'hui » / « Hier », répéter le mot n'apprendrait rien.
     */
    fun libellePeriode(periode: PeriodeRecettes, aujourdhui: LocalDate, relatif: Boolean = true): String {
        val (du, au) = periode
        if (du == au) {
            return when {
                relatif && du == aujourdhui -> "Aujourd'hui"
                relatif && du == aujourdhui.minusDays(1) -> "Hier"
                else -> "${FORMAT_JOUR_SEMAINE.format(du)} ${jourMois(du)}${annee(du, aujourdhui)}"
            }
        }
        if (estMoisEntier(periode)) {
            return FORMAT_MOIS.format(du).replaceFirstChar { it.titlecase(Locale.FRENCH) } + annee(du, aujourdhui)
        }
        if (du.year != au.year) {
            return "${jourMois(du)} ${du.year} – ${jourMois(au)} ${au.year}"
        }
        val debut = if (du.month == au.month) jour(du) else jourMois(du)
        return "$debut – ${jourMois(au)}${annee(au, aujourdhui)}"
    }

    /** Une date dans un champ « Du » / « Au » : « 15/10/2026 ». */
    fun libelleChamp(date: LocalDate): String = FORMAT_CHAMP.format(date)

    private fun jour(date: LocalDate): String = if (date.dayOfMonth == 1) "1er" else date.dayOfMonth.toString()

    private fun jourMois(date: LocalDate): String = "${jour(date)} ${FORMAT_MOIS_COURT.format(date)}"

    private fun annee(date: LocalDate, aujourdhui: LocalDate): String =
        if (date.year == aujourdhui.year) "" else " ${date.year}"

    // ---- Caisses ---------------------------------------------------------------------------

    /**
     * Les caisses de la période, de celle qui a le plus encaissé à celle qui a le moins, puis par
     * libellé ; la caisse [choisie] reste proposée en fin de liste si elle n'a rien encaissé.
     */
    fun caissesParMontant(lignes: List<RecetteCaisse>, choisie: CaisseRecettes?): List<CaisseMontant> {
        val presentes = RecettesEnLigne.caisses(lignes).map { caisse ->
            CaisseMontant(
                caisse = caisse,
                total = RecettesEnLigne.totaux(lignes.filter { it.codeCaisse == caisse.code }).total,
                presente = true,
            )
        }.sortedWith(
            compareByDescending<CaisseMontant> { it.total }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.caisse.libelle }
                .thenBy { it.caisse.code },
        )
        return if (choisie == null || presentes.any { it.caisse.code == choisie.code }) presentes
        else presentes + CaisseMontant(choisie, 0.0, presente = false)
    }

    /** Les caisses récentes, avec leur total de la période quand elles en ont un. */
    fun recentes(recentes: List<CaisseRecettes>, caisses: List<CaisseMontant>): List<CaisseMontant> =
        recentes.map { recente ->
            caisses.firstOrNull { it.caisse.code == recente.code && it.presente }
                ?: CaisseMontant(recente, 0.0, presente = false)
        }

    /**
     * Ce que montre le champ « Caisse » hors saisie : « Toutes les caisses », « NOM (CODE) », ou
     * le seul nom / le seul code quand l'autre manque ou les répète.
     */
    fun libelleChoix(caisse: CaisseRecettes?): String = when {
        caisse == null -> TOUTES_LES_CAISSES
        caisse.nom.isNullOrBlank() || caisse.code.isEmpty() || caisse.code == caisse.nom -> caisse.libelle
        else -> "${caisse.nom} (${caisse.code})"
    }

    const val TOUTES_LES_CAISSES = "Toutes les caisses"

    /**
     * Le résultat d'une recherche dans le menu des caisses : celles de la période, puis les
     * récentes qui n'y figurent pas, filtrées par [correspond].
     */
    fun rechercher(caisses: List<CaisseMontant>, recentes: List<CaisseMontant>, requete: String): List<CaisseMontant> =
        (caisses + recentes.filter { r -> caisses.none { it.caisse.code == r.caisse.code } })
            .filter { correspond(it.caisse, requete) }

    /** Recherche par nom ou par code, sans tenir compte des accents ni de la casse. */
    fun correspond(caisse: CaisseRecettes, requete: String): Boolean {
        val q = normaliser(requete)
        return q.isEmpty() || normaliser(caisse.libelle).contains(q) || normaliser(caisse.code).contains(q)
    }

    /**
     * Les caisses récentes après le choix de [caisse] : elle passe en tête (une seule fois, avec
     * son nom le plus récent), au plus [MAX_RECENTES].
     */
    fun ajouterRecente(recentes: List<CaisseRecettes>, caisse: CaisseRecettes): List<CaisseRecettes> =
        (listOf(caisse) + recentes.filter { it.code != caisse.code }).take(MAX_RECENTES)

    fun normaliser(texte: String): String =
        Normalizer.normalize(texte, Normalizer.Form.NFD)
            .replace(MARQUES, "")
            .lowercase(Locale.ROOT)
            .trim()

    private val MARQUES = Regex("\\p{Mn}+")
}
