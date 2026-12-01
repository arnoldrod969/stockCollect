package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.StockEntity
import com.jdcosmetics.stockcollect.data.remote.LigneStockDistante
import com.jdcosmetics.stockcollect.data.remote.ResultatReferentiel
import com.jdcosmetics.stockcollect.data.remote.StockDistant
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.util.FormatUtils
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Ce qu'il faut faire d'une réponse de `GET /stock?magasin=`. */
sealed class SuiteStock {
    /** `304` : la copie locale est exactement celle du serveur. Succès, rien à écrire. */
    object DejaAJour : SuiteStock()

    /**
     * Remplacer toute la table `stock` par [stock]. [etag] et [arreteLe] ne sont à retenir
     * qu'**après** l'écriture. [lignesIgnorees] : lignes sans code produit ou sans quantité,
     * laissées de côté (l'article affichera « stock inconnu », pas zéro).
     */
    data class Remplacer(
        val stock: List<StockEntity>,
        val arreteLe: String?,
        val etag: String?,
        val lignesIgnorees: Int
    ) : SuiteStock()

    /** Réponse vide (ou entièrement inexploitable) : **rien n'est effacé**. [raison] pour l'opérateur. */
    data class Conserver(val raison: String) : SuiteStock()

    /** Rien n'est écrit ; [message] est destiné tel quel à l'opérateur. */
    data class Echec(val message: String) : SuiteStock()
}

/** Ce que la tablette sait du stock d'un article, prêt à afficher. */
sealed class InfoStock {
    /** [au] : date de référence ISO de la copie (voir [StockNirgescom.dateReference]), `""` si inconnue. */
    data class Connu(val quantite: Double, val au: String) : InfoStock()

    /** Pas de copie valable pour le dépôt réglé, ou pas de ligne pour cet article. */
    object Inconnu : InfoStock()
}

/**
 * État de la copie locale du stock, pour l'écran Stock.
 *
 * @property valide la copie vient du dépôt réglé et n'est pas vide : elle peut s'afficher.
 * @property magasinCopie code du dépôt dont vient la copie (`""` : jamais téléchargée).
 */
data class EtatStock(
    val nbLignes: Int,
    val arreteLe: String,
    val verifieLe: String,
    val magasinCopie: String,
    val valide: Boolean
) {
    /** Date à afficher comme âge de la copie ([StockNirgescom.dateReference]). */
    val dateReference: String get() = StockNirgescom.dateReference(arreteLe, verifieLe)
}

/**
 * Décisions du stock Nirgescom hors ligne (TASK-20). Fonctions pures, testées en JVM : le client
 * décode et classe les codes HTTP (`ReponsesNirgescom`), ce fichier décide,
 * `StockNirgescomService` exécute.
 *
 * Règles retenues :
 * - **réponse vide = rien n'est effacé.** SPEC §9 : un `code_magasin` inconnu de Nirgescom donne
 *   un `200` vide, pas une erreur ; et la vue garde les articles à zéro (82 % des lignes), donc un
 *   vrai dépôt n'est jamais vide. Vider la copie sur cette réponse effacerait un stock valable
 *   pour cause de réglage erroné. L'opérateur est prévenu, la copie existante est gardée ;
 * - **dépôt changé = copie hors d'usage.** La copie retient le dépôt dont elle vient
 *   (`ParametresSync.stockMagasinCode`). Si le dépôt réglé diffère, elle n'est plus affichée
 *   (stock inconnu partout) et son `ETag` n'est plus rejoué ; le prochain téléchargement la
 *   remplace. Elle n'est pas effacée à la volée : rien ne s'écrit pendant une simple lecture ;
 * - **`304` = « vérifié à jour ».** Rien n'est réécrit, mais l'heure du contrôle
 *   (`stockVerifieLe`, horloge de la tablette) est retenue : Nirgescom vient de confirmer que la
 *   copie est encore exacte, l'âge affiché le reflète ([dateReference]).
 * - quantités négatives gardées telles quelles ; ligne sans code ou sans quantité ignorée et
 *   comptée (stock « inconnu » pour l'article, jamais un zéro inventé).
 */
object StockNirgescom {

    const val MESSAGE_A_JOUR =
        "Le stock est déjà à jour : rien n'a changé dans Nirgescom depuis le dernier téléchargement."

    /** SPEC §9 : cause la plus fréquente d'une réponse vide, un code dépôt inconnu du serveur. */
    const val MESSAGE_VIDE =
        "Nirgescom ne renvoie aucune ligne de stock pour le dépôt réglé sur cette tablette. " +
            "Vérifiez le dépôt dans Paramètres ; s'il est juste, prévenez le service informatique."

