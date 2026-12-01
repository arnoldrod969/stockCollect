package com.jdcosmetics.stockcollect.domain.scanner

/**
 * Reconnaît un code-barres tapé par un scanner matériel en mode « clavier » (keyboard wedge) :
 * le scanner se présente comme un clavier, tape le code caractère par caractère en quelques
 * millisecondes, puis Entrée (ou Tab selon son réglage).
 *
 * Logique pure, sans classe Android, testée en JVM (`DetecteurScanClavierTest`) : on lui donne
 * chaque frappe avec son horodatage, il dit quand un code complet vient d'arriver.
 *
 * Critère : une **rafale** de caractères imprimables dont chaque écart avec le précédent est
 * ≤ [ecartMaxMs], d'au moins [longueurMin] caractères, terminée par Entrée/Tab arrivé au plus
 * [ecartValidationMaxMs] après le dernier caractère — une marge à part, plus large : certaines
 * douchettes (Bluetooth surtout) marquent une pause avant le terminateur. Un humain ne tient pas 4 frappes à moins de 50 ms d'intervalle : une saisie au
 * clavier, même rapide, n'est jamais prise pour un scan. Un écart trop long fait repartir la
 * rafale du caractère courant ; une rafale de plus de [longueurMax] caractères (texte collé,
 * touche bloquée) est rejetée entière jusqu'à la prochaine pause ou validation.
 *
 * **Rafale en attente** : dès que deux caractères au moins se sont suivis dans l'écart (ou qu'une
 * rafale déborde), un Entrée/Tab arrivé dans les [fenetreRafaleMs] qui suivent appartient à cette
 * rafale même si elle n'est pas un code valide : la décision est alors [Decision.Illisible], et
 * l'appelant doit **consommer** la touche plutôt que la laisser activer le bouton qui a le focus
 * (c'est ainsi qu'un scan raté faisait quitter la Saisie par le bouton Retour).
 *
 * Non thread-safe : à alimenter depuis un seul thread (le thread principal, celui des `KeyEvent`).
 */
class DetecteurScanClavier(
    val ecartMaxMs: Long = ECART_MAX_MS_DEFAUT,
    val ecartValidationMaxMs: Long = ECART_VALIDATION_MAX_MS_DEFAUT,
    val fenetreRafaleMs: Long = FENETRE_RAFALE_MS_DEFAUT,
    val longueurMin: Int = LONGUEUR_MIN_DEFAUT,
    val longueurMax: Int = LONGUEUR_MAX_DEFAUT,
) {
    init {
        require(ecartMaxMs > 0) { "ecartMaxMs doit être positif" }
        require(ecartValidationMaxMs >= ecartMaxMs) { "ecartValidationMaxMs doit être ≥ ecartMaxMs" }
        require(fenetreRafaleMs >= ecartValidationMaxMs) { "fenetreRafaleMs doit être ≥ ecartValidationMaxMs" }
        require(longueurMin >= 1) { "longueurMin doit valoir au moins 1" }
        require(longueurMax >= longueurMin) { "longueurMax doit être ≥ longueurMin" }
    }

    /** Ce que le détecteur fait d'une frappe. */
    sealed class Decision {
        /** Un code complet vient d'être reconnu ; la touche de validation lui appartient. */
        data class Code(val valeur: String) : Decision()
        /** Caractère retenu dans la rafale en cours (peut-être un scan, peut-être pas encore). */
        object EnCours : Decision()
        /**
         * Entrée/Tab qui termine une rafale en attente sans qu'elle soit un code valide (trop
         * courte, trop longue, terminateur trop tardif) : à consommer et signaler comme code non
         * lu, jamais à laisser passer.
         */
        object Illisible : Decision()
        /** Rien de reconnu : frappe humaine, rafale trop courte, trop lente ou trop longue. */
        object Ignore : Decision()
    }

    private val tampon = StringBuilder()
    private var dernierMs = 0L
    private var debordement = false

    /** Un caractère imprimable a été tapé à [horodatageMs] (horloge monotone, ex. `KeyEvent.eventTime`). */
    fun surCaractere(caractere: Char, horodatageMs: Long): Decision {
        if (caractere.isISOControl()) {
            reinitialiser()
            return Decision.Ignore
        }
        val enRafale = (tampon.isNotEmpty() || debordement) && dansLEcart(horodatageMs)
        if (!enRafale) {
            tampon.setLength(0)
            debordement = false
        }
        dernierMs = horodatageMs
        if (debordement) return Decision.Ignore
        if (tampon.length >= longueurMax) {
            tampon.setLength(0)
            debordement = true
            return Decision.Ignore
        }
        tampon.append(caractere)
        return Decision.EnCours
    }

    /**
     * Entrée ou Tab à [horodatageMs]. Émet le code si la rafale qui précède le justifie ; dans tous
     * les cas la rafale est terminée.
     */
    fun surValidation(horodatageMs: Long): Decision {
        val code = tampon.toString().trim()
        val ecart = horodatageMs - dernierMs
        val enAttente = rafaleEnAttente(horodatageMs)
        val valide = !debordement && tampon.isNotEmpty() && ecart in 0..ecartValidationMaxMs &&
            code.length >= longueurMin
        reinitialiser()
        return when {
            valide -> Decision.Code(code)
            enAttente -> Decision.Illisible
            else -> Decision.Ignore
        }
    }

    /**
     * Vrai si une rafale de scan est en cours à [horodatageMs] : un Entrée/Tab arrivant maintenant
     * lui appartiendrait (voir [surValidation]).
     */
    fun rafaleEnAttente(horodatageMs: Long): Boolean =
        (tampon.length >= 2 || debordement) && (horodatageMs - dernierMs) in 0..fenetreRafaleMs

    /** Toute autre touche (flèche, retour, effacement…) interrompt la rafale. */
    fun reinitialiser() {
        tampon.setLength(0)
        debordement = false
    }

    private fun dansLEcart(horodatageMs: Long): Boolean {
        val ecart = horodatageMs - dernierMs
        return ecart in 0..ecartMaxMs
    }

    companion object {
        /**
         * Écart maximal entre deux frappes d'une même rafale. Les scanneurs USB tapent à 1–10 ms
         * par caractère, les Bluetooth jusqu'à ~30 ms ; un humain rapide est à 80–150 ms.
         */
        const val ECART_MAX_MS_DEFAUT = 50L

        /**
         * Délai maximal entre le dernier caractère et Entrée/Tab pour que le code soit lu. Plus
         * large que [ECART_MAX_MS_DEFAUT] : le terminateur part parfois après une courte pause.
         */
        const val ECART_VALIDATION_MAX_MS_DEFAUT = 250L

        /**
         * Au-delà de ce délai après le dernier caractère, la rafale est oubliée et un Entrée/Tab
         * est une frappe ordinaire (navigation clavier) qu'on laisse passer.
         */
        const val FENETRE_RAFALE_MS_DEFAUT = 1_000L

        /** EAN-8 = 8 chiffres ; 4 laisse passer les codes internes courts sans admettre un humain. */
        const val LONGUEUR_MIN_DEFAUT = 4

        /** Bien au-delà d'un EAN/Code 128 réel ; au-dessus, c'est autre chose qu'un code-barres. */
        const val LONGUEUR_MAX_DEFAUT = 128
    }
}
