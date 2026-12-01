package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import org.json.JSONArray
import org.json.JSONObject

/**
 * Corps de `POST /documents` (SPEC §4.2).
 *
 * En deux temps : [construire] décide du contenu sous forme de `Map` / `List` Kotlin — fonction pure,
 * testée en JVM (`CorpsEnvoiTest`), `org.json` n'y étant qu'un bouchon — puis [versJson] le
 * transcrit tel quel. Une valeur `null` y devient un `null` JSON explicite.
 *
 * `hash_ligne` est volontairement absent : l'API le calcule et fait foi.
 */
object CorpsEnvoi {

    /**
     * En INVENTAIRE, `num_document`, `nom_client` et `prix_vente` valent `null` et **doivent** le
     * valoir (sinon `422`) : ils ne sont lus que sur une COMMANDE, où ils sont obligatoires. Le
     * prix d'une ligne d'inventaire n'est donc jamais lu, même si la colonne en portait un.
     *
     * @param maintenant date de clôture de repli, pour une session qui n'en aurait pas.
     */
    fun construire(
        session: SessionEntity,
        uuid: String,
        utilisateur: String,
        lignes: List<LigneCollecteEntity>,
        maintenant: String
    ): Map<String, Any?> {
        val commande = session.typeOperation == TypeOperation.COMMANDE
        return linkedMapOf(
            "session_id" to uuid,
            // L'instantané pris à la création, et non le réglage courant. Si la tablette a été
            // reconfigurée entre la collecte et l'envoi, envoyer le réglage courant rangerait la
            // collecte sous un dépôt où elle n'a pas été faite, sans que rien ne le signale ;
            // l'instantané déclenche au contraire un 403, bruyant et corrigeable.
            "magasin" to session.lieu.orEmpty(),
            "type_operation" to session.typeOperation,
            "date_heure_cloture" to (session.dateHeureCloture ?: maintenant),
            "utilisateur" to utilisateur.takeIf { it.isNotBlank() },
            // Les valeurs figées à la création, jamais recalculées : le client a reçu ce numéro.
            "num_document" to if (commande) session.numDocument else null,
            "nom_client" to if (commande) session.nomClient else null,
            "lignes" to lignes.map { ligne(it, commande) }
        ).apply {
            // Session Odoo comptée avec un compte Odoo (TASK-33.2) : l'emplacement choisi alors.
            // Absent d'une session Nirgescom, dont le corps ne change pas.
            session.emplacementId?.let { put("emplacement_id", it) }
            // Inventaire Odoo partiel ou complet (TASK-33.4), figé à la création. Sans mode
            // (Nirgescom, Odoo d'avant ce choix), la clé est absente : odoo-api prend PARTIEL.
            session.modeInventaire?.let { put("mode", it) }
        }
    }

    /**
     * Une ligne, au format de `POST /documents` — que reprend aussi l'envoi d'un inventaire
     * partagé (`PUT /inventaires/<id>/sessions/<uuid>`, TASK-34.2).
     */
    fun ligne(ligne: LigneCollecteEntity, commande: Boolean = false): Map<String, Any?> =
        linkedMapOf<String, Any?>(
            "code_barre" to ligne.codeBarreScanne,
            "code_produit" to ligne.codeProduit,
            "nom_produit" to ligne.nomProduitSnap,
            "quantite" to ligne.quantite,
            "prix_vente" to if (commande) ligne.prixVenteSnap else null
        ).apply {
            // Ligne Odoo seulement (TASK-32) : une ligne Nirgescom garde son corps à
            // l'octet près, sans ces clés, que nirgescom-api ne connaît pas.
            ligne.idProduitOdoo?.let { put("id_produit_odoo", it) }
            ligne.lot?.let { put("lot", it) }
            // Un sous-emplacement de l'inventaire (TASK-34.8) ; absent, celui de la session.
            ligne.emplacementId?.let { put("emplacement_id", it) }
        }

    /**
     * `put(String, null)` retirerait la clé ; `JSONObject.NULL` écrit bien `null`, ce que la
     * validation de l'API attend explicitement pour un inventaire.
     */
    fun versJson(valeurs: Map<String, Any?>): JSONObject = JSONObject().apply {
        valeurs.forEach { (cle, valeur) -> put(cle, versValeurJson(valeur)) }
    }

    private fun versValeurJson(valeur: Any?): Any = when (valeur) {
        null -> JSONObject.NULL
        is Map<*, *> -> JSONObject().apply {
            valeur.forEach { (cle, v) -> put(cle as String, versValeurJson(v)) }
        }
        is List<*> -> JSONArray().apply { valeur.forEach { put(versValeurJson(it)) } }
        else -> valeur
    }
}
