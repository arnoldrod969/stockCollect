package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.remote.LigneRecetteDistante
import com.jdcosmetics.stockcollect.data.remote.RecettesDistantes
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.util.FormatUtils
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Une période de consultation, bornes **incluses** (comme `du` et `au` de l'API). */
data class PeriodeRecettes(val du: LocalDate, val au: LocalDate) {
    /** Nombre de journées couvertes, bornes comprises (1 pour un seul jour). */
    val nbJours: Long get() = ChronoUnit.DAYS.between(du, au) + 1
}

/**
 * Les raccourcis de période de l'écran Recettes (feuille « Période »), dans l'ordre d'affichage.
 * [unite] dit de combien les flèches ‹ › décalent ensuite la période ([FiltresRecettes.decaler]).
 */
enum class PeriodeRapide(val libelle: String, val unite: UnitePeriode) {
    AUJOURDHUI("Aujourd'hui", UnitePeriode.JOURS),
    HIER("Hier", UnitePeriode.JOURS),
    SEPT_JOURS("7 derniers jours", UnitePeriode.JOURS),
    CETTE_SEMAINE("Cette semaine", UnitePeriode.SEMAINE),
    CE_MOIS("Ce mois", UnitePeriode.MOIS),
    MOIS_DERNIER("Mois dernier", UnitePeriode.MOIS),
    TRENTE_JOURS("30 derniers jours", UnitePeriode.JOURS),
    CETTE_ANNEE("Cette année", UnitePeriode.ANNEE),
    ANNEE_DERNIERE("Année dernière", UnitePeriode.ANNEE);

    fun periode(aujourdhui: LocalDate): PeriodeRecettes = when (this) {
        AUJOURDHUI -> PeriodeRecettes(aujourdhui, aujourdhui)
        HIER -> aujourdhui.minusDays(1).let { PeriodeRecettes(it, it) }
        SEPT_JOURS -> PeriodeRecettes(aujourdhui.minusDays(6), aujourdhui)
        // La semaine commence le lundi (usage français), aujourd'hui compris.
        CETTE_SEMAINE -> PeriodeRecettes(FiltresRecettes.lundi(aujourdhui), aujourdhui)
        CE_MOIS -> PeriodeRecettes(aujourdhui.withDayOfMonth(1), aujourdhui)
        MOIS_DERNIER -> FiltresRecettes.moisEntier(aujourdhui.minusMonths(1))
        TRENTE_JOURS -> PeriodeRecettes(aujourdhui.minusDays(29), aujourdhui)
        CETTE_ANNEE -> PeriodeRecettes(aujourdhui.withDayOfYear(1), aujourdhui)
        ANNEE_DERNIERE -> FiltresRecettes.anneeEntiere(aujourdhui.minusYears(1))
    }
}

/** Les quatre moyens de paiement de la vue `recette_periode`, dans l'ordre d'affichage. */
enum class MoyenPaiement(val libelle: String) {
    ESPECES("Espèces"),
    MOMO("MoMo"),
    ORANGE_MONEY("Orange Money"),
    CHEQUE("Chèque"),
}

/**
 * Des montants en FCFA, ventilés par moyen de paiement. [total] est le `montant_total` de l'API
 * pour une ligne (la somme des quatre, calculée en décimal côté serveur), la somme des totaux pour
 * une addition. Les additions sont arrondies au centime, comme les `totaux` de l'API.
 */
data class Montants(
    val especes: Double,
    val momo: Double,
    val orangeMoney: Double,
    val cheque: Double,
    val total: Double,
) {
    operator fun plus(autre: Montants) = Montants(
        especes = RecettesEnLigne.arrondir(especes + autre.especes),
        momo = RecettesEnLigne.arrondir(momo + autre.momo),
        orangeMoney = RecettesEnLigne.arrondir(orangeMoney + autre.orangeMoney),
        cheque = RecettesEnLigne.arrondir(cheque + autre.cheque),
        total = RecettesEnLigne.arrondir(total + autre.total),
    )

    fun de(moyen: MoyenPaiement): Double = when (moyen) {
        MoyenPaiement.ESPECES -> especes
        MoyenPaiement.MOMO -> momo
        MoyenPaiement.ORANGE_MONEY -> orangeMoney
        MoyenPaiement.CHEQUE -> cheque
    }

    companion object {
        val ZERO = Montants(0.0, 0.0, 0.0, 0.0, 0.0)
    }
}

/**
 * La recette d'une caisse pour une journée, prête à afficher.
 *
 * @property codeCaisse `caCode`, texte opaque ; `""` si l'API n'en donne pas (la ligne est gardée :
 *   on ne fait jamais disparaître de l'argent d'un total).
 * @property journee `null` si la journée n'est pas une date `AAAA-MM-JJ` lisible ; [journeeBrute]
 *   garde alors le texte reçu.
 */
data class RecetteCaisse(
    val codeCaisse: String,
    val nomCaisse: String?,
    val journee: LocalDate?,
    val journeeBrute: String,
    val montants: Montants,
) {
    val libelleCaisse: String get() = RecettesEnLigne.libelleCaisse(codeCaisse, nomCaisse)
}

/** Une caisse rencontrée dans les résultats, pour le filtre. */
data class CaisseRecettes(val code: String, val nom: String?) {
    val libelle: String get() = RecettesEnLigne.libelleCaisse(code, nom)
}

/** Une journée : ses caisses (par nom) et leur total. */
data class JourneeRecettes(
    val journee: LocalDate?,
    val journeeBrute: String,
    val caisses: List<RecetteCaisse>,
    val total: Montants,
)

/** Ce qui est affiché pour une caisse (ou toutes) : totaux et journées, la plus récente d'abord. */
data class SelectionRecettes(
    val totaux: Montants,
    val jours: List<JourneeRecettes>,
    val nbLignes: Int,
) {
    val estVide: Boolean get() = nbLignes == 0
}

/**
 * Le résultat d'une consultation réussie : **toutes** les caisses de la période, pour que le
 * filtre par caisse se fasse sur la tablette, sans relire le serveur, et que la liste des caisses
 * proposées reste complète quelle que soit la caisse choisie.
 */
data class RecettesConsultees(
    val periode: PeriodeRecettes,
    val lignes: List<RecetteCaisse>,
) {
    /** Les caisses présentes dans la période, par libellé. */
    val caisses: List<CaisseRecettes> by lazy { RecettesEnLigne.caisses(lignes) }

    fun selection(codeCaisse: String?): SelectionRecettes = RecettesEnLigne.selection(lignes, codeCaisse)
}

/** Issue d'une consultation des recettes. Rien n'est jamais écrit sur la tablette. */
sealed class ResultatRecettes {
    /** `200`, y compris sans aucune ligne (période sans recette : pas une erreur). */
    data class Succes(val recettes: RecettesConsultees) : ResultatRecettes()

    /**
     * Rien n'a pu être lu, ou la période est refusée avant tout appel. [message] est destiné tel
     * quel à l'opérateur ; [reessayable] dit si « Réessayer » a un sens (réseau, `503`) ou non
     * (`500` : configuration serveur, à remonter à l'IT ; `401`/`403`/`422`).
     */
    data class Echec(val titre: String, val message: String, val reessayable: Boolean) : ResultatRecettes()

    /** Adresse du serveur ou clé d'API non réglée. Le dépôt, lui, n'est pas exigé. */
    data class NonConfigure(val message: String) : ResultatRecettes()
}

/**
 * Décisions de la consultation des recettes des caisses **en ligne** (TASK-26, SPEC §4.7).
 * Fonctions pures, testées en JVM : le client décode et classe les codes HTTP, ce fichier décide,
 * `RecettesEnLigneService` exécute.
 *
 * Règles :
 * - jamais d'appel sans période ([validerPeriode] avant tout appel : `au` ≥ `du`, pas plus longue
 *   que la [DureeMaxRecettes] réglée sur la tablette — l'API, elle, n'a pas de plafond) ;
 * - un montant `null` (ou non fini) compte pour zéro, comme côté API ; `montant_total` absent =
 *   somme des quatre moyens ;
 * - aucune ligne n'est écartée : un code caisse absent devient `""`, une journée illisible garde
 *   son texte et passe en fin de liste ;
 * - journées de la plus récente à la plus ancienne, caisses par libellé dans une journée ;
 * - codes caisse traités comme des textes opaques.
 */
object RecettesEnLigne {

    /** Où se change la durée maximale d'une consultation, cité par chaque refus. */
    const val CHEMIN_REGLAGE = "Réglages › Recettes"

    const val MESSAGE_NON_CONFIGURE =
        "Réglez l'adresse du serveur et la clé d'API dans Réglages › Connexion pour consulter " +
            "les recettes des caisses."

    const val MESSAGE_VIDE = "Aucune recette sur cette période"

    const val LIBELLE_SANS_CODE = "Caisse sans code"

    private val FORMAT_COURT = DateTimeFormatter.ofPattern("dd/MM", Locale.FRENCH)
    private val FORMAT_COMPLET = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRENCH)
    private val FORMAT_JOUR = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    private val FORMAT_JOUR_ANNEE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH)

    /**
     * `null` si la période peut être demandée, sinon pourquoi elle ne le peut pas. [dureeMax] est
     * le réglage de la tablette ([DureeMaxRecettes.SANS_LIMITE] : seul l'ordre des dates compte).
     */
    fun validerPeriode(periode: PeriodeRecettes, dureeMax: DureeMaxRecettes): String? = when {
        periode.au.isBefore(periode.du) ->
            "La fin de la période (${FORMAT_COMPLET.format(periode.au)}) précède son début " +
                "(${FORMAT_COMPLET.format(periode.du)})."
        dureeMax.depassePar(periode) ->
            "Période trop longue : au plus ${dureeMax.libelle} (${periode.nbJours} jours demandés) — " +
                "modifiable dans $CHEMIN_REGLAGE."
        else -> null
    }

    /** Les lignes reçues, prêtes à afficher, dans l'ordre de l'API. */
    fun convertir(periode: PeriodeRecettes, distantes: RecettesDistantes): RecettesConsultees =
        RecettesConsultees(periode, distantes.lignes.map(::recette))

    fun recette(ligne: LigneRecetteDistante): RecetteCaisse {
        val especes = montant(ligne.especes)
        val momo = montant(ligne.momo)
        val orangeMoney = montant(ligne.orangeMoney)
        val cheque = montant(ligne.cheque)
        val total = ligne.montantTotal?.takeIf { it.isFinite() }
            ?: arrondir(especes + momo + orangeMoney + cheque)
        val brute = ligne.journee.orEmpty()
        return RecetteCaisse(
            codeCaisse = ligne.codeCaisse.orEmpty(),
            nomCaisse = ligne.caisse?.takeIf { it.isNotBlank() },
            journee = lireJournee(brute),
            journeeBrute = brute,
            montants = Montants(especes, momo, orangeMoney, cheque, total),
        )
    }

    /**
     * Ordre « naturel » des libellés : les nombres comparés comme des nombres, la casse ignorée.
     * « CAISSE 2 » avant « CAISSE 10 » — l'ordre alphabétique brut donnait 1, 10, 2.
     */
    val ORDRE_NATUREL: Comparator<String> = Comparator { a, b ->
        val morceauxA = MORCEAUX.findAll(a).map { it.value }.toList()
        val morceauxB = MORCEAUX.findAll(b).map { it.value }.toList()
        for (i in 0 until minOf(morceauxA.size, morceauxB.size)) {
            val x = morceauxA[i]
            val y = morceauxB[i]
            val nx = x.toBigIntegerOrNull()
            val ny = y.toBigIntegerOrNull()
            val c = if (nx != null && ny != null) nx.compareTo(ny) else x.compareTo(y, ignoreCase = true)
            if (c != 0) return@Comparator c
        }
        morceauxA.size.compareTo(morceauxB.size)
    }
    private val MORCEAUX = Regex("\\d+|\\D+")

    /** Les caisses présentes, une fois chacune, par libellé (ordre naturel) puis code. */
    fun caisses(lignes: List<RecetteCaisse>): List<CaisseRecettes> =
        lignes.groupBy { it.codeCaisse }
            .map { (code, ls) -> CaisseRecettes(code, ls.firstNotNullOfOrNull { it.nomCaisse }) }
            .sortedWith(compareBy(ORDRE_NATUREL) { it: CaisseRecettes -> it.libelle }.thenBy { it.code })

    /** Les lignes de la caisse [codeCaisse] (`null` : toutes), totalisées et groupées par jour. */
    fun selection(lignes: List<RecetteCaisse>, codeCaisse: String?): SelectionRecettes {
        val retenues = if (codeCaisse == null) lignes else lignes.filter { it.codeCaisse == codeCaisse }
        return SelectionRecettes(totaux(retenues), jours(retenues), retenues.size)
    }

    fun totaux(lignes: List<RecetteCaisse>): Montants =
        lignes.fold(Montants.ZERO) { somme, ligne -> somme + ligne.montants }

    /**
     * Une entrée par journée, la plus récente d'abord ; les journées illisibles à la fin, par
     * texte. Dans une journée, les caisses par libellé (ordre naturel) puis code.
     */
    fun jours(lignes: List<RecetteCaisse>): List<JourneeRecettes> =
        lignes.groupBy { it.journee to (if (it.journee == null) it.journeeBrute else "") }
            .map { (cle, ls) ->
                JourneeRecettes(
                    journee = cle.first,
                    journeeBrute = ls.first().journeeBrute,
                    caisses = ls.sortedWith(
                        compareBy(ORDRE_NATUREL) { it: RecetteCaisse -> it.libelleCaisse }.thenBy { it.codeCaisse },
                    ),
                    total = totaux(ls),
                )
            }
            .sortedWith(
                compareBy<JourneeRecettes> { it.journee == null }
                    .thenByDescending { it.journee }
                    .thenBy { it.journeeBrute },
            )

    fun libelleCaisse(code: String, nom: String?): String =
        nom?.takeIf { it.isNotBlank() } ?: code.ifEmpty { LIBELLE_SANS_CODE }

    /** « du 15/10 au 21/10 », « le 21/10 » ; l'année n'est écrite que hors de l'année en cours. */
    fun descriptionPeriode(periode: PeriodeRecettes, aujourdhui: LocalDate): String {
        val avecAnnee = periode.du.year != aujourdhui.year || periode.au.year != aujourdhui.year
        val format = if (avecAnnee) FORMAT_COMPLET else FORMAT_COURT
        return if (periode.du == periode.au) "le ${format.format(periode.du)}"
        else "du ${format.format(periode.du)} au ${format.format(periode.au)}"
    }

    /** Ligne de contexte du bandeau : « du 15/10 au 21/10 · toutes les caisses ». */
    fun contexte(periode: PeriodeRecettes, caisse: CaisseRecettes?, aujourdhui: LocalDate): String =
        descriptionPeriode(periode, aujourdhui) + " · " + (caisse?.libelle ?: "toutes les caisses")

    /** En-tête d'une journée : « Aujourd'hui · mardi 21 octobre », « Lundi 20 octobre »… */
    fun libelleJour(jour: JourneeRecettes, aujourdhui: LocalDate): String {
        val date = jour.journee ?: return jour.journeeBrute.ifBlank { "Journée inconnue" }
        val texte = (if (date.year == aujourdhui.year) FORMAT_JOUR else FORMAT_JOUR_ANNEE).format(date)
        return when (date) {
            aujourdhui -> "Aujourd'hui · $texte"
            aujourdhui.minusDays(1) -> "Hier · $texte"
            else -> texte.replaceFirstChar { it.titlecase(Locale.FRENCH) }
        }
    }

    /** « Espèces 430 375 · Orange Money 9 500 » : les seuls moyens non nuls, sans l'unité. */
    fun detailMoyens(montants: Montants): String =
        MoyenPaiement.entries
            .filter { montants.de(it) != 0.0 }
            .joinToString(" · ") { "${it.libelle} ${FormatUtils.formatMontant(montants.de(it))}" }
            .ifEmpty { "Aucun encaissement" }

    /** « 12 recettes sur 7 journées » : ce que somme le total. */
    fun resumeSelection(selection: SelectionRecettes): String {
        val jours = selection.jours.size
        val lignes = selection.nbLignes
        return "$lignes ${if (lignes > 1) "recettes" else "recette"} sur $jours " +
            if (jours > 1) "journées" else "journée"
    }

    /** Toute réponse autre qu'un `200` lisible. */
    fun echec(resultat: ResultatReferentiel<*>): ResultatRecettes.Echec = when (resultat) {
        is ResultatReferentiel.CleRefusee -> ResultatRecettes.Echec(
            "Clé d'API refusée",
            "Vérifiez la clé dans Réglages › Connexion ; si elle est correcte, appelez le service " +
                "informatique." + detail(resultat.detail),
            reessayable = false,
        )
        is ResultatReferentiel.NonAutorise -> ResultatRecettes.Echec(
            "Consultation refusée",
            "Nirgescom refuse la consultation des recettes pour la clé de la tablette. Vérifiez la " +
                "clé ; si elle est correcte, appelez le service informatique." + detail(resultat.detail),
            reessayable = false,
        )
        // 422 : paramètre inconnu, au < du, date impossible. La période est contrôlée avant
        // l'appel ; si le serveur refuse quand même, son message dit lequel des champs.
        is ResultatReferentiel.ParametreRefuse -> ResultatRecettes.Echec(
            "Demande refusée par Nirgescom",
            "Nirgescom refuse la période ou la caisse demandée. Si le message ci-dessous ne " +
                "l'explique pas, l'application et le serveur ne sont plus à la même version : " +
                "prévenez le service informatique." + detail(resultat.detail),
            reessayable = false,
        )
        is ResultatReferentiel.ConfigurationServeur -> ResultatRecettes.Echec(
            "Serveur mal configuré",
            "Le serveur Nirgescom est mal configuré (vue des recettes ou droits de la base). Ni le " +
                "WiFi ni la tablette ne sont en cause, et réessayer ne servira à rien tant que le " +
                "serveur n'est pas corrigé : prévenez le service informatique." + detail(resultat.detail),
            reessayable = false,
        )
        is ResultatReferentiel.Indisponible -> ResultatRecettes.Echec(
            "Nirgescom indisponible",
            "Nirgescom ne joint pas sa base de données pour le moment. Réessayez dans quelques " +
                "minutes." + detail(resultat.detail),
            reessayable = true,
        )
        is ResultatReferentiel.Injoignable -> ResultatRecettes.Echec(
            "Serveur injoignable",
            "La consultation des recettes demande le WiFi de l'entrepôt. Vérifiez la connexion, " +
                "puis réessayez. La collecte n'en dépend pas." + detail(resultat.detail),
            reessayable = true,
        )
        is ResultatReferentiel.UrlInvalide -> ResultatRecettes.Echec(
            "Adresse du serveur illisible",
            resultat.detail,
            reessayable = false,
        )
        is ResultatReferentiel.ReponseInattendue -> reponseInattendue(resultat.code, resultat.detail)
        // Sans ETag envoyé, un 304 n'a pas de sens ; un Ok n'arrive pas ici.
        ResultatReferentiel.Inchange -> reponseInattendue(304, "")
        is ResultatReferentiel.Ok -> reponseInattendue(200, "Réponse illisible.")
    }

    private fun reponseInattendue(code: Int, texte: String) = ResultatRecettes.Echec(
        "Réponse inattendue",
        "Réponse inattendue du serveur. Réessayez ; si cela se reproduit, prévenez le service " +
            "informatique.\n\nCode $code." + (if (texte.isNotBlank()) " $texte" else ""),
        reessayable = true,
    )

    /**
     * Minuit UTC de [date], en millisecondes : l'unité du sélecteur de dates Material, qui compte
     * en UTC quel que soit le fuseau de la tablette.
     */
    fun millisUtc(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** Inverse de [millisUtc]. */
    fun dateUtc(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    /** Arrondi au centime, comme les `totaux` de l'API : les sommes de `Double` dérivent. */
    fun arrondir(valeur: Double): Double =
        if (!valeur.isFinite()) 0.0
        else BigDecimal(valeur.toString()).setScale(2, RoundingMode.HALF_UP).toDouble()

    /** Un montant `null` ou non fini compte pour zéro (SPEC §4.7 : `NULL` = 0). */
    private fun montant(valeur: Double?): Double = valeur?.takeIf { it.isFinite() } ?: 0.0

    private fun lireJournee(texte: String): LocalDate? = try {
        if (texte.isBlank()) null else LocalDate.parse(texte)
    } catch (e: DateTimeParseException) {
        null
    }

    private fun detail(texte: String): String = if (texte.isBlank()) "" else "\n\n$texte"
}
