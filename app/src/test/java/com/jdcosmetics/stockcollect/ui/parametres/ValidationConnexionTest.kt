package com.jdcosmetics.stockcollect.ui.parametres

import com.jdcosmetics.stockcollect.data.prefs.ModeTheme
import com.jdcosmetics.stockcollect.ui.theme.OutilsCouleur
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ValidationConnexionTest {

    @Test
    fun `identifiant de tablette - vide permis, lettres et chiffres, minuscules acceptees`() {
        assertNull(ValidationConnexion.problemeIdentifiantTablette(""))
        assertNull(ValidationConnexion.problemeIdentifiantTablette("T2"))
        assertNull(ValidationConnexion.problemeIdentifiantTablette(" t2 "))
        assertNotNull(ValidationConnexion.problemeIdentifiantTablette("T-2"))
        assertNotNull(ValidationConnexion.problemeIdentifiantTablette("T 2"))
        assertNotNull(ValidationConnexion.problemeIdentifiantTablette("TÉ2"))
        assertNotNull(ValidationConnexion.problemeIdentifiantTablette("T".repeat(ValidationConnexion.LONGUEUR_MAX_TABLETTE + 1)))
    }

    @Test
    fun `adresse vide refusee`() {
        assertNotNull(ValidationConnexion.problemeUrl("  "))
        assertNull(ValidationConnexion.problemeUrl("http://192.168.1.10:8000"))
    }

    @Test
    fun `resume de la connexion dans les reglages`() {
        assertEquals("Adresse du serveur et clé d'API à saisir", resumeConnexion(ResumeReglages()))
        assertEquals("Dépôt à choisir", resumeConnexion(ResumeReglages(adresseReglee = true)))
        assertEquals(
            "DEPOT GARE · tablette T2",
            resumeConnexion(ResumeReglages(connexionReglee = true, adresseReglee = true, depot = "DEPOT GARE", tablette = "T2")),
        )
        assertEquals(
            "DEPOT GARE · tablette non identifiée",
            resumeConnexion(ResumeReglages(connexionReglee = true, adresseReglee = true, depot = "DEPOT GARE")),
        )
    }

    @Test
    fun `resume de l'import et de l'apparence`() {
        assertEquals("Aucun article : importez le catalogue avant de compter", resumeImport(ResumeReglages()))
        assertEquals(
            "12 articles · 3 codes-barres secondaires",
            resumeImport(ResumeReglages(nbArticles = 12, nbCodesBarres = 3)),
        )
        assertEquals("Bleu JD", nomCouleur(OutilsCouleur.BLEU_JD))
        assertEquals("#123456", nomCouleur(0xFF123456.toInt()))
        assertEquals("Sombre", libelleMode(ModeTheme.SOMBRE))
    }
}