    const val MESSAGE_ILLISIBLE =
        "Nirgescom a renvoyé des lignes de stock toutes incomplètes (code produit ou quantité " +
            "absents). Prévenez le service informatique."

    private val formatCourt = DateTimeFormatter.ofPattern("dd/MM HH:mm")
    private val formatLong = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    /**
     * Les lignes à écrire, et le nombre de lignes ignorées. Un code produit est gardé tel quel
     * (texte opaque, ni `trim` ni casse) ; en cas de doublon, la dernière ligne l'emporte — ce
     * qui n'arrive pas pour un seul dépôt, la vue étant à une ligne par article × dépôt.
     */
    fun lignesStock(lignes: List<LigneStockDistante>): Pair<List<StockEntity>, Int> {
        val retenues = LinkedHashMap<String, StockEntity>()
        var ignorees = 0
        for (ligne in lignes) {
            val code = ligne.codeProduit
            val quantite = ligne.quantite
            if (code.isNullOrEmpty() || quantite == null || quantite.isNaN() || quantite.isInfinite()) {
                ignorees++
            } else {
                retenues[code] = StockEntity(code, quantite)
            }
        }
        return retenues.values.toList() to ignorees
    }

    fun suiteStock(resultat: ResultatReferentiel<StockDistant>): SuiteStock = when (resultat) {
        is ResultatReferentiel.Ok -> {
            val (stock, ignorees) = lignesStock(resultat.donnees.lignes)
            when {
                resultat.donnees.lignes.isEmpty() -> SuiteStock.Conserver(MESSAGE_VIDE)
                stock.isEmpty() -> SuiteStock.Conserver(MESSAGE_ILLISIBLE)
                else -> SuiteStock.Remplacer(
                    stock,
                    resultat.donnees.arreteLe?.takeIf { it.isNotBlank() },
                    resultat.etag,
                    ignorees
                )
            }
        }
        ResultatReferentiel.Inchange -> SuiteStock.DejaAJour
        else -> SuiteStock.Echec(messageEchec(resultat))
    }

    /** La copie locale vaut pour le dépôt réglé seulement si elle vient de ce dépôt-là. */
    fun copieValide(magasinRegle: String, magasinCopie: String): Boolean =
        magasinRegle.isNotBlank() && magasinRegle == magasinCopie

    /**
     * L'`ETag` à envoyer en `If-None-Match`, ou `""`. Rejoué seulement si la table n'est pas vide
     * **et** vient du dépôt réglé : un `304` doit vouloir dire « la tablette a déjà exactement
     * cette version ».
     */
    fun etagARejouer(nbLignesLocales: Int, magasinRegle: String, magasinCopie: String, etag: String): String =
        if (nbLignesLocales > 0 && copieValide(magasinRegle, magasinCopie)) etag else ""

    /**
     * Date de référence de la copie : la plus récente entre `arrete_le` (serveur) et le dernier
     * `304` (tablette). Les deux sont en ISO sans fuseau, comparables comme textes.
     */
    fun dateReference(arreteLe: String, verifieLe: String): String =
        if (verifieLe > arreteLe) verifieLe else arreteLe

    /**
     * Une date ISO pour l'affichage court : `25/09 14:20`, l'année ajoutée si ce n'est pas celle
     * de [maintenant]. Un texte illisible est rendu tel quel.
     */
    fun formatDate(iso: String, maintenant: LocalDateTime = LocalDateTime.now()): String {
        val date = DateUtils.parseIso(iso) ?: return iso
        return if (date.year == maintenant.year) formatCourt.format(date) else formatLong.format(date)
    }

    /**
     * Quantité de stock **à l'écran** : entière sans décimale (`12`, `-3`), sinon à la virgule
     * française (`1,25`), comme toute quantité affichée ([FormatUtils.formatQuantiteAffichage]).
     * Jamais envoyée ni exportée.
     */
    fun formatQuantite(quantite: Double): String = FormatUtils.formatQuantiteAffichage(quantite)

    /** « Stock Nirgescom : 12 (au 25/09 14:20) » ou « Stock inconnu ». */
    fun libelle(info: InfoStock, maintenant: LocalDateTime = LocalDateTime.now()): String = when (info) {
        is InfoStock.Connu ->
            "Stock Nirgescom : ${formatQuantite(info.quantite)}" +
                if (info.au.isBlank()) "" else " (au ${formatDate(info.au, maintenant)})"
        InfoStock.Inconnu -> "Stock inconnu"
    }

    /**
     * « Stock 12 » ou « Stock inconnu », sans la date : sur chaque ligne de la saisie, la date
     * (la même pour toutes, celle de la copie) est dite une seule fois au-dessus de la liste.
     */
    fun libelleCourt(info: InfoStock): String = when (info) {
        is InfoStock.Connu -> "Stock ${formatQuantite(info.quantite)}"
        InfoStock.Inconnu -> "Stock inconnu"
    }

