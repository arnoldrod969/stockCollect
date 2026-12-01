package com.jdcosmetics.stockcollect.util

/**
 * Logique pure de la saisie d'une quantité au clavier, utilisée par `StepperQuantite`.
 * Testée en JVM (`QuantiteAEcrireTest`, `SaisieQuantiteTest`).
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

/**
 * La quantité que montre le champ : la valeur tapée si le champ a été édité et se lit comme un
 * nombre ≥ 0 (normalisée comme elle serait écrite), sinon [quantiteEnBase]. Sert à décider de la
 * forme du bouton « − » sans attendre la validation de la frappe.
 */
internal fun quantiteAffichee(saisie: String, quantiteEnBase: Double, modifiee: Boolean): Double {
    if (!modifiee) return quantiteEnBase
    val tapee = normaliserSaisieDecimale(saisie).toDoubleOrNull()?.takeIf { it >= 0 } ?: return quantiteEnBase
    return FormatUtils.normaliserQuantite(tapee)
}

/**
 * Vrai quand le « − » d'une ligne retirable devient « Retirer la ligne » (TASK-29) : un pas de
 * plus ne laisserait rien au-dessus de [minimum] (à 1 pour un pas de 1, à 0,5, à 0). « − » ne fait
 * donc jamais tomber une ligne à 0 : il la retire, et la Snackbar « Annuler » la remet.
 * Taper 0 au clavier reste une quantité comptée (article absent du rayon), jamais un retrait.
 */
internal fun moinsRetireLaLigne(quantite: Double, minimum: Double, pas: Double): Boolean =
    FormatUtils.normaliserQuantite(quantite - pas) <= minimum
