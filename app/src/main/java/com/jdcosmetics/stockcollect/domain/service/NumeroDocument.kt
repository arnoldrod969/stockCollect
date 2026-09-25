package com.jdcosmetics.stockcollect.domain.service

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

/**
 * Numéro de pré-commande `CMD-<MAGASIN>-<TABLETTE>-<yyyyMMdd>-<nnnn>` (SPEC §2.1).
 *
 * Fonctions pures, testées en JVM (`NumeroDocumentTest`). Le motif est celui de
 * `validation/document.py` de nirgescom-api (`MOTIF_NUM_DOCUMENT`), date réelle comprise : un numéro
 * qui n'y correspond pas vaut un `422`, et la session — clôturée — ne pourrait plus être corrigée.
 * D'où un refus **à la création**, quand l'utilisateur peut encore régler les Paramètres.
 *
 * Le préfixe `CMD-<MAGASIN>-<TABLETTE>-` est en plus comparé par l'API à celui de la clé d'API
 * (`403`) : magasin et tablette doivent être ceux que le service informatique a déclarés pour
 * cette clé.
 */
object NumeroDocument {

    /** `num_document varchar(50)` et `longueur_max=50` côté API. */
    const val LONGUEUR_MAX = 50

    /** Le compteur s'écrit sur 4 chiffres : au-delà, le motif de l'API ne l'accepte plus. */
    const val COMPTEUR_MAX = 9999

    private val MOTIF = Regex("^CMD-[A-Z0-9]+-[A-Z0-9]+-(\\d{8})-\\d{4}$")
    private val MOTIF_JETON = Regex("^[A-Z0-9]+$")

    /**
     * `uuuu` et non `yyyy` : en résolution stricte, `yyyy` est l'année « de l'ère » et exige une
     * ère pour valider une date. Locale.US : chiffres latins quelle que soit la langue de la
     * tablette, comme `DateUtils` pour le format machine.
     */
    private val FORMAT_DATE = DateTimeFormatter.ofPattern("uuuuMMdd", Locale.US)
        .withResolverStyle(ResolverStyle.STRICT)

    /** Ce que les réglages donneront dans le numéro : majuscules, sans espaces autour. */
    fun jeton(valeur: String): String = valeur.trim().uppercase(Locale.US)

    /**
     * Pourquoi les réglages ne permettent pas de numéroter une pré-commande, ou `null` s'ils le
     * permettent. Le message s'adresse au rayonniste : il dit quoi régler et où.
     */
    fun problemeReglages(codeMagasin: String, identifiantTablette: String): String? {
        val magasin = jeton(codeMagasin)
        val tablette = jeton(identifiantTablette)
        return when {
            magasin.isEmpty() ->
                "Aucun dépôt n'est réglé sur la tablette. Choisissez-le dans Paramètres."
            tablette.isEmpty() ->
                "L'identifiant de la tablette n'est pas réglé. Il entre dans le numéro de la " +
                    "pré-commande : saisissez-le dans Paramètres (celui que le service " +
                    "informatique a associé à la clé d'API, par exemple T2)."
            !MOTIF_JETON.matches(magasin) ->
                "Le code du dépôt « $codeMagasin » contient d'autres caractères que des lettres " +
                    "et des chiffres : Nirgescom refuserait le numéro de pré-commande. Appelez le " +
                    "service informatique."
            !MOTIF_JETON.matches(tablette) ->
                "L'identifiant de la tablette « $identifiantTablette » ne doit contenir que des " +
                    "lettres et des chiffres (par exemple T2) : corrigez-le dans Paramètres."
            formater(prefixe(magasin, tablette, LocalDate.of(2000, 1, 1)), 1).length > LONGUEUR_MAX ->
                "Le code du dépôt et l'identifiant de la tablette sont trop longs pour former un " +
                    "numéro de pré-commande ($LONGUEUR_MAX caractères au plus). Raccourcissez " +
                    "l'identifiant de la tablette dans Paramètres."
            else -> null
        }
    }

    /**
     * `CMD-<MAGASIN>-<TABLETTE>-<yyyyMMdd>-`, tiret final compris : c'est ce préfixe du jour qui
     * délimite la séquence du compteur. À n'appeler qu'après [problemeReglages].
     */
    fun prefixe(codeMagasin: String, identifiantTablette: String, jour: LocalDate): String =
        "CMD-${jeton(codeMagasin)}-${jeton(identifiantTablette)}-${FORMAT_DATE.format(jour)}-"

    /** Le compteur sur 4 chiffres, en chiffres latins. */
    fun formater(prefixe: String, compteur: Int): String =
        prefixe + String.format(Locale.US, "%04d", compteur)

    /**
     * Le compteur suivant, à partir du plus grand déjà attribué pour ce préfixe (`null` s'il n'y
     * en a aucun : premier numéro du jour). `null` si la séquence du jour est épuisée.
     */
    fun compteurSuivant(plusGrandExistant: Int?): Int? {
        val suivant = (plusGrandExistant ?: 0) + 1
        return suivant.takeIf { it in 1..COMPTEUR_MAX }
    }

    /** Ce que l'API accepte : motif, date du calendrier réelle et 50 caractères au plus. */
    fun estBienForme(numero: String): Boolean {
        if (numero.length > LONGUEUR_MAX) return false
        val date = MOTIF.matchEntire(numero)?.groupValues?.get(1) ?: return false
        return try {
            FORMAT_DATE.parse(date)
            true
        } catch (e: DateTimeParseException) {
            false
        }
    }
}
