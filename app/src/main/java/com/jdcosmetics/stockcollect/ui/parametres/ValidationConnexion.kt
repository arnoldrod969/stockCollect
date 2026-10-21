package com.jdcosmetics.stockcollect.ui.parametres

import com.jdcosmetics.stockcollect.domain.service.NumeroDocument

/**
 * Contrôles en ligne de l'écran Connexion, purs et testés en JVM (`ValidationConnexionTest`).
 * Mêmes règles que [NumeroDocument] : ce qui serait refusé à la création d'une pré-commande est
 * signalé dès la saisie, au bon champ.
 */
object ValidationConnexion {

    private val MOTIF_JETON = Regex("^[A-Z0-9]+$")

    /**
     * Problème de l'identifiant de tablette tel que saisi, `null` s'il convient. Vide est permis :
     * seul un inventaire est alors possible (la pré-commande le réclamera à sa création).
     * Les minuscules sont acceptées, le numéro les met en majuscules ([NumeroDocument.jeton]).
     */
    fun problemeIdentifiantTablette(saisie: String): String? {
        val jeton = NumeroDocument.jeton(saisie)
        return when {
            jeton.isEmpty() -> null
            !MOTIF_JETON.matches(jeton) ->
                "Lettres et chiffres uniquement, sans espace ni tiret (par exemple T2)."
            jeton.length > LONGUEUR_MAX_TABLETTE ->
                "$LONGUEUR_MAX_TABLETTE caractères au plus : l'identifiant entre dans le numéro des pré-commandes."
            else -> null
        }
    }

    /**
     * Borne de confort, pas celle de l'API : le numéro complet (`CMD-<dépôt>-<tablette>-<date>-
     * <nnnn>`) doit tenir en [NumeroDocument.LONGUEUR_MAX] ; avec un code dépôt de 10 caractères
     * au plus, 20 laisse la marge. `NumeroDocument.problemeReglages` refait le calcul exact.
     */
    const val LONGUEUR_MAX_TABLETTE = 20

    /** Message d'aide sous le champ quand il est vide ou valable. */
    const val AIDE_TABLETTE =
        "Celui que le service informatique a associé à la clé (par exemple T2). Requis pour les pré-commandes."

    /** L'adresse est-elle saisie ? Le reste (format, joignabilité) est jugé par le test de connexion. */
    fun problemeUrl(saisie: String): String? =
        if (saisie.isBlank()) "Renseignez l'adresse du serveur (par exemple http://192.168.1.10:8000)." else null
}
