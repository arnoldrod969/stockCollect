package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.remote.LigneStockDistante
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.data.remote.StockDistant
import java.time.LocalDateTime

/** Ce qu'on consulte : le stock d'un dépôt, ou un article dans tous les dépôts. */
enum class ModeStockEnLigne { DEPOT, ARTICLE }

/**
 * Une ligne de stock consultée en ligne, prête à afficher.
 *
 * En mode [ModeStockEnLigne.DEPOT], une ligne par article du dépôt interrogé ; en mode
 * [ModeStockEnLigne.ARTICLE], une ligne par dépôt pour l'article interrogé.
 *
 * @property nomProduit `nom_produit` de l'API, à défaut le nom du catalogue local, sinon `null`.
 * @property nomDepot nom du dépôt d'après le cache `magasins`, `null` s'il est inconnu ou vide.
 * @property quantite `null` = stock **inconnu** pour Nirgescom, jamais un zéro. Négative possible.
 * @property estDepotRegle la ligne concerne le dépôt réglé sur la tablette (à mettre en évidence).
 */
data class LigneStockEnLigne(
    val codeProduit: String,
    val nomProduit: String?,
    val codeMagasin: String,
    val nomDepot: String?,
    val quantite: Double?,
    val estDepotRegle: Boolean
) {
    /** Le nom du produit, ou son code faute de mieux. */
    val libelleProduit: String get() = nomProduit ?: codeProduit

    /** Le nom du dépôt, ou son code brut faute de mieux. */
    val libelleDepot: String get() = nomDepot ?: codeMagasin

    /** `12`, `-3`, `1.25` ou `inconnu`. */
    val quantiteTexte: String
        get() = quantite?.let { StockNirgescom.formatQuantite(it) } ?: StockEnLigne.QUANTITE_INCONNUE

    /** Zéro connu : masqué par défaut. Une quantité inconnue n'est **pas** un zéro. */
    val estZero: Boolean get() = quantite == 0.0
}

/**
 * Le résultat d'une consultation réussie et non vide.
 *
 * [toutes] contient toutes les lignes, zéros compris, déjà triées ; [visibles] applique le
 * masquage des zéros sans relire le serveur, pour qu'un interrupteur de l'écran suffise.
 *
 * @property code code interrogé (dépôt ou produit), tel qu'envoyé.
 * @property libelle nom de ce qui est interrogé : nom du dépôt (cache `magasins`) ou nom du
 *   produit (API, sinon catalogue), à défaut [code].
 * @property depotRegle en mode dépôt, le dépôt interrogé est celui réglé sur la tablette.
 * @property arreteLe date de lecture côté serveur (ISO sans fuseau), `null` si absente.
 * @property lignesIgnorees lignes sans code produit (mode dépôt) ou sans code dépôt (mode
 *   article), écartées.
 */
data class StockConsulte(
    val mode: ModeStockEnLigne,
    val code: String,
    val libelle: String,
    val depotRegle: Boolean,
    val toutes: List<LigneStockEnLigne>,
    val arreteLe: String?,
    val lignesIgnorees: Int
) {
    /** Nombre de lignes à zéro, masquées par défaut. */
    val nbZeros: Int get() = toutes.count { it.estZero }

    /** Les lignes à afficher : sans les zéros, sauf si [afficherZeros]. */
    fun visibles(afficherZeros: Boolean = false): List<LigneStockEnLigne> =
        if (afficherZeros) toutes else toutes.filterNot { it.estZero }

    /** Zéros masqués pour ce réglage de l'interrupteur (0 quand ils sont affichés). */
    fun zerosMasques(afficherZeros: Boolean = false): Int = if (afficherZeros) 0 else nbZeros

    /** « Stock Nirgescom arrêté le 25/09 14:20 », ou « Date du stock inconnue ». */
    fun descriptionDate(maintenant: LocalDateTime = LocalDateTime.now()): String =
        StockEnLigne.descriptionDate(arreteLe, maintenant)
}

