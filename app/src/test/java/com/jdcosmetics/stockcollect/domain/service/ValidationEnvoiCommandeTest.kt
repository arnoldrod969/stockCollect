package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import org.junit.Assert.*
import org.junit.Test

/**
 * Refus `422` propres à une COMMANDE (SPEC §4.2, `validation/document.py`), rejoués avant l'envoi
 * (TASK-19) : client, `num_document`, `prix_vente`.
 */
class ValidationEnvoiCommandeTest {

    private val magasin = "DEPOT SUPER MARCHE PREVA"
    private val numero = "CMD-22020104-T2-20260908-0007"

    private fun ligne(
        codeProduit: String = "1001010033",
        nom: String = "CREME CAROLIGHT CONGO 300ML",
        prix: Double? = 2000.0
    ) = LigneCollecteEntity(
        idSession = 1,
        codeProduit = codeProduit,
        codeBarreScanne = "9501101370104",
        nomProduitSnap = nom,
        quantite = 2.0,
        dateSaisie = "2026-09-08T11:05:00",
        prixVenteSnap = prix
    )

    private fun commande(
        vararg lignes: LigneCollecteEntity,
        client: String? = "Mme Ngo Bakang",
        num: String? = numero
    ) = ValidationEnvoi.verifier(
        magasin, "T2", lignes.toList(),
        typeOperation = TypeOperation.COMMANDE, numDocument = num, nomClient = client
    )

    @Test
    fun `une commande conforme passe`() {
        assertEquals(
            emptyList<String>(),
            commande(ligne(), ligne(codeProduit = "P2", prix = 0.0), ligne(codeProduit = "P3", prix = 1499.5),
                ligne(codeProduit = "P4", prix = 999999.99))
        )
    }

    @Test
    fun `client absent ou blanc refuse`() {
        assertEquals(1, commande(ligne(), client = null).size)
        val p = commande(ligne(), client = "   ")
        assertEquals(1, p.size)
        assertTrue(p[0], p[0].contains("client"))
    }

    @Test
    fun `client avec emoji, caractere de controle ou trop long refuse`() {
        assertEquals(1, commande(ligne(), client = "Mme Ngo 😀").size)
        assertEquals(1, commande(ligne(), client = "Mme\tNgo").size)
        assertEquals(1, commande(ligne(), client = "A".repeat(151)).size)
        assertEquals(0, commande(ligne(), client = "A".repeat(150)).size)
        // Accents et apostrophes : ce sont des noms de clients ordinaires.
        assertEquals(0, commande(ligne(), client = "Mme N'Guessan Hélène").size)
    }

    @Test
    fun `num_document absent ou mal forme refuse`() {
        assertEquals(1, commande(ligne(), num = null).size)
        val p = commande(ligne(), num = "CMD-22020104-T2-20260231-0001")
        assertEquals(1, p.size)
        assertTrue(p[0], p[0].contains("CMD-MAGASIN-TABLETTE-AAAAMMJJ-NNNN"))
    }

    @Test
    fun `prix absent refuse en nommant l'article`() {
        val p = commande(ligne(prix = null))
        assertEquals(1, p.size)
        assertTrue(p[0], p[0].contains("1001010033"))
        assertTrue(p[0], p[0].contains("CREME CAROLIGHT CONGO 300ML"))
        assertTrue(p[0], p[0].contains("prix"))
    }

    @Test
    fun `prix negatif, au-dela du plafond ou a plus de 2 decimales refuse`() {
        assertEquals(1, commande(ligne(prix = -1.0)).size)
        assertEquals(1, commande(ligne(prix = 1_000_000.0)).size)
        assertEquals(1, commande(ligne(prix = 999999.991)).size)
        val p = commande(ligne(prix = 1500.125))
        assertEquals(1, p.size)
        assertTrue(p[0], p[0].contains("2 décimales"))
        assertEquals(1, commande(ligne(prix = Double.NaN)).size)
    }

    @Test
    fun `prix juge tel qu'il partira, pas arrondi`() {
        // 0.1 + 0.2 : org.json écrirait 0.30000000000000004, que l'API refuserait.
        assertEquals(1, commande(ligne(prix = 0.1 + 0.2)).size)
        assertNull(ValidationEnvoi.problemePrix(2000.0))
        assertNull(ValidationEnvoi.problemePrix(19.99))
    }

    @Test
    fun `inventaire - client, numero et prix ne sont pas lus`() {
        // Une ligne d'inventaire n'a pas de prix, et le corps d'envoi n'en lit jamais : rien à dire.
        val p = ValidationEnvoi.verifier(
            magasin, "T2", listOf(ligne(prix = null)),
            typeOperation = TypeOperation.INVENTAIRE, numDocument = null, nomClient = null
        )
        assertEquals(emptyList<String>(), p)
    }

    @Test
    fun `types envoyables - inventaire et commande seulement`() {
        assertEquals(
            setOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE),
            ValidationEnvoi.TYPES_ENVOYABLES
        )
    }
}
