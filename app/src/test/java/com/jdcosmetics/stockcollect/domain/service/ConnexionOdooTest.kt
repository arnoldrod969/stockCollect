package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.remote.ConnexionDistante
import com.jdcosmetics.stockcollect.data.remote.DetailApi
import com.jdcosmetics.stockcollect.data.remote.EmplacementDistant
import com.jdcosmetics.stockcollect.data.remote.EntrepotDistant
import com.jdcosmetics.stockcollect.data.remote.ReponsesConnexion
import com.jdcosmetics.stockcollect.data.remote.ResultatConnexion
import com.jdcosmetics.stockcollect.data.remote.ResultatSante
import com.jdcosmetics.stockcollect.data.remote.UtilisateurOdooDistant
import com.jdcosmetics.stockcollect.ui.accueil.ResumeAccueil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Connexion par compte Odoo (TASK-33.2) : étape de la porte, jeton, emplacements, réponses. */
class ConnexionOdooTest {

    private val maintenant = LocalDateTime.of(2026, 11, 16, 10, 0)
    private val plusTard = "2026-11-16T22:00:00"
    private val avant = "2026-11-16T09:59:59"

    private fun etape(
        url: String = "http://192.168.1.10:8000",
        systeme: String = Catalogue.ODOO,
        jeton: String = "jeton",
        expireLe: String = plusTard,
        emplacementId: Long? = 8,
        changement: Boolean = false,
    ) = ConnexionOdoo.etape(url, systeme, jeton, expireLe, emplacementId, changement, maintenant)

    // ---- Étape ----

    @Test
    fun `premier lancement - connexion`() {
        assertEquals(EtapeConnexion.CONNEXION, etape(url = "", systeme = "", jeton = "", emplacementId = null))
    }

    @Test
    fun `tablette reglee sur Nirgescom - inchangee, jamais de connexion`() {
        assertEquals(EtapeConnexion.PRETE, etape(systeme = Catalogue.NIRGESCOM, jeton = "", emplacementId = null))
        // Une adresse réglée avant la détection du système : traitée comme Nirgescom.
        assertEquals(EtapeConnexion.PRETE, etape(systeme = "", jeton = "", emplacementId = null))
    }

    @Test
    fun `mode Odoo sans jeton ou jeton expire - connexion`() {
        assertEquals(EtapeConnexion.CONNEXION, etape(jeton = ""))
        assertEquals(EtapeConnexion.CONNEXION, etape(expireLe = avant))
    }

    @Test
    fun `connecte sans emplacement - choix de l'emplacement`() {
        assertEquals(EtapeConnexion.EMPLACEMENT, etape(emplacementId = null))
    }

    @Test
    fun `changement demande - choix de l'emplacement, meme avec un emplacement en vigueur`() {
        assertEquals(EtapeConnexion.EMPLACEMENT, etape(changement = true))
    }

    @Test
    fun `connecte avec un emplacement - prete`() {
        assertEquals(EtapeConnexion.PRETE, etape())
    }

    // ---- Jeton ----

    @Test
    fun `jeton - present et pas expire`() {
        assertTrue(ConnexionOdoo.jetonValide("j", plusTard, maintenant))
        assertFalse(ConnexionOdoo.jetonValide("j", avant, maintenant))
        assertFalse(ConnexionOdoo.jetonValide("", plusTard, maintenant))
        assertFalse(ConnexionOdoo.jetonValide("j", "2026-11-16T10:00:00", maintenant))
    }

    @Test
    fun `jeton - date absente ou illisible, le serveur tranchera`() {
        assertTrue(ConnexionOdoo.jetonValide("j", "", maintenant))
        assertTrue(ConnexionOdoo.jetonValide("j", "demain", maintenant))
    }

    // ---- Emplacements ----

    private val entrepot = EntrepotDistant(
        id = 1, code = "WH", nom = "Magasin central", emplacementPrincipalId = 8,
        emplacements = listOf(
            EmplacementDistant(12, "WH/RAYON B"),
            EmplacementDistant(13, "WH/rayon a"),
            EmplacementDistant(8, "WH/MAGASIN CENTRAL PF"),
            EmplacementDistant(14, "WH/RAYON A"),
        ),
    )

    @Test
    fun `emplacements - le principal d'abord, puis par nom`() {
        assertEquals(
            listOf(8L, 14L, 12L, 13L),
            ConnexionOdoo.emplacementsAffiches(entrepot, "").map { it.id },
        )
    }

