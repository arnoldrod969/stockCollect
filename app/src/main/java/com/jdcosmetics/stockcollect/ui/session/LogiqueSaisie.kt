package com.jdcosmetics.stockcollect.ui.session

import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.domain.service.InventairePartage
import com.jdcosmetics.stockcollect.data.db.entity.libelleSession
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.service.ResultatSync
import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.util.FormatUtils
import java.math.BigDecimal

/**
 * Décisions pures de l'écran de saisie (TASK-25), testées en JVM (`LogiqueSaisieTest`) : ce que
 * défait un « Annuler », l'ordre d'affichage des lignes, les chiffres du bandeau.
 */

/**
 * Ce qu'il faut pour défaire **exactement** un ajout (scan +1, choix dans la recherche, ajout à
 * une pré-commande) : la ligne touchée, la quantité ajoutée, et si l'ajout l'a créée.
 */
data class AnnulationAjout(
    val idLigne: Long,
    /** [LigneCollecteEntity.cle] de la ligne touchée : le code, ou `odoo:<id>|<lot>`. */
    val cle: String,
    val quantiteAjoutee: Double,
    val ligneCreee: Boolean,
)

/** Ce que fait « Annuler » sur la ligne, telle qu'elle est au moment du geste. */
sealed class DecisionAnnulation {
    /** La ligne n'existait pas avant l'ajout et n'a pas bougé depuis : elle disparaît. */
    object Supprimer : DecisionAnnulation()

    /** Retrancher la quantité ajoutée, sans descendre sous zéro. */
    data class Remplacer(val quantite: Double) : DecisionAnnulation()

    /** La ligne n'existe plus (supprimée entre-temps) : rien à défaire. */
    object Rien : DecisionAnnulation()
}

/**
 * Une ligne créée par l'ajout n'est supprimée que si elle porte encore exactement la quantité
 * ajoutée : si le magasinier l'a recomptée ou corrigée entre-temps, la supprimer jetterait ce
 * travail ; on retranche alors seulement l'ajout annulé.
 */
fun decisionAnnulation(quantiteCourante: Double?, annulation: AnnulationAjout): DecisionAnnulation {
    if (quantiteCourante == null) return DecisionAnnulation.Rien
    val courante = BigDecimal(quantiteCourante.toString())
    val ajoutee = BigDecimal(annulation.quantiteAjoutee.toString())
    if (annulation.ligneCreee && courante.compareTo(ajoutee) == 0) return DecisionAnnulation.Supprimer
    val reste = (courante - ajoutee).max(BigDecimal.ZERO)
    return DecisionAnnulation.Remplacer(FormatUtils.normaliserQuantite(reste.toDouble()))
}

/**
 * Ordre d'affichage des lignes : les articles touchés en dernier par un scan ou un ajout en tête
 * ([recents], le plus récent d'abord), puis les autres de la plus récente à la plus ancienne. Une
 * correction au « − / + » ne déplace rien : la ligne qu'on est en train de corriger ne doit pas
 * fuir sous le doigt.
 */
fun ordonnerLignes(lignes: List<LigneCollecteEntity>, recents: List<String>): List<LigneCollecteEntity> {
    val rang = recents.withIndex().associate { (i, cle) -> cle to i }
    return lignes.sortedWith(
        compareBy<LigneCollecteEntity> { rang[it.cle] ?: Int.MAX_VALUE }
            .thenByDescending { it.dateSaisie }
            .thenByDescending { it.idLigne }
    )
}

/** [code] passe en tête de [recents], sans doublon, liste bornée à [max]. */
fun toucher(recents: List<String>, code: String, max: Int = 200): List<String> =
    (listOf(code) + recents.filter { it != code }).take(max)

/** Somme des quantités, en décimal (pas de dérive 0.1 + 0.2). */
fun totalUnites(lignes: List<LigneCollecteEntity>): Double =
    lignes.fold(BigDecimal.ZERO) { total, l -> total + BigDecimal(l.quantite.toString()) }.toDouble()

/**
 * Quantité pour le bandeau et les récapitulatifs : entière sans décimale (« 312 »), sinon à la
 * virgule française (« 1,25 ») — [FormatUtils.formatQuantiteAffichage], l'affichage de toute l'app.
 */
