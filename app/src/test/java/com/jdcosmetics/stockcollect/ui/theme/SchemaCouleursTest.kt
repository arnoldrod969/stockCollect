package com.jdcosmetics.stockcollect.ui.theme

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le schéma vient des utilitaires Material, mais c'est à nous de vérifier qu'il reste lisible pour
 * **toutes** les couleurs qu'on propose, et pour une couleur arbitraire saisie en hexadécimal.
 */
class SchemaCouleursTest {

    private val sources = OutilsCouleur.PALETTE_PREDEFINIE.map { it.argb } + listOf(
        0xFFFFEB3B.toInt(), // jaune vif : le cas difficile pour du texte clair
        0xFF00FF00.toInt(), // vert néon
        0xFF000000.toInt(), // noir
        0xFFFFFFFF.toInt(), // blanc
        0xFF808080.toInt(), // gris, chroma nulle
    )

    private fun verifier(nom: String, fond: Int, texte: Int, minimum: Double = 4.5) {
        val ratio = OutilsCouleur.ratioContraste(fond, texte)
        assertTrue("$nom : contraste %.2f < %.1f".format(ratio, minimum), ratio >= minimum)
    }

    @Test
    fun `couples on des roles lisibles en clair et en sombre pour chaque source`() {
        for (source in sources) for (sombre in listOf(false, true)) {
            val r = SchemaCouleurs.roles(source, sombre)
            val ctx = "${OutilsCouleur.versHex(source)} ${if (sombre) "sombre" else "clair"}"
            verifier("$ctx primary", r.primary, r.onPrimary)
            verifier("$ctx primaryContainer", r.primaryContainer, r.onPrimaryContainer)
            verifier("$ctx secondary", r.secondary, r.onSecondary)
            verifier("$ctx secondaryContainer", r.secondaryContainer, r.onSecondaryContainer)
            verifier("$ctx tertiary", r.tertiary, r.onTertiary)
            verifier("$ctx tertiaryContainer", r.tertiaryContainer, r.onTertiaryContainer)
            verifier("$ctx error", r.error, r.onError)
            verifier("$ctx errorContainer", r.errorContainer, r.onErrorContainer)
            verifier("$ctx surface", r.surface, r.onSurface)
            verifier("$ctx background", r.background, r.onBackground)
            verifier("$ctx surfaceVariant", r.surfaceVariant, r.onSurfaceVariant)
            verifier("$ctx surfaceContainerHighest", r.surfaceContainerHighest, r.onSurface)
            verifier("$ctx inverseSurface", r.inverseSurface, r.inverseOnSurface)
            // Contour de composant : 3:1 suffit (WCAG 1.4.11).
            verifier("$ctx outline", r.surface, r.outline, minimum = 3.0)
        }
    }

    @Test
    fun `clair et sombre different vraiment`() {
        val clair = SchemaCouleurs.roles(OutilsCouleur.BLEU_JD, sombre = false)
        val sombre = SchemaCouleurs.roles(OutilsCouleur.BLEU_JD, sombre = true)
        assertTrue(OutilsCouleur.luminanceRelative(clair.surface) > 0.8)
        assertTrue(OutilsCouleur.luminanceRelative(sombre.surface) < 0.05)
        assertNotEquals(clair.primary, sombre.primary)
    }

    @Test
    fun `le primaire clair reste proche du bleu JD`() {
        // Palettes à la chroma de la source : le primaire ne doit pas virer au bleu-gris
        // (TonalSpot donnait #3B608F) ni au bleu nuit (Fidelity donnait #004A88).
        val primaire = SchemaCouleurs.roles(OutilsCouleur.BLEU_JD, sombre = false).primary
        val ecart = listOf(16, 8, 0).maxOf { decalage ->
            kotlin.math.abs(((primaire shr decalage) and 0xFF) - ((OutilsCouleur.BLEU_JD shr decalage) and 0xFF))
        }
        assertTrue("primaire ${OutilsCouleur.versHex(primaire)} trop loin de #185FA5", ecart <= 8)
    }

    @Test
    fun `la couleur source change le schema`() {
        val bleu = SchemaCouleurs.roles(OutilsCouleur.BLEU_JD, sombre = false)
        val bordeaux = SchemaCouleurs.roles(0xFF8E2443.toInt(), sombre = false)
        assertNotEquals(bleu.primary, bordeaux.primary)
    }

    @Test
    fun `palette des statuts lisible en clair et en sombre`() {
        for (sombre in listOf(false, true)) {
            val palette = SchemaCouleurs.paletteStatut(sombre)
            val noms = listOf("brouillon", "clôturée", "exportée", "synchronisée", "erreur", "abandonnée")
            palette.toutes.zip(noms).forEach { (teinte, nom) ->
                val ctx = "$nom ${if (sombre) "sombre" else "clair"}"
                verifier("$ctx conteneur", teinte.conteneur, teinte.surConteneur)
                verifier("$ctx accent", teinte.accent, teinte.surAccent)
            }
        }
    }

    @Test
    fun `statuts distincts les uns des autres`() {
        for (sombre in listOf(false, true)) {
            val conteneurs = SchemaCouleurs.paletteStatut(sombre).toutes.map { it.conteneur }
            assertTrue(conteneurs.toSet().size == conteneurs.size)
        }
    }

    @Test
    fun `conteneurs de statut clairs en theme clair et sombres en theme sombre`() {
        // Une pastille claire sur un fond sombre éblouirait, et inversement : le conteneur suit le
        // thème, c'est le texte posé dessus qui porte le contraste (testé plus haut).
        val sombre = SchemaCouleurs.paletteStatut(sombre = true)
        sombre.toutes.forEach { assertTrue(OutilsCouleur.luminanceRelative(it.conteneur) < 0.2) }
        val clair = SchemaCouleurs.paletteStatut(sombre = false)
        clair.toutes.forEach { assertTrue(OutilsCouleur.luminanceRelative(it.conteneur) > 0.6) }
    }
}
