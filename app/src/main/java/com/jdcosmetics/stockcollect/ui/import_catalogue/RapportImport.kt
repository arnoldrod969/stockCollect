package com.jdcosmetics.stockcollect.ui.import_catalogue

import com.jdcosmetics.stockcollect.domain.service.StockNirgescom
import com.jdcosmetics.stockcollect.domain.service.ImportResult

/** Les deux étapes de l'écran d'import, chacune avec son propre état et son propre rapport. */
enum class EtapeImport { CATALOGUE, CODES_BARRES }

/**
 * Compte rendu d'un import terminé, tel que l'écran l'affiche **en entier** (pas de « … et
 * 12 autres ») : résumé, lignes refusées ou recollées, et à part les codes-barres écartés
 * (TASK-21), conseil compris.
 *
 * Fonction pure de l'état du ViewModel, testée en JVM (`RapportImportTest`).
 *
 * @property reussi faux pour un import refusé (l'écran le montre en conteneur d'erreur) ; vrai
 *   pour un import écrit, mais aussi pour « déjà à jour » ou « liste vide conservée ».
 * @property erreurs lignes refusées et lignes recollées, dans l'ordre du service.
 * @property ecartes « code → article », listés entièrement, même quand l'import a échoué.
 */
data class RapportImport(
    val etape: EtapeImport,
    val titre: String,
    val reussi: Boolean,
    val resume: String,
    val erreurs: List<String>,
    val ecartes: List<String>,
) {
    /** Le conseil à afficher sous les écartés, `null` s'il n'y en a pas. */
    val conseilEcartes: String? get() = if (ecartes.isEmpty()) null else ImportResult.CONSEIL_ECARTES

    /**
     * Le rapport mis à plat, un élément par ligne de liste : l'écran en fait des éléments de
     * `LazyColumn` (des centaines de lignes possibles) et sait ainsi où commence chaque rapport.
     */
    fun elements(): List<ElementRapport> = buildList {
        add(ElementRapport.Entete(this@RapportImport))
        if (erreurs.isNotEmpty()) {
            add(ElementRapport.TitreErreurs(etape, erreurs.size))
            erreurs.forEachIndexed { i, e -> add(ElementRapport.Ligne(etape, "erreur", i, e)) }
        }
        if (ecartes.isNotEmpty()) {
            add(ElementRapport.TitreEcartes(etape, ecartes.size, ImportResult.CONSEIL_ECARTES))
            ecartes.forEachIndexed { i, e -> add(ElementRapport.Ligne(etape, "ecarte", i, e)) }
        }
    }

    companion object {

        /**
         * Le rapport à afficher pour [etat], `null` tant qu'il n'y a rien à rapporter (repos,
         * import en cours, arbitrage en attente).
         *
         * Le conseil des écartés, que `ImportResult.toResume()` ajoute à la fin du résumé, en est
         * retiré : l'écran le place sous la liste des écartés, là où il sert, et ne le répète pas.
         */
        fun depuis(etat: ImportUiState, etape: EtapeImport): RapportImport? = when (etat) {
            is ImportUiState.Success -> RapportImport(
                etape = etape,
                titre = titreSucces(etape, etat.depuisNirgescom),
                reussi = true,
                resume = sansConseil(etat.result.toResume()),
                erreurs = etat.result.erreurs,
                ecartes = etat.result.ecartes,
            )
            is ImportUiState.Message -> RapportImport(
                etape = etape,
                titre = etat.titre,
                // « Déjà à jour » ou « conservés » : rien n'a été écrit, mais rien n'est en
                // erreur non plus. Seul un refus s'affiche comme une erreur.
                reussi = !etat.refus,
                resume = sansConseil(etat.message),
                erreurs = etat.erreurs,
                ecartes = etat.ecartes,
            )
            is ImportUiState.Error -> RapportImport(
                etape = etape,
                titre = if (etape == EtapeImport.CATALOGUE) "Catalogue non importé" else "Codes-barres non importés",
                reussi = false,
                resume = sansConseil(etat.message),
                erreurs = etat.erreurs,
                ecartes = etat.ecartes,
            )
            ImportUiState.Idle, ImportUiState.Loading, is ImportUiState.ConflitsDetectes -> null
        }

        /**
         * D'où viennent les articles, lots et stock du catalogue Odoo (TASK-33.4) : « Lu dans Odoo
         * le 30/11 12:20 · emplacement WH/MAGASIN CENTRAL PF ». `null` sans date de lecture.
         */
        fun provenanceCatalogueOdoo(luLe: String?, emplacement: String?): String? {
            if (luLe.isNullOrBlank()) return null
            return buildString {
                append("Lu dans Odoo le ${StockNirgescom.formatDate(luLe)}")
                emplacement?.takeIf { it.isNotBlank() }?.let { append(" · emplacement $it") }
            }
        }

        private fun titreSucces(etape: EtapeImport, depuisNirgescom: Boolean): String = when (etape) {
            EtapeImport.CATALOGUE ->
                if (depuisNirgescom) "Catalogue mis à jour depuis Nirgescom" else "Catalogue importé"
            EtapeImport.CODES_BARRES ->
                if (depuisNirgescom) "Codes-barres mis à jour depuis Nirgescom" else "Codes-barres importés"
        }

        internal fun sansConseil(texte: String): String =
            texte.removeSuffix(ImportResult.CONSEIL_ECARTES).trimEnd()
    }
}

/** Un élément de liste d'un [RapportImport] mis à plat ([RapportImport.elements]). */
sealed class ElementRapport {
    /** Clé stable et unique sur tout l'écran (les deux rapports peuvent cohabiter). */
    abstract val cle: String

    data class Entete(val rapport: RapportImport) : ElementRapport() {
        override val cle: String get() = "${rapport.etape}_entete"
    }

    data class TitreErreurs(val etape: EtapeImport, val nombre: Int) : ElementRapport() {
        override val cle: String get() = "${etape}_titre_erreurs"
    }

    data class TitreEcartes(val etape: EtapeImport, val nombre: Int, val conseil: String) : ElementRapport() {
        override val cle: String get() = "${etape}_titre_ecartes"
    }

    /** Une ligne d'erreur ou un code-barres écarté (« code → article »). */
    data class Ligne(val etape: EtapeImport, val famille: String, val index: Int, val texte: String) : ElementRapport() {
        override val cle: String get() = "${etape}_${famille}_$index"
    }
}
