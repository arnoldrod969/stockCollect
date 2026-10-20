package com.jdcosmetics.stockcollect.util

/**
 * Logique pure de la saisie d'une quantité au clavier, partagée par l'ancienne liste
 * (`LignesCollecteAdapter`) et `StepperQuantite` (Compose). Testée en JVM
 * (`LignesCollecteAdapterTest`, `SaisieQuantiteTest`).
 */

/**
 * La quantité à écrire pour le texte du champ, ou `null` s'il n'y a rien à écrire.
 *
 * Le champ affiche la quantité arrondie : relire ce texte sans que l'utilisateur l'ait touché
 * réécrivait 1.25 en 1.3 au simple passage du focus. D'où [modifiee] : seul un champ réellement
 * édité depuis le dernier affichage est écrit. Comparer au texte affiché ne suffisait pas —
 * retaper exactement « 1.3 » pour corriger un 1.2999999999999998 (2.3 puis « − ») n'écrivait
 * alors rien, et la valeur restait non envoyable après une clôture irréversible.
 *
 * La virgule décimale n'est **pas** lue ici (jamais transformée en 0) : l'appelant qui l'accepte
 * passe d'abord par [normaliserSaisieDecimale].
 */
internal fun quantiteAEcrire(saisie: String?, quantiteEnBase: Double, modifiee: Boolean): Double? {
    if (!modifiee) return null
    val q = saisie?.trim().orEmpty().toDoubleOrNull() ?: return null
    // Normalisée comme elle sera écrite : 1.2345 tapé sur une ligne à 1.235 ne change rien.
    return FormatUtils.normaliserQuantite(q).takeIf { it >= 0 && it != quantiteEnBase }
}

/**
 * Remplace la virgule décimale par un point : selon le clavier, le séparateur proposé à un
 * utilisateur francophone est l'un ou l'autre. Aucune autre transformation.
 */
internal fun normaliserSaisieDecimale(saisie: String): String = saisie.trim().replace(',', '.')

/** Chiffres entiers acceptés dans le champ : au-delà, c'est une faute de frappe, pas un stock. */
internal const val SAISIE_QUANTITE_CHIFFRES_MAX = 7

private val MOTIF_SAISIE = Regex("""\d{0,$SAISIE_QUANTITE_CHIFFRES_MAX}([.,]\d{0,3})?""")

/**
 * Vrai si [texte] peut rester dans le champ pendant la frappe : vide, ou des chiffres avec au plus
 * un séparateur et 3 décimales (la précision de `FormatUtils.normaliserQuantite`). Une frappe
 * refusée laisse le champ tel qu'il était, au lieu d'écrire une valeur tronquée en silence.
 */
internal fun saisieQuantiteAcceptable(texte: String): Boolean = MOTIF_SAISIE.matches(texte)