/** Issue d'une consultation du stock en ligne. Rien n'est jamais écrit sur la tablette. */
sealed class ResultatStockEnLigne {
    data class Succes(val stock: StockConsulte) : ResultatStockEnLigne()

    /**
     * Nirgescom ne connaît aucun stock pour ce code (`200` à liste vide, SPEC §9 : code inconnu).
     * Ce n'est pas une erreur ; [message] le dit à l'opérateur.
     */
    data class Vide(
        val mode: ModeStockEnLigne,
        val code: String,
        val message: String,
        val arreteLe: String?
    ) : ResultatStockEnLigne()

    /** Rien n'a pu être lu ; [message] est destiné tel quel à l'opérateur. */
    data class Echec(val message: String) : ResultatStockEnLigne()

    /** Adresse du serveur ou clé d'API non réglée. Le dépôt, lui, n'est pas exigé. */
    data class NonConfigure(val message: String) : ResultatStockEnLigne()
}

/**
 * Décisions de la consultation du stock **en ligne** (TASK-23). Fonctions pures, testées en JVM :
 * le client décode et classe les codes HTTP, ce fichier décide, `StockEnLigneService` exécute.
 *
 * À la différence de la copie hors ligne ([StockNirgescom]) : n'importe quel dépôt, ou un article
 * dans tous les dépôts ; rien n'est gardé ; une ligne par dépôt × article, donc **aucun
 * dédoublonnage** par code produit (ne pas réutiliser [StockNirgescom.lignesStock]).
 *
 * Règles :
 * - quantité `null` = « inconnu », gardée et affichée comme telle, jamais un zéro ;
 * - zéros masqués par défaut (82 % des lignes d'un dépôt, SPEC §9), comptés, réaffichables ;
 * - liste vide = [ResultatStockEnLigne.Vide], distinct d'une erreur ;
 * - tri dépôt : nom du produit (sans nom en dernier) puis code ; tri article : quantité
 *   décroissante (inconnue en dernier) puis nom du dépôt puis code ;
 * - codes traités comme des textes opaques : ni casse, ni `trim` sur ce que renvoie l'API.
 */
object StockEnLigne {

    const val QUANTITE_INCONNUE = "inconnu"

    const val MESSAGE_VIDE_DEPOT = "Aucun stock connu pour ce dépôt dans Nirgescom."
    const val MESSAGE_VIDE_ARTICLE = "Aucun stock connu pour cet article dans Nirgescom."

    const val MESSAGE_ILLISIBLE =
        "Nirgescom a renvoyé des lignes de stock toutes incomplètes (code produit ou dépôt " +
            "absents). Prévenez le service informatique."

    const val MESSAGE_NON_CONFIGURE =
        "Réglez l'adresse du serveur et la clé d'API dans Paramètres pour consulter le stock " +
            "Nirgescom."

    const val MESSAGE_CODE_DEPOT_VIDE = "Choisissez un dépôt à consulter."
    const val MESSAGE_CODE_ARTICLE_VIDE = "Indiquez le code de l'article à consulter."

    /**
     * Le code à envoyer, ou `null` s'il est vide. Les blancs autour d'une saisie sont retirés ;
     * un code vide n'est jamais envoyé (la route sans filtre renverrait ~42 000 lignes).
     */
    fun codeAInterroger(code: String): String? = code.trim().takeIf { it.isNotEmpty() }

    /** Codes produit des lignes sans `nom_produit`, dont le nom est à chercher au catalogue. */
    fun codesSansNom(lignes: List<LigneStockDistante>): List<String> =
        lignes.asSequence()
            .filter { it.nomProduit.isNullOrBlank() }
            .mapNotNull { it.codeProduit?.takeIf { c -> c.isNotEmpty() } }
            .distinct()
            .toList()