fun formatUnites(quantite: Double): String = FormatUtils.formatQuantiteAffichage(quantite)

/** Longueur au-delà de laquelle le nom du client est coupé dans le bandeau de la saisie. */
internal const val CLIENT_BANDEAU_MAX = 24

/**
 * `CMD-22020104-TAB01-20261021-0001` → `CMD-…-0001` : le compteur suffit à distinguer les
 * pré-commandes du jour dans le bandeau ; le numéro complet est affiché dans Détail et Fin de
 * session. Un texte sans tiret est rendu tel quel.
 */
fun numDocumentCourt(numDocument: String): String {
    val debut = numDocument.substringBefore('-', missingDelimiterValue = "")
    val fin = numDocument.substringAfterLast('-', missingDelimiterValue = "")
    if (debut.isEmpty() || fin.isEmpty() || numDocument.count { it == '-' } < 2) return numDocument
    return "$debut-…-$fin"
}

/** [texte] coupé à [max] caractères, « … » compris ; inchangé s'il tient. */
fun couperTexte(texte: String, max: Int): String {
    val propre = texte.trim()
    return if (propre.length <= max) propre else propre.take(max - 1).trimEnd() + "…"
}

/** « 1 article », « 47 articles » — l'accord au singulier compte, une ligne n'est pas rare. */
fun pluriel(nb: Int, singulier: String, pluriel: String = singulier + "s"): String =
    "$nb ${if (nb > 1) pluriel else singulier}"

/** Libellé « unité(s) » accordé à une quantité éventuellement décimale (en français, pluriel à partir de 2). */
fun libelleUnites(quantite: Double): String = if (quantite >= 2.0) "unités" else "unité"

/**
 * Le message d'un envoi réussi. Un renvoi après coupure n'insère rien de neuf et c'est
 * **normal** (contrat §4.2) : le dire évite qu'un « 0 ligne insérée » passe pour un échec.
 */
fun messageEnvoiReussi(resultat: ResultatSync.Ok, systeme: String = "Nirgescom"): String = when {
    resultat.inserees < 0 -> "Session envoyée à $systeme."
    resultat.ignorees > 0 && resultat.inserees == 0 ->
        "$systeme avait déjà reçu cette session : ${pluriel(resultat.ignorees, "ligne")} y " +
            "${if (resultat.ignorees > 1) "sont" else "est"} déjà. Rien à refaire."
    resultat.ignorees > 0 ->
        "Session envoyée à $systeme : ${pluriel(resultat.inserees, "ligne")} de plus, " +
            "${resultat.ignorees} y étai${if (resultat.ignorees > 1) "en" else ""}t déjà."
    else -> "Session envoyée à $systeme : ${pluriel(resultat.inserees, "ligne")} en tout."
}

/** Titre du dialogue d'abandon d'un brouillon (TASK-31). */
const val TITRE_ABANDON = "Abandonner ce brouillon ?"

/**
 * Texte du dialogue d'abandon : quoi (type, client et numéro d'une pré-commande), combien
 * d'articles, et ce qu'il advient — marqué abandonné, gardé dans l'historique, plus modifiable
 * ni envoyable.
 */
fun texteAbandon(session: SessionEntity, nbArticles: Int): String {
    val type = libelleSession(session)
    val quoi = if (session.typeOperation == TypeOperation.COMMANDE) {
        val client = session.nomClient?.takeIf { it.isNotBlank() }?.let { " de $it" }.orEmpty()
        val numero = session.numDocument?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        "$type$client$numero"
    } else {
        type
    }
    val articles = if (nbArticles > 1) "$nbArticles articles" else "$nbArticles article"
    return "$quoi · $articles.\n\nLe brouillon sera marqué abandonné et gardé dans l'historique. " +
        "Il ne pourra plus être modifié ni envoyé."
}

/**
 * Le mode d'un inventaire Odoo (TASK-33.4) : celui demandé, [ModeInventaire.PARTIEL] à défaut
 * (le défaut d'odoo-api, et celui d'un brouillon d'avant ce choix). `null` pour toute autre
 * session : ni Nirgescom ni une pré-commande n'ont de mode, et leur corps d'envoi n'en porte pas.
 */
