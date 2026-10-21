package com.jdcosmetics.stockcollect.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Routes concrètes produites par les constructeurs de [Routes] (TASK-25). */
class RoutesTest {

    @Test
    fun `les routes a identifiant de session remplissent le motif`() {
        assertEquals("saisie/12", Routes.saisie(12))
        assertEquals("fin_session/12", Routes.finSession(12))
        assertEquals("detail/9876543210", Routes.detail(9_876_543_210))
        assertEquals("saisie/{idSession}", Routes.SAISIE)
    }

    @Test
    fun `la fiche article sans argument ouvre la recherche`() {
        assertEquals("article", Routes.article())
    }

    @Test
    fun `la fiche article ne porte que les arguments fournis`() {
        assertEquals("article?codeBarre=3017620422003", Routes.article(codeBarre = "3017620422003"))
        assertEquals("article?codeProduit=1001010033", Routes.article(codeProduit = "1001010033"))
        assertEquals(
            "article?codeBarre=123&codeProduit=ABC",
            Routes.article(codeBarre = "123", codeProduit = "ABC"),
        )
    }

    @Test
    fun `un code opaque est encode pour ne pas casser la route`() {
        // Un code est un texte opaque : rien ne garantit qu'il soit alphanumérique.
        assertEquals("article?codeBarre=A%2FB%3FC%26D%3DE", Routes.article(codeBarre = "A/B?C&D=E"))
        assertEquals("a%20b%2Bc", Routes.encoderArgument("a b+c"))
        assertEquals("%C3%89CLAT", Routes.encoderArgument("ÉCLAT"))
        assertEquals("220301A1-x_y.z~", Routes.encoderArgument("220301A1-x_y.z~"))
    }

    @Test
    fun `seules les quatre destinations de la barre sont principales`() {
        assertEquals(listOf("accueil", "sessions", "stock", "reglages"), Routes.PRINCIPALES)
        Routes.PRINCIPALES.forEach { assertTrue(it, Routes.estPrincipale(it)) }
        listOf(Routes.SAISIE, Routes.DETAIL, Routes.ARTICLE, Routes.IMPORT, Routes.GRAPHE_SESSION, Routes.RECETTES, null)
            .forEach { assertFalse(it.toString(), Routes.estPrincipale(it)) }
    }

    @Test
    fun `les recettes sont un ecran sans argument, pas un onglet`() {
        assertEquals("recettes", Routes.recettes())
        assertEquals(Routes.RECETTES, Routes.recettes())
    }
}