    /**
     * « Stock Nirgescom au 25/09 14:20 » pour les stocks connus de [infos] (la date la plus
     * récente), `null` s'il n'y en a aucun ou qu'aucune date n'est connue.
     */
    fun libelleDateCopie(infos: Collection<InfoStock>, maintenant: LocalDateTime = LocalDateTime.now()): String? =
        infos.filterIsInstance<InfoStock.Connu>()
            .map { it.au }
            .filter { it.isNotBlank() }
            .maxOrNull()
            ?.let { "Stock Nirgescom au ${formatDate(it, maintenant)}" }

    /**
     * Âge de la copie pour l'écran Stock et l'accueil : « Arrêté le 25/09 14:20 », « jamais
     * téléchargé », ou l'avertissement d'une copie venue d'un autre dépôt.
     */
    fun descriptionCopie(etat: EtatStock, maintenant: LocalDateTime = LocalDateTime.now()): String =
        when {
            etat.nbLignes == 0 -> "Stock jamais téléchargé"
            !etat.valide ->
                "Le stock enregistré vient d'un autre dépôt (code ${etat.magasinCopie.ifBlank { "?" }}) : " +
                    "il n'est pas affiché. Mettez-le à jour pour le dépôt réglé."
            else -> buildString {
                append(
                    if (etat.arreteLe.isBlank()) "Date du stock inconnue"
                    else "Arrêté le ${formatDate(etat.arreteLe, maintenant)}"
                )
                if (etat.verifieLe.isNotBlank() && etat.verifieLe > etat.arreteLe) {
                    append(" · vérifié à jour le ${formatDate(etat.verifieLe, maintenant)}")
                }
            }
        }

    /** Message d'une mise à jour qui n'a rien écrit : la raison, puis ce que garde la tablette. */
    fun messageConserve(raison: String, dateCopie: String?, maintenant: LocalDateTime = LocalDateTime.now()): String =
        raison + "\n\n" + if (dateCopie.isNullOrBlank()) {
            "Aucun stock n'est enregistré sur la tablette pour ce dépôt."
        } else {
            "Le stock déjà enregistré (au ${formatDate(dateCopie, maintenant)}) est conservé."
        }

    /** Sur le modèle de `ImportNirgescom.messageEchec` : chaque cas dit qui peut agir. */
    fun messageEchec(resultat: ResultatReferentiel<*>): String = when (resultat) {
        is ResultatReferentiel.CleRefusee ->
            "Clé d'API refusée par Nirgescom. Vérifiez la clé dans Paramètres ; si elle est " +
                "correcte, appelez le service informatique." + detail(resultat.detail)
        is ResultatReferentiel.NonAutorise ->
            "Nirgescom refuse cette consultation pour la clé de la tablette. Vérifiez la clé et " +
                "le dépôt dans Paramètres." + detail(resultat.detail)
        is ResultatReferentiel.ParametreRefuse ->
            "Nirgescom ne reconnaît pas la demande de la tablette : l'application et le serveur " +
                "ne sont plus à la même version. Prévenez le service informatique." +
                detail(resultat.detail)
        is ResultatReferentiel.ConfigurationServeur ->
            "Le serveur Nirgescom est mal configuré (clé d'API ou base de données côté " +
                "serveur). Ni le WiFi ni la tablette ne sont en cause, et réessayer ne servira à " +
                "rien tant que le serveur n'est pas corrigé : prévenez le service informatique." +
                detail(resultat.detail)
        is ResultatReferentiel.Indisponible ->
            "Nirgescom ne joint pas sa base de données pour le moment. Réessayez dans quelques " +
                "minutes." + detail(resultat.detail)
        is ResultatReferentiel.Injoignable ->
            "Serveur injoignable. Vérifiez que la tablette est sur le WiFi de l'entrepôt, puis " +
                "réessayez. La collecte n'en dépend pas." + detail(resultat.detail)
        is ResultatReferentiel.UrlInvalide -> resultat.detail
        is ResultatReferentiel.ReponseInattendue ->
            "Réponse inattendue du serveur. Réessayez ; si cela se reproduit, prévenez le " +
                "service informatique.\n\nCode ${resultat.code}." +
                (if (resultat.detail.isNotBlank()) " ${resultat.detail}" else "")
        is ResultatReferentiel.Ok, ResultatReferentiel.Inchange -> "Aucune erreur."
    }

    private fun detail(texte: String): String = if (texte.isBlank()) "" else "\n\n$texte"
}
