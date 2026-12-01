package com.jdcosmetics.stockcollect.data.remote

import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo

/** L'inventaire partagé d'un emplacement, tel qu'odoo-api le décrit (`inventaire`, TASK-34). */
data class InventaireDistant(
    /** L'id du document Odoo (`stock.inventory`). */
    val id: Long,
    val nom: String?,
    val mode: String?,
    /** [EtatOdoo] : `EN_COURS`, `VALIDE` ou `ANNULE`. */
    val etat: String,
    val emplacementId: Long?,
    val emplacement: String?,
    val ouvertPar: String?,
    val ouvertLe: String?,
    /** Qui y compte déjà (`participants[].utilisateur`, ou la tablette à défaut), sans doublon. */
    val participants: List<String> = emptyList(),
    /** Inventaire complet : où en est la pose des lignes du document (TASK-34.7) ; null sinon. */
    val preparation: PreparationDocument? = null,
    /** Un document ouvert dans Odoo web, que les tablettes ont rejoint (TASK-35). */
    val rejoint: Boolean = false,
    /** `STOCK`, `ZERO` ou null (partiel, ou serveur d'avant TASK-35). */
    val preremplissage: String? = null,
)

/**
 * Un document d'inventaire ouvert dans Odoo sur l'emplacement, hors de StockCollect (TASK-35) :
 * odoo-api dit s'il peut être rejoint, et sinon pourquoi.
 */
data class DocumentOdooOuvert(
    val id: Long,
    val nom: String,
    /** `EN_COURS` ou `BROUILLON`. */
    val etat: String? = null,
    val creePar: String? = null,
    val creeLe: String? = null,
    val mode: String? = null,
    val preremplissage: String? = null,
    val rejoignable: Boolean = false,
    val raison: String? = null,
    /**
     * Le serveur sait le dire (TASK-35) : un serveur plus ancien ne rend que l'id et le nom, ne
     * sait pas rejoindre, et ne bloque pas la création — le document est alors seulement signalé.
     */
    val connu: Boolean = false,
)

/**
 * La préparation du document d'un inventaire complet (TASK-34.7) : odoo-api pose les lignes en
 * stock à la création, puis toutes les autres (comme Odoo, ~6 400 sur MAGASIN CENTRAL PF) en
 * arrière-plan, en ~2 min.
 */
data class PreparationDocument(
    val lignesAttendues: Int?,
    val lignesPosees: Int,
    val finie: Boolean,
)

/**
 * Une ligne du document Odoo, telle qu'odoo-api la décrit (`lignes[]`, TASK-34.4) : On Hand,
 * compté, écart, total des tablettes, part de la session, conflit éventuel.
 */
data class LigneDocument(
    val idProduitOdoo: Long,
    val produit: String?,
    val codeProduit: String?,
    val lot: String?,
    val emplacementId: Long?,
    val theorique: Double?,
    /** Le nom de l'emplacement de la ligne (un sous-emplacement possible, TASK-34.8). */
    val emplacement: String? = null,
    val compte: Double?,
    val ecart: Double?,
    val compteTablettes: Double?,
    val part: Double?,
    val prefill: Boolean,
    val conflit: ConflitLigne?,
    /** La valeur d'Odoo web gardée par le choix « additionner » (TASK-35) ; null sinon. */
    val baseOdoo: Double? = null,
)

/** Pourquoi une ligne est en conflit avec Odoo web, et ce que chacun y a mis. */
data class ConflitLigne(
    /** `ajoutee_dans_odoo`, `modifiee_dans_odoo`, `supprimee_dans_odoo`, `comptage_change_apres_choix`. */
    val nature: String,
    val valeurOdoo: Double?,
    val valeurTablettes: Double?,
    val modifiePar: String?,
    val modifieLe: String?,
)

/** Un article qu'odoo-api n'a pas su rattacher à un produit (et un lot) d'Odoo : hors de la part. */
data class ErreurComptage(
    val idProduitOdoo: Long?,
    val codeProduit: String?,
    val lot: String?,
    val message: String,
)

/**
 * Ce que les routes `/api/inventaires` ont répondu, du point de vue de la tablette.
 *
 * [Clos] est à part : ce n'est pas une panne, c'est l'état du document — validé ou annulé dans
 * Odoo, il ne reçoit plus rien, et la session doit suivre.
 */
sealed class ResultatInventaire {
    /** `rejoint` : la création a trouvé un inventaire déjà en cours (409), qui est rendu. */
    data class Ok(
        val inventaire: InventaireDistant,
        val erreurs: List<ErreurComptage> = emptyList(),
        val rejoint: Boolean = false,
        /** Les lignes du document (envoi, relecture, conflit) ; null quand la route n'en rend pas. */
        val lignes: List<LigneDocument>? = null,
    ) : ResultatInventaire()

    data class Clos(val etat: String, val detail: String) : ResultatInventaire()

    /** `409` sans état clos : la session appartient à un autre inventaire, ou a pris l'ancien envoi. */
    data class Conflit(val detail: String) : ResultatInventaire()

    /**
     * `409` à la création (TASK-35) : un document est ouvert dans Odoo sur l'emplacement, ou celui
     * demandé ne peut pas être rejoint. Rien n'a été créé ; [documents] dit lesquels rejoindre.
     */
    data class DocumentsOuverts(val detail: String, val documents: List<DocumentOdooOuvert>) : ResultatInventaire()

    /** `403` : l'emplacement n'est pas autorisé pour ce compte. */
    data class NonAutorise(val detail: String) : ResultatInventaire()

    /** `404` : odoo-api ne connaît pas cet inventaire (sa base a été remise à zéro). */
    data class Inconnu(val detail: String) : ResultatInventaire()

