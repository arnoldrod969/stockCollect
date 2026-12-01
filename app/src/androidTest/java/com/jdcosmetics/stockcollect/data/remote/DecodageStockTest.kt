package com.jdcosmetics.stockcollect.data.remote

import android.util.JsonReader
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.StringReader

/**
 * Décodage en flux de `GET /stock` (TASK-20). Instrumenté : `android.util.JsonReader` n'est qu'un
 * bouchon dans les tests JVM.
 */
@RunWith(AndroidJUnit4::class)
class DecodageStockTest {

    private fun lire(json: String): StockDistant? =
        JsonReader(StringReader(json)).use { DecodageStock.lire(it) }

    @Test
    fun corpsDeLaSpec_lignesEtArreteLe() {
        val stock = lire(
            """
            {
              "articles": [
                { "code_magasin": "22020104", "code_produit": "1001010033", "quantite": 12.0 },
                { "code_magasin": "22020104", "code_produit": "1001050003", "quantite": -6.5 }
              ],
              "total": 2,
              "arrete_le": "2026-09-09T14:20:00"
            }
            """
        )
        assertEquals(
            StockDistant(
                listOf(
                    LigneStockDistante("1001010033", 12.0, "22020104"),
                    LigneStockDistante("1001050003", -6.5, "22020104")
                ),
                "2026-09-09T14:20:00"
            ),
            stock
        )
    }

    @Test
    fun quantiteNulle_codeNumerique_champsInconnusIgnores() {
        val stock = lire(
            """{"arrete_le": null, "articles": [
                 {"code_produit": 1001, "quantite": null, "nouveau": {"a": [1, 2]}},
                 {"code_produit": null, "quantite": 3}
               ], "total": 2}"""
        )
        assertEquals(
            StockDistant(
                listOf(LigneStockDistante("1001", null), LigneStockDistante(null, 3.0)),
                null
            ),
            stock
        )
    }

    @Test
    fun consultationEnLigne_codeMagasinEtNomProduit() {
        val stock = lire(
            """{"articles": [
                 {"code_magasin": "220301A1", "code_produit": "1001", "nom_produit": "CREME 50ML", "quantite": 4},
                 {"code_magasin": 22020104, "code_produit": "1001", "nom_produit": null, "quantite": null}
               ], "total": 2, "arrete_le": "2026-10-20T09:00:00"}"""
        )
        assertEquals(
            StockDistant(
                listOf(
                    LigneStockDistante("1001", 4.0, "220301A1", "CREME 50ML"),
                    LigneStockDistante("1001", null, "22020104", null)
                ),
                "2026-10-20T09:00:00"
            ),
            stock
        )
    }

    @Test
    fun tableauVide_estUnStockVide() {
        assertEquals(StockDistant(emptyList(), "2026-09-09T14:20:00"),
            lire("""{"articles": [], "total": 0, "arrete_le": "2026-09-09T14:20:00"}"""))
    }

    @Test
    fun sansTableauArticles_nEstPasUnStockVide() {
        assertNull(lire("""{"total": 0, "arrete_le": "2026-09-09T14:20:00"}"""))
        assertNull(lire("""{"articles": null}"""))
    }

    @Test(expected = IllegalStateException::class)
    fun formeInattendue_remonteAuClient() {
        lire("""["articles"]""")
    }
}