    /**
     * Stock du dépôt [codeMagasin].
     *
     * @param nomDepot nom du dépôt d'après le cache `magasins`, `null` si inconnu.
     * @param magasinRegle code du dépôt réglé sur la tablette (`""` si aucun).
     * @param nomsCatalogue code produit → nom du catalogue local, repli de `nom_produit`.
     */
    fun depot(
        codeMagasin: String,
        nomDepot: String?,
        magasinRegle: String,
        distant: StockDistant,
        nomsCatalogue: Map<String, String>
    ): ResultatStockEnLigne {
        val arreteLe = distant.arreteLe?.takeIf { it.isNotBlank() }
        if (distant.lignes.isEmpty()) {
            return ResultatStockEnLigne.Vide(ModeStockEnLigne.DEPOT, codeMagasin, MESSAGE_VIDE_DEPOT, arreteLe)
        }
        val estRegle = estDepotRegle(codeMagasin, magasinRegle)
        val nomDepotPropre = nomDepot?.takeIf { it.isNotBlank() }
        var ignorees = 0
        val lignes = ArrayList<LigneStockEnLigne>(distant.lignes.size)
        for (ligne in distant.lignes) {
            val code = ligne.codeProduit
            if (code.isNullOrEmpty()) {
                ignorees++
                continue
            }
            lignes += LigneStockEnLigne(
                codeProduit = code,
                nomProduit = nomProduit(ligne.nomProduit, nomsCatalogue[code]),
                codeMagasin = codeMagasin,
                nomDepot = nomDepotPropre,
                quantite = quantite(ligne.quantite),
                estDepotRegle = estRegle
            )
        }
        if (lignes.isEmpty()) return ResultatStockEnLigne.Echec(MESSAGE_ILLISIBLE)
        return ResultatStockEnLigne.Succes(
            StockConsulte(
                mode = ModeStockEnLigne.DEPOT,
                code = codeMagasin,
                libelle = nomDepotPropre ?: codeMagasin,
                depotRegle = estRegle,
                toutes = lignes.sortedWith(ORDRE_DEPOT),
                arreteLe = arreteLe,
                lignesIgnorees = ignorees
            )
        )
    }

    /**
     * L'article [codeProduit] dans tous les dépôts.
     *
     * @param nomCatalogue nom de l'article au catalogue local, repli de `nom_produit`.
     * @param nomsDepots code dépôt → nom (cache `magasins`) ; un dépôt absent garde son code brut.
     */
    fun article(
        codeProduit: String,
        nomCatalogue: String?,
        magasinRegle: String,
        distant: StockDistant,
        nomsDepots: Map<String, String?>
    ): ResultatStockEnLigne {
        val arreteLe = distant.arreteLe?.takeIf { it.isNotBlank() }
        if (distant.lignes.isEmpty()) {
            return ResultatStockEnLigne.Vide(ModeStockEnLigne.ARTICLE, codeProduit, MESSAGE_VIDE_ARTICLE, arreteLe)
        }
        // Le nom vient de la première ligne qui en porte un : c'est le même article partout.
        val nom = nomProduit(
            distant.lignes.firstNotNullOfOrNull { it.nomProduit?.takeIf { n -> n.isNotBlank() } },
            nomCatalogue
        )
        var ignorees = 0
        val lignes = ArrayList<LigneStockEnLigne>(distant.lignes.size)
        for (ligne in distant.lignes) {
            val depot = ligne.codeMagasin
            if (depot.isNullOrEmpty()) {
                ignorees++
                continue
            }
            lignes += LigneStockEnLigne(
                codeProduit = ligne.codeProduit?.takeIf { it.isNotEmpty() } ?: codeProduit,
                nomProduit = nom,
                codeMagasin = depot,
                nomDepot = nomsDepots[depot]?.takeIf { it.isNotBlank() },
                quantite = quantite(ligne.quantite),
                estDepotRegle = estDepotRegle(depot, magasinRegle)
            )
        }
        if (lignes.isEmpty()) return ResultatStockEnLigne.Echec(MESSAGE_ILLISIBLE)
        return ResultatStockEnLigne.Succes(
            StockConsulte(
                mode = ModeStockEnLigne.ARTICLE,
                code = codeProduit,
                libelle = nom ?: codeProduit,
                depotRegle = false,
                toutes = lignes.sortedWith(ORDRE_ARTICLE),
                arreteLe = arreteLe,
                lignesIgnorees = ignorees
            )
        )
    }