    data class Invalide(val detail: String) : ResultatInventaire()
    data class CleRefusee(val detail: String) : ResultatInventaire()
    data class ConfigurationServeur(val detail: String) : ResultatInventaire()
    data class Indisponible(val detail: String) : ResultatInventaire()
    data class Injoignable(val detail: String) : ResultatInventaire()
    data class UrlInvalide(val detail: String) : ResultatInventaire()
    data class ReponseInattendue(val code: Int, val detail: String) : ResultatInventaire()
}

/**
 * Ce que `GET /inventaires?emplacement=` a répondu (TASK-34.3) : l'inventaire StockCollect en cours
 * sur l'emplacement, ou aucun ; [autres] nomme les autres documents Odoo ouverts sur l'emplacement
 * (tenus par l'IT, signalés mais jamais touchés).
 */
sealed class ConsultationEmplacement {
    data class Libre(val autres: List<DocumentOdooOuvert> = emptyList()) : ConsultationEmplacement()
    data class EnCours(val inventaire: InventaireDistant, val autres: List<DocumentOdooOuvert> = emptyList()) :
        ConsultationEmplacement()

    /** Rien de lisible : le refus, la panne ou l'absence de réseau, à expliquer. */
    data class Echec(val resultat: ResultatInventaire) : ConsultationEmplacement()
}

/**
 * Ce que veut dire chaque réponse des routes d'inventaire partagé (odoo-api, TASK-34.1) :
 * fonctions pures, testées en JVM ; [InventairesOdooClient] ne fait que les E/S et le décodage.
 */
object ReponsesInventaires {

    const val CHEMIN = "/api/inventaires"

    fun cheminInventaire(id: Long, sessionId: String? = null): String =
        "$CHEMIN/$id" + (sessionId?.let { "?session_id=$it" } ?: "")

    fun cheminSession(id: Long, sessionId: String): String = "$CHEMIN/$id/sessions/$sessionId"

    fun cheminConflits(id: Long): String = "$CHEMIN/$id/conflits"

    const val CHOIX_GARDER_ODOO = "garder_odoo"
    const val CHOIX_ECRIRE_COMPTAGE = "ecrire_comptage"

    /** Odoo reçoit sa valeur (saisie dans Odoo web) + le total des tablettes (TASK-35). */
    const val CHOIX_ADDITIONNER = "additionner"

    /** `emplacement` est le seul paramètre de la route : tout autre lui vaut un `422`. */
    fun cheminEmplacement(emplacementId: Long): String = "$CHEMIN?emplacement=$emplacementId"

    /**
     * `GET /inventaires?emplacement=` : un `200` sans inventaire, ou avec un inventaire déjà clos
     * (relu entre-temps), laisse la place libre ; tout autre code se lit comme les autres routes.
     */
    fun emplacement(
        code: Int,
        detail: DetailApi?,
        inventaire: InventaireDistant?,
        autres: List<DocumentOdooOuvert>,
    ): ConsultationEmplacement = when {
        code != 200 -> ConsultationEmplacement.Echec(resultat(code, detail, inventaire, null))
        inventaire == null || EtatOdoo.estClos(inventaire.etat) -> ConsultationEmplacement.Libre(autres)
        else -> ConsultationEmplacement.EnCours(inventaire, autres)
    }

    /**
     * @param inventaire l'objet `inventaire` du corps, s'il y en a un et qu'il se lit.
     * @param etatRefus le champ `etat` d'un `409` (document clos), `null` sinon.
     */
    fun resultat(
        code: Int,
        detail: DetailApi?,
        inventaire: InventaireDistant?,
        etatRefus: String?,
        erreurs: List<ErreurComptage> = emptyList(),
        lignes: List<LigneDocument>? = null,
        /** `autres_documents` d'un `409` de création (TASK-35) ; null s'il n'y en a pas. */
        documents: List<DocumentOdooOuvert>? = null,
    ): ResultatInventaire {
        val texte = ReponsesNirgescom.message(detail)
        return when (code) {
            200, 201 -> if (inventaire != null) {
                ResultatInventaire.Ok(inventaire, erreurs, lignes = lignes)
            } else {
                ResultatInventaire.ReponseInattendue(code, "Réponse illisible du serveur.")
            }
            409 -> when {
                EtatOdoo.estClos(etatRefus) ->
                    ResultatInventaire.Clos(etatRefus!!, texte ?: "Inventaire clos dans Odoo.")
                inventaire != null && EtatOdoo.estClos(inventaire.etat) ->
                    ResultatInventaire.Clos(inventaire.etat, texte ?: "Inventaire clos dans Odoo.")
                inventaire != null -> ResultatInventaire.Ok(inventaire, erreurs, rejoint = true)
                documents != null -> ResultatInventaire.DocumentsOuverts(
                    texte ?: "Un inventaire est déjà ouvert dans Odoo sur cet emplacement.", documents,
                )
                else -> ResultatInventaire.Conflit(texte ?: "Conflit (409).")
            }
            401 -> ResultatInventaire.CleRefusee(texte ?: "Accès refusé (401).")
            403 -> ResultatInventaire.NonAutorise(texte ?: "Emplacement non autorisé (403).")
            404 -> ResultatInventaire.Inconnu(texte ?: "Inventaire inconnu du serveur (404).")
            400, 422 -> ResultatInventaire.Invalide(texte ?: "Données refusées ($code).")
            500 -> ResultatInventaire.ConfigurationServeur(texte ?: "Erreur du serveur (500).")
            503 -> ResultatInventaire.Indisponible(texte ?: "Odoo injoignable depuis le serveur (503).")
            else -> ResultatInventaire.ReponseInattendue(code, texte ?: "")
        }
    }
}
