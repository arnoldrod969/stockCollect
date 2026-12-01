package com.jdcosmetics.stockcollect.domain.service

data class ImportResult(
    val success: Boolean,
    val nbImportes: Int = 0,
    val nbMisAJour: Int = 0,
    val nbIgnores: Int = 0,
    val nbErreurs: Int = 0,
    val erreurs: List<String> = emptyList(),
    val messageErreur: String? = null,
    /**
     * Import du catalogue seulement : correspondances secondaires retirées parce que le catalogue
     * donne leur code-barre comme code principal à un autre article (le catalogue l'emporte).
     * Leur détail est en tête de [erreurs], faute d'un canal distinct — comme les lignes
     * recollées, elles n'entrent ni dans [nbErreurs] ni dans le seuil des 10 %.
     */
    val nbCorrespondancesRetirees: Int = 0,
    /**
     * Import des codes-barres depuis Nirgescom seulement : un libellé par code-barre écarté parce
     * que son article n'est pas au catalogue de la tablette ([libelleEcarte]). `GET /codes-barres`
     * n'est pas filtré par dépôt : ce ne sont pas des erreurs, ils restent hors de [erreurs] et de
     * [nbErreurs], et [nbIgnores] en porte le nombre. Rempli aussi quand l'import échoue : c'est
     * là que l'utilisateur a le plus besoin de savoir lesquels.
     */
    val ecartes: List<String> = emptyList()
) {
    val total: Int get() = nbImportes + nbMisAJour + nbIgnores + nbErreurs

    fun toResume(): String {
        return if (success) {
            buildString {
                append("Import terminé.\n")
                append("• $nbImportes nouveaux\n")
                if (nbMisAJour > 0) append("• $nbMisAJour mis à jour\n")
                // nbIgnores désigne, au catalogue, les articles écartés par l'arbitrage ; aux
                // codes-barres Nirgescom, les codes dont l'article n'est pas au catalogue.
                if (ecartes.isNotEmpty()) {
                    append("• $nbIgnores codes-barres écartés : article absent du catalogue ")
                    append("de ce dépôt\n")
                } else if (nbIgnores > 0) {
                    append("• $nbIgnores écartés\n")
                }
                if (nbCorrespondancesRetirees > 0) {
                    append("• $nbCorrespondancesRetirees codes-barres secondaires retirés : ")
                    append("le catalogue les donne à un autre article\n")
                }
                if (nbErreurs > 0) {
                    append("• $nbErreurs lignes refusées, à corriger à la source (fichier ou Nirgescom)\n")
                }
                if (ecartes.isNotEmpty()) append("\n$CONSEIL_ECARTES")
            }.trimEnd()
        } else {
            "Rien n'a été modifié. ${messageErreur.orEmpty()}"
        }
    }

    companion object {
        /** Ce que l'utilisateur peut faire d'un code-barre écarté qui n'aurait pas dû l'être. */
        const val CONSEIL_ECARTES = "Si un de ces articles devrait être dans ce dépôt, mettez " +
            "d'abord le catalogue à jour, puis relancez."

        /** Une entrée de [ecartes] : « 6001234567890 → article 1001010033 ». */
        fun libelleEcarte(codeBarre: String, codeProduit: String): String =
            "$codeBarre → article $codeProduit"
    }
}