    /**
     * Le nom d'un article d'après sa consultation dans tous les dépôts, ou `null` (échec, vide,
     * aucun nom). Sert à la fiche d'un article absent du catalogue de la tablette (TASK-30) :
     * ouverte depuis une ligne « Autre dépôt », elle n'a que le code produit.
     */
    fun nomArticle(resultat: ResultatStockEnLigne): String? {
        val stock = (resultat as? ResultatStockEnLigne.Succes)?.stock ?: return null
        if (stock.mode != ModeStockEnLigne.ARTICLE) return null
        return stock.toutes.firstNotNullOfOrNull { it.nomProduit?.takeIf { n -> n.isNotBlank() } }
    }

    /** Toute réponse autre qu'un `200` lisible. */
    fun echec(resultat: ResultatReferentiel<*>): ResultatStockEnLigne.Echec =
        ResultatStockEnLigne.Echec(messageEchec(resultat))

    /**
     * Comme [StockNirgescom.messageEchec], sauf là où ce dernier parle du dépôt réglé : la clé ne
     * restreint pas `/stock`, le dépôt réglé n'y est pour rien.
     */
    fun messageEchec(resultat: ResultatReferentiel<*>): String = when (resultat) {
        is ResultatReferentiel.NonAutorise ->
            "Nirgescom refuse cette consultation pour la clé de la tablette. Vérifiez la clé dans " +
                "Paramètres ; si elle est correcte, appelez le service informatique." +
                detail(resultat.detail)
        is ResultatReferentiel.Injoignable ->
            "Serveur injoignable : la consultation du stock demande le WiFi de l'entrepôt. " +
                "Vérifiez la connexion, puis réessayez. La collecte n'en dépend pas." +
                detail(resultat.detail)
        // Sans ETag envoyé, un 304 n'a pas de sens : réponse inattendue.
        ResultatReferentiel.Inchange ->
            StockNirgescom.messageEchec(ResultatReferentiel.ReponseInattendue(304, ""))
        is ResultatReferentiel.Ok ->
            StockNirgescom.messageEchec(ResultatReferentiel.ReponseInattendue(200, "Réponse illisible."))
        else -> StockNirgescom.messageEchec(resultat)
    }

    fun descriptionDate(arreteLe: String?, maintenant: LocalDateTime = LocalDateTime.now()): String =
        if (arreteLe.isNullOrBlank()) "Date du stock inconnue"
        else "Stock Nirgescom arrêté le ${StockNirgescom.formatDate(arreteLe, maintenant)}"

    fun estDepotRegle(codeMagasin: String, magasinRegle: String): Boolean =
        magasinRegle.isNotBlank() && codeMagasin == magasinRegle

    private fun nomProduit(nomApi: String?, nomCatalogue: String?): String? =
        nomApi?.takeIf { it.isNotBlank() } ?: nomCatalogue?.takeIf { it.isNotBlank() }

    /** Un nombre non fini n'est pas une quantité : inconnu, pas zéro. */
    private fun quantite(q: Double?): Double? = q?.takeIf { !it.isNaN() && !it.isInfinite() }

    private fun detail(texte: String): String = if (texte.isBlank()) "" else "\n\n$texte"

    private val ORDRE_DEPOT: Comparator<LigneStockEnLigne> =
        compareBy<LigneStockEnLigne> { it.nomProduit == null }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.nomProduit.orEmpty() }
            .thenBy { it.codeProduit }

    private val ORDRE_ARTICLE: Comparator<LigneStockEnLigne> =
        compareBy<LigneStockEnLigne> { it.quantite == null }
            .thenByDescending { it.quantite ?: 0.0 }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.libelleDepot }
            .thenBy { it.codeMagasin }
}
