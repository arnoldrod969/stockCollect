package com.jdcosmetics.stockcollect.ui.navigation

/**
 * Toutes les routes de l'app et leurs arguments (TASK-25). **Contrat figé pour toute la refonte
 * Compose** : un écran ne fabrique jamais une route à la main, il passe par les fonctions de
 * construction ci-dessous, qui encodent les arguments.
 *
 * Les constantes `const val` sont les **motifs** déclarés dans le `NavHost` (`saisie/{idSession}`),
 * les fonctions renvoient une route **concrète** à passer à `navigate` (`saisie/12`).
 *
 * Fonctions pures, sans `android.net.Uri` : testées en JVM (`RoutesTest`).
 */
object Routes {

    // --- Arguments -------------------------------------------------------------------------

    /** `Long`, identifiant local `SessionEntity.idSession`. */
    const val ARG_ID_SESSION = "idSession"

    /** `String?`, code-barres scanné ou tapé (fiche article). */
    const val ARG_CODE_BARRE = "codeBarre"

    /** `String?`, code produit (fiche article ouverte depuis une liste). */
    const val ARG_CODE_PRODUIT = "codeProduit"

    // --- Destinations principales (barre / rail de navigation) ------------------------------

    const val ACCUEIL = "accueil"

    /** Historique des sessions. */
    const val SESSIONS = "sessions"

    /**
     * Clé du `SavedStateHandle` de l'entrée [SESSIONS] : `true` demande à l'onglet de s'ouvrir sur
     * le filtre « À envoyer » (lien « et N autres » de l'Accueil). L'onglet la remet à `false`
     * une fois appliquée. Pas un argument de route : [SESSIONS] reste la route de la barre de
     * navigation, comparée telle quelle. Poser par `naviguerVersSessionsAEnvoyer`.
     */
    const val CLE_SESSIONS_A_ENVOYER = "sessions_a_envoyer"

    const val STOCK = "stock"

    const val REGLAGES = "reglages"

    /** Les quatre destinations de la barre de navigation, dans l'ordre d'affichage. */
    val PRINCIPALES: List<String> = listOf(ACCUEIL, SESSIONS, STOCK, REGLAGES)

    // --- Accueil (ui/accueil/) --------------------------------------------------------------

    /**
     * Fiche article consultée **hors session** (stock de tous les dépôts) : n'ajoute jamais rien à
     * une session. Deux arguments de requête facultatifs ; l'écran résout `codeBarre` comme un
     * scan, sinon lit `codeProduit`, sinon propose une recherche. Construire par [article].
     */
    const val ARTICLE = "article?$ARG_CODE_BARRE={$ARG_CODE_BARRE}&$ARG_CODE_PRODUIT={$ARG_CODE_PRODUIT}"

    /**
     * Recettes des caisses (TASK-26), consultées en ligne dans Nirgescom ; ouvert depuis l'Accueil
     * quand la connexion est réglée. Sans argument : la période se choisit dans l'écran.
     * Construire par [recettes].
     */
    const val RECETTES = "recettes"

    // --- Session en cours (ui/session/) -----------------------------------------------------

    /**
     * Graphe imbriqué qui regroupe [NOUVELLE_SESSION], [SAISIE] et [FIN_SESSION], pour partager
     * `SaisieViewModel` entre eux (`hiltViewModel(entréeDuGraphe)`). Naviguer directement vers
     * [saisie] l'ouvre aussi : l'entrée du graphe est alors sur la pile.
     */
    const val GRAPHE_SESSION = "graphe_session"

    const val NOUVELLE_SESSION = "nouvelle_session"

    const val SAISIE = "saisie/{$ARG_ID_SESSION}"

    /** Écran qui suit la clôture : envoyer à Nirgescom, exporter en CSV. */
    const val FIN_SESSION = "fin_session/{$ARG_ID_SESSION}"

    // --- Historique (ui/historique/, ui/detail/) --------------------------------------------

    const val DETAIL = "detail/{$ARG_ID_SESSION}"

    // --- Réglages et stock (ui/stock/, ui/import_catalogue/, ui/parametres/) ----------------

    const val IMPORT = "import"

    /** Adresse et clé de l'API, dépôt, identifiant de tablette. */
    const val CONNEXION = "connexion"

    const val APPARENCE = "apparence"

    // --- Constructeurs ----------------------------------------------------------------------

    fun saisie(idSession: Long): String = "saisie/$idSession"

    fun finSession(idSession: Long): String = "fin_session/$idSession"

    fun detail(idSession: Long): String = "detail/$idSession"

    fun recettes(): String = RECETTES

    /**
     * Fiche article. Sans argument, l'écran s'ouvre sur sa recherche. Les valeurs sont encodées :
     * un code-barres est un texte opaque (`/`, `?`, `&`, espaces… possibles).
     */
    fun article(codeBarre: String? = null, codeProduit: String? = null): String {
        val parametres = buildList {
            codeBarre?.let { add("$ARG_CODE_BARRE=${encoderArgument(it)}") }
            codeProduit?.let { add("$ARG_CODE_PRODUIT=${encoderArgument(it)}") }
        }
        return if (parametres.isEmpty()) "article" else "article?" + parametres.joinToString("&")
    }

    /** Vrai pour une route (motif ou concrète) de la barre de navigation. */
    fun estPrincipale(route: String?): Boolean = route in PRINCIPALES

    /**
     * Encodage « pourcent » UTF-8 de tout ce qui n'est pas non réservé (RFC 3986), comme
     * `Uri.encode` qu'utilise la bibliothèque de navigation pour décoder. Pas d'`URLEncoder` : il
     * écrit l'espace en `+`, que la navigation ne retransforme pas en espace.
     */
    internal fun encoderArgument(valeur: String): String = buildString {
        for (octet in valeur.toByteArray(Charsets.UTF_8)) {
            val c = octet.toInt() and 0xFF
            val caractere = c.toChar()
            if (caractere in 'A'..'Z' || caractere in 'a'..'z' || caractere in '0'..'9' ||
                caractere == '-' || caractere == '_' || caractere == '.' || caractere == '~'
            ) {
                append(caractere)
            } else {
                append('%')
                append(HEXA[c shr 4])
                append(HEXA[c and 0x0F])
            }
        }
    }

    private const val HEXA = "0123456789ABCDEF"
}
