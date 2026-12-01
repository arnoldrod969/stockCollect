package com.jdcosmetics.stockcollect.domain.service

import org.junit.Assert.*
import org.junit.Test

class ImportResultTest {

    @Test
    fun `libelle d'un code-barre ecarte`() {
        assertEquals(
            "6001234567890 → article 1001010033",
            ImportResult.libelleEcarte("6001234567890", "1001010033")
        )
    }

    @Test
    fun `codes-barres ecartes nommes dans le resume avec le conseil`() {
        val resume = ImportResult(
            success = true,
            nbImportes = 9,
            nbIgnores = 2,
            ecartes = listOf("A → article X", "B → article Y")
        ).toResume()

        assertTrue(resume, "• 2 codes-barres écartés : article absent du catalogue de ce dépôt" in resume)
        assertTrue(resume, resume.endsWith(ImportResult.CONSEIL_ECARTES))
        // Le détail est affiché à part, pas dans le résumé.
        assertFalse(resume, "A → article X" in resume)
    }

    @Test
    fun `sans ecartes, ni ligne de codes-barres ni conseil`() {
        val resume = ImportResult(success = true, nbImportes = 9).toResume()

        assertFalse(resume, "écartés" in resume)
        assertFalse(resume, ImportResult.CONSEIL_ECARTES in resume)
    }

    @Test
    fun `articles ecartes du catalogue gardent leur libelle generique`() {
        // Au catalogue, nbIgnores compte les articles écartés par l'arbitrage, pas des codes-barres.
        val resume = ImportResult(success = true, nbImportes = 9, nbIgnores = 3).toResume()

        assertTrue(resume, "• 3 écartés" in resume)
        assertFalse(resume, "codes-barres écartés" in resume)
        assertFalse(resume, ImportResult.CONSEIL_ECARTES in resume)
    }
}
