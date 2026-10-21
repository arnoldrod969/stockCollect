package com.jdcosmetics.stockcollect.data.remote

import android.util.JsonReader
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.io.StringReader

/**
 * Décodage en flux de `GET /recettes` (TASK-26, SPEC §4.7). Instrumenté :
 * `android.util.JsonReader` n'est qu'un bouchon dans les tests JVM.
 */
@RunWith(AndroidJUnit4::class)
class DecodageRecettesTest {

    private fun lire(json: String): RecettesDistantes? =
        JsonReader(StringReader(json)).use { DecodageRecettes.lire(it) }

    @Test
    fun corpsDeLaSpec() {
        val recettes = lire(
            """
            {
              "recettes": [
                {"code_caisse": "220201C1", "caisse": "CAISSE FEUGANG", "journee": "2025-01-02",
                 "especes": 430375.0, "momo": 0.0, "orange_money": 9500.0, "cheque": 0.0,
                 "montant_total": 439875.0}
              ],
              "total": 1,
              "totaux": {"especes": 430375.0, "momo": 0.0, "orange_money": 9500.0, "cheque": 0.0,
                         "montant_total": 439875.0}
            }
            """
        )
        assertEquals(
            RecettesDistantes(
                listOf(
                    LigneRecetteDistante(
                        "220201C1", "CAISSE FEUGANG", "2025-01-02", 430375.0, 0.0, 9500.0, 0.0, 439875.0,
                    ),
                ),
            ),
            recettes,
        )
    }

    @Test
    fun nullsCodeNumeriqueEtChampsInconnus() {
        val recettes = lire(
            """{"totaux": {}, "recettes": [
                 {"code_caisse": 2202, "caisse": null, "journee": "31/02/2025", "especes": null,
                  "nouveau": [1, {"a": 2}]}
               ]}"""
        )
        assertEquals(
            RecettesDistantes(listOf(LigneRecetteDistante("2202", null, "31/02/2025", null, null, null, null, null))),
            recettes,
        )
    }

    @Test
    fun periodeVide() {
        assertEquals(RecettesDistantes(emptyList()), lire("""{"recettes": [], "total": 0, "totaux": {}}"""))
    }

    @Test
    fun sansTableauRecettes_nEstPasUnePeriodeVide() {
        assertNull(lire("""{"caisses": [], "total": 0}"""))
        assertNull(lire("""{"recettes": null}"""))
    }
}
