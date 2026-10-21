package com.jdcosmetics.stockcollect.domain.scanner

import com.jdcosmetics.stockcollect.domain.scanner.DetecteurScanClavier.Decision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetecteurScanClavierTest {

    /** Tape [texte] à partir de [debut], un caractère tous les [pas] ms ; renvoie l'heure de la dernière frappe. */
    private fun DetecteurScanClavier.taper(texte: String, debut: Long, pas: Long): Long {
        var t = debut
        texte.forEachIndexed { i, c ->
            t = debut + i * pas
            surCaractere(c, t)
        }
        return t
    }

    @Test
    fun `rafale rapide terminee par Entree emet le code`() {
        val d = DetecteurScanClavier()
        val fin = d.taper("3600550123456", debut = 1_000, pas = 5)
        assertEquals(Decision.Code("3600550123456"), d.surValidation(fin + 5))
    }

    @Test
    fun `saisie humaine lente n est jamais emise`() {
        val d = DetecteurScanClavier()
        val fin = d.taper("3600550123456", debut = 1_000, pas = 120)
        assertEquals(Decision.Ignore, d.surValidation(fin + 100))
    }

    @Test
    fun `une seule frappe lente au milieu fait repartir la rafale`() {
        val d = DetecteurScanClavier()
        // 3 caractères rapides, une pause, puis 3 rapides : jamais 4 d'affilée.
        val t1 = d.taper("123", debut = 0, pas = 10)
        val t2 = d.taper("456", debut = t1 + 200, pas = 10)
        // Rafale de 3 en attente : Entrée lui appartient, consommé sans code.
        assertEquals(Decision.Illisible, d.surValidation(t2 + 10))
    }

    @Test
    fun `apres une pause seule la nouvelle rafale compte`() {
        val d = DetecteurScanClavier()
        val t1 = d.taper("ab", debut = 0, pas = 150) // humain
        val t2 = d.taper("12345678", debut = t1 + 300, pas = 8) // scanner
        assertEquals(Decision.Code("12345678"), d.surValidation(t2 + 8))
    }

    @Test
    fun `rafale trop courte illisible`() {
        val d = DetecteurScanClavier(longueurMin = 4)
        val fin = d.taper("123", debut = 0, pas = 5)
        assertEquals(Decision.Illisible, d.surValidation(fin + 5))
    }

    @Test
    fun `longueur minimale exactement atteinte`() {
        val d = DetecteurScanClavier(longueurMin = 4)
        val fin = d.taper("1234", debut = 0, pas = 5)
        assertEquals(Decision.Code("1234"), d.surValidation(fin + 5))
    }

    @Test
    fun `Entree un peu tardive encore lue`() {
        // Le terminateur a sa propre marge, plus large que l'écart entre caractères.
        val d = DetecteurScanClavier(ecartMaxMs = 50, ecartValidationMaxMs = 250)
        val fin = d.taper("12345678", debut = 0, pas = 5)
        assertEquals(Decision.Code("12345678"), d.surValidation(fin + 51))
        val f2 = d.taper("87654321", debut = fin + 1_000, pas = 5)
        assertEquals(Decision.Code("87654321"), d.surValidation(f2 + 250))
    }

    @Test
    fun `Entree trop tardive illisible mais pas laissee passer`() {
        val d = DetecteurScanClavier(ecartMaxMs = 50, ecartValidationMaxMs = 250, fenetreRafaleMs = 1_000)
        val fin = d.taper("12345678", debut = 0, pas = 5)
        assertEquals(Decision.Illisible, d.surValidation(fin + 251))
    }

    @Test
    fun `Entree bien apres la rafale redevient une frappe ordinaire`() {
        val d = DetecteurScanClavier(ecartMaxMs = 50, ecartValidationMaxMs = 250, fenetreRafaleMs = 1_000)
        val fin = d.taper("12345678", debut = 0, pas = 5)
        assertEquals(Decision.Ignore, d.surValidation(fin + 1_001))
    }

    @Test
    fun `rafale en attente seulement apres deux caracteres rapides`() {
        val d = DetecteurScanClavier()
        assertFalse(d.rafaleEnAttente(0))
        d.surCaractere('1', 0)
        // Un seul caractère : peut-être un humain, Entrée n'est pas retenu.
        assertFalse(d.rafaleEnAttente(10))
        assertEquals(Decision.Ignore, d.surValidation(10))
        d.surCaractere('1', 100)
        d.surCaractere('2', 105)
        assertTrue(d.rafaleEnAttente(110))
        assertTrue(d.rafaleEnAttente(105 + 1_000))
        assertFalse(d.rafaleEnAttente(105 + 1_001))
    }

    @Test
    fun `frappe humaine lente puis Entree laissee passer`() {
        val d = DetecteurScanClavier()
        val fin = d.taper("ab", debut = 0, pas = 150)
        assertEquals(Decision.Ignore, d.surValidation(fin + 100))
    }

    @Test
    fun `ecart egal au maximum accepte`() {
        val d = DetecteurScanClavier(ecartMaxMs = 50)
        val fin = d.taper("12345678", debut = 0, pas = 50)
        assertEquals(Decision.Code("12345678"), d.surValidation(fin + 50))
    }

    @Test
    fun `Entree seule ou repetee n emet rien`() {
        val d = DetecteurScanClavier()
        assertEquals(Decision.Ignore, d.surValidation(0))
        val fin = d.taper("12345678", debut = 100, pas = 5)
        assertTrue(d.surValidation(fin + 5) is Decision.Code)
        assertEquals(Decision.Ignore, d.surValidation(fin + 10))
    }

    @Test
    fun `deux scans successifs donnent deux codes`() {
        val d = DetecteurScanClavier()
        val f1 = d.taper("11112222", debut = 0, pas = 5)
        assertEquals(Decision.Code("11112222"), d.surValidation(f1 + 5))
        val f2 = d.taper("33334444", debut = f1 + 20, pas = 5)
        assertEquals(Decision.Code("33334444"), d.surValidation(f2 + 5))
    }

    @Test
    fun `reinitialiser interrompt la rafale`() {
        val d = DetecteurScanClavier()
        val fin = d.taper("12345678", debut = 0, pas = 5)
        d.reinitialiser()
        assertEquals(Decision.Ignore, d.surValidation(fin + 5))
    }

    @Test
    fun `caractere de controle interrompt la rafale`() {
        val d = DetecteurScanClavier()
        val fin = d.taper("1234", debut = 0, pas = 5)
        assertEquals(Decision.Ignore, d.surCaractere('\u0008', fin + 5))
        assertEquals(Decision.Ignore, d.surValidation(fin + 10))
    }

    @Test
    fun `rafale trop longue rejetee entiere y compris sa fin`() {
        val d = DetecteurScanClavier(longueurMax = 10)
        val fin = d.taper("1".repeat(25), debut = 0, pas = 2)
        assertEquals(Decision.Illisible, d.surValidation(fin + 2))
        // Après une pause, un vrai scan repasse.
        val f2 = d.taper("12345678", debut = fin + 500, pas = 2)
        assertEquals(Decision.Code("12345678"), d.surValidation(f2 + 2))
    }

    @Test
    fun `longueur maximale exactement acceptee`() {
        val d = DetecteurScanClavier(longueurMax = 10)
        val fin = d.taper("1234567890", debut = 0, pas = 2)
        assertEquals(Decision.Code("1234567890"), d.surValidation(fin + 2))
    }

    @Test
    fun `code alphanumerique et espaces de bord retires`() {
        val d = DetecteurScanClavier()
        val fin = d.taper(" ABC-123 ", debut = 0, pas = 3)
        assertEquals(Decision.Code("ABC-123"), d.surValidation(fin + 3))
    }

    @Test
    fun `horloge qui recule traitee comme une pause`() {
        val d = DetecteurScanClavier()
        d.taper("1234", debut = 1_000, pas = 5)
        val fin = d.taper("5678", debut = 500, pas = 5)
        // La seconde rafale repart de zéro : 4 caractères, donc un code « 5678 », pas « 12345678 ».
        assertEquals(Decision.Code("5678"), d.surValidation(fin + 5))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `parametres incoherents refuses`() {
        DetecteurScanClavier(longueurMin = 10, longueurMax = 5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `marge du terminateur plus courte que l ecart refusee`() {
        DetecteurScanClavier(ecartMaxMs = 50, ecartValidationMaxMs = 40)
    }
}