fun modeSession(typeOperation: String, catalogue: String, demande: String?): String? =
    if (catalogue == Catalogue.ODOO && typeOperation == TypeOperation.INVENTAIRE) {
        demande?.takeIf { it == ModeInventaire.COMPLET } ?: ModeInventaire.PARTIEL
    } else {
        null
    }

/**
 * Rappel à la clôture d'un inventaire complet (TASK-33.4) : ce que la liste ne contient pas
 * passera à 0 dans Odoo. `null` pour tout autre mode : rien à rappeler.
 */
/**
 * Ce que dit une ligne d'inventaire partagé sur son envoi (TASK-34.2) : « Pas encore envoyé »,
 * « Envoyé », ou « Envoyé : 5 » quand la quantité a changé depuis — ce 5 est ce qu'Odoo a reçu.
 * `null` hors inventaire partagé.
 */
fun mentionEnvoi(ligne: LigneCollecteEntity, partage: Boolean): String? {
    if (!partage) return null
    val envoyee = ligne.quantiteEnvoyee ?: return "Pas encore envoyé"
    return if (envoyee == ligne.quantite) "Envoyé" else "Envoyé : ${FormatUtils.formatQuantiteAffichage(envoyee)}"
}

/**
 * Le bandeau d'un inventaire partagé : « En cours dans Odoo · 3 à envoyer · Emplacement ». L'état
 * et le reste à envoyer d'abord : le bandeau tient sur une ligne, et un nom d'emplacement long
 * (« WH/MAGASIN CENTRAL PF ») les aurait coupés — l'emplacement est aussi dans Détail.
 */
fun contextePartage(session: SessionEntity, nonTransmises: Int): String =
    listOfNotNull(
        InventairePartage.libelleEtat(session),
        when {
            // Fermé dans Odoo : plus rien ne part, ce qui reste n'est plus « à envoyer ».
            EtatOdoo.estClos(session.etatOdoo) -> if (nonTransmises > 0) "$nonTransmises non transmis" else null
            nonTransmises > 0 -> "$nonTransmises à envoyer"
            session.inventaireOdooId == null -> null
            // Rattachée dès sa création (TASK-34.3) : sans aucune ligne, rien n'a été « envoyé ».
            session.nbLignes == 0 -> "aucun comptage"
            else -> "tout est envoyé"
        },
        session.lieu?.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

fun avertissementInventaireComplet(session: SessionEntity?): String? {
    if (session?.modeInventaire != ModeInventaire.COMPLET) return null
    val ou = session.lieu?.takeIf { it.isNotBlank() }?.let { "dans $it " }.orEmpty()
    return "Inventaire complet : tout article en stock ${ou}qui n'est pas dans cette liste " +
        "passera à 0 quand l'inventaire sera validé dans Odoo."
}

/**
 * D'où viennent les lots proposés (TASK-33.4) : « Lots en stock dans WH/MAGASIN, selon Odoo,
 * lus le 30/11 12:20. » `null` sans date de lecture (catalogue d'avant la v7) : rien à affirmer.
 */
fun provenanceLots(luLe: String?, emplacement: String?): String? {
    if (luLe.isNullOrBlank()) return null
    val ou = emplacement?.takeIf { it.isNotBlank() }?.let { " dans $it" }.orEmpty()
    return "Lots en stock$ou, selon Odoo, lus le ${StockNirgescom.formatDate(luLe)}."
}

/**
 * Le stock ici d'un résultat de recherche Odoo (TASK-33.4) : « En stock ici : 12 », « Pas de
 * stock ici » (0), « Stock ici : -3 » (négatif, montré tel quel). `null` si inconnu.
 */
fun libelleStockOdoo(stock: Double?): String? = when {
    stock == null -> null
    stock > 0.0 -> "En stock ici : ${StockNirgescom.formatQuantite(stock)}"
    stock == 0.0 -> "Pas de stock ici"
    else -> "Stock ici : ${StockNirgescom.formatQuantite(stock)}"
}