    @Test
    fun `emplacements - recherche sans casse, le principal ne passe pas le filtre de force`() {
        assertEquals(listOf(14L, 13L), ConnexionOdoo.emplacementsAffiches(entrepot, "  rayon A ").map { it.id })
        assertTrue(ConnexionOdoo.emplacementsAffiches(entrepot, "réserve").isEmpty())
    }

    @Test
    fun `emplacements - sans principal connu, tout par nom`() {
        val sansPrincipal = entrepot.copy(emplacementPrincipalId = null)
        assertEquals(listOf(8L, 14L, 12L, 13L), ConnexionOdoo.emplacementsAffiches(sansPrincipal, "").map { it.id })
    }

    @Test
    fun `nom court - sans le prefixe de l'entrepot`() {
        assertEquals("MAGASIN CENTRAL PF", ConnexionOdoo.nomCourt(EmplacementDistant(8, "WH/MAGASIN CENTRAL PF"), entrepot))
        assertEquals("AUTRE/STOCK", ConnexionOdoo.nomCourt(EmplacementDistant(9, "AUTRE/STOCK"), entrepot))
        assertEquals("WH/", ConnexionOdoo.nomCourt(EmplacementDistant(9, "WH/"), entrepot))
    }

    // ---- Test de l'adresse ----

    @Test
    fun `adresse - odoo-api accepte, Nirgescom refuse`() {
        assertNull(ConnexionOdoo.problemeSante(ResultatSante.Ok("1.0", Catalogue.ODOO)))
        assertEquals(
            ConnexionOdoo.MESSAGE_SERVEUR_NIRGESCOM,
            ConnexionOdoo.problemeSante(ResultatSante.Ok("1.4.0", Catalogue.NIRGESCOM)),
        )
        assertTrue(ConnexionOdoo.problemeSante(ResultatSante.Injoignable("timeout"))!!.contains("timeout"))
    }

    // ---- Réponses de POST /connexion ----

    private val ouverte = ConnexionDistante("jeton", "2026-11-16T22:00:00", UtilisateurOdooDistant(7, "awa", "Awa Diallo"))

    @Test
    fun `connexion - 200 lu est un succes, 200 illisible non`() {
        assertEquals(ResultatConnexion.Ok(ouverte), ReponsesConnexion.connexion(200, null, ouverte))
        assertTrue(ReponsesConnexion.connexion(200, null, null) is ResultatConnexion.ReponseInattendue)
    }

    @Test
    fun `connexion - 401 mauvais mot de passe, message fixe`() {
        val r = ReponsesConnexion.connexion(401, DetailApi.Texte("Invalid credentials"), null)
        assertEquals(ResultatConnexion.Refusee(ReponsesConnexion.MESSAGE_REFUSEE), r)
        assertEquals(ReponsesConnexion.MESSAGE_REFUSEE, ConnexionOdoo.messageConnexion(r))
    }

    @Test
    fun `connexion - 403 garde le texte du serveur, qui dit pourquoi`() {
        val texte = "Aucun entrepôt d'inventaire n'est coché pour ce compte."
        assertEquals(
            ResultatConnexion.NonAutorisee(texte),
            ReponsesConnexion.connexion(403, DetailApi.Texte(texte), null),
        )
    }

    @Test
    fun `connexion - 429, 422, 503 et autres`() {
        assertEquals(
            ResultatConnexion.TropDEssais(ReponsesConnexion.MESSAGE_TROP_D_ESSAIS),
            ReponsesConnexion.connexion(429, null, null),
        )
        assertTrue(ReponsesConnexion.connexion(422, null, null) is ResultatConnexion.Invalide)
        assertTrue(ReponsesConnexion.connexion(503, null, null) is ResultatConnexion.Indisponible)
        assertEquals(ResultatConnexion.ReponseInattendue(500, ""), ReponsesConnexion.connexion(500, null, null))
    }

    @Test
    fun `catalogue - l'emplacement choisi part en parametre`() {
        assertEquals("/api/catalog?emplacement=8", ReponsesConnexion.cheminCatalogue(8))
        assertEquals("/api/catalog", ReponsesConnexion.cheminCatalogue(null))
    }

    // ---- Accueil ----

    @Test
    fun `accueil - l'emplacement et le magasinier connecte`() {
        assertEquals("WH/MAGASIN CENTRAL PF · Awa Diallo", ResumeAccueil.sousTitre("WH/MAGASIN CENTRAL PF", "Awa Diallo"))
        assertEquals("DEPOT CENTRAL", ResumeAccueil.sousTitre("DEPOT CENTRAL", ""))
        assertEquals("Aucun dépôt réglé", ResumeAccueil.sousTitre("", ""))
    }
}
