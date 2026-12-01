package com.jdcosmetics.stockcollect.data.remote

import org.junit.Assert.*
import org.junit.Test

/**
 * Correspondance « code HTTP + corps décodé → résultat » (SPEC nirgescom-api §4, 23/09).
 *
 * Les corps sont donnés déjà décodés : `org.json` n'est qu'un bouchon dans les tests JVM. Un
 * corps vide ou non JSON se décode en `detail = null`, c'est ce cas qui est rejoué ici.
 */
class ReponsesNirgescomTest {

    private fun texte(t: String) = DetailApi.Texte(t)

    // --- POST /documents ---------------------------------------------------------------------

    @Test
    fun `envoi 201 est un succes avec ses compteurs`() {
        val r = ReponsesNirgescom.envoi(201, null, RecapEnvoi(12, 12, 0))
        assertEquals(ResultatEnvoi.Ok(12, 12, 0), r)
    }

    @Test
    fun `envoi 201 avec toutes les lignes ignorees reste un succes`() {
        val r = ReponsesNirgescom.envoi(201, null, RecapEnvoi(40, 0, 40))
        assertEquals(ResultatEnvoi.Ok(40, 0, 40), r)
    }

    @Test
    fun `envoi 201 au corps illisible reste un succes`() {
        assertEquals(ResultatEnvoi.Ok(-1, -1, -1), ReponsesNirgescom.envoi(201, null, null))
    }

    @Test
    fun `envoi 401 est une cle refusee`() {
        val r = ReponsesNirgescom.envoi(401, texte("Cle d'API absente ou inconnue"), null)
        assertEquals(ResultatEnvoi.CleRefusee("Cle d'API absente ou inconnue"), r)
    }

    @Test
    fun `envoi 403 magasin est un magasin refuse`() {
        val d = texte("Magasin 'DEPOT SUPER MARCHE PREVA' non autorise pour cette cle")
        val r = ReponsesNirgescom.envoi(403, d, null)
        assertTrue(r is ResultatEnvoi.MagasinRefuse)
        assertEquals(d.texte, (r as ResultatEnvoi.MagasinRefuse).detail)
    }

    @Test
    fun `envoi 403 session_id d'un autre magasin est distingue du 403 magasin`() {
        val d = texte(
            "session_id '8f3c2a1e-4b7d-4f6a-9c2e-1d5b7a9e3f01' appartient a un autre magasin"
        )
        val r = ReponsesNirgescom.envoi(403, d, null)
        assertTrue(r is ResultatEnvoi.SessionAutreMagasin)
        assertEquals(d.texte, (r as ResultatEnvoi.SessionAutreMagasin).detail)
    }

    @Test
    fun `envoi 403 num_document est distingue du 403 magasin et du 403 session`() {
        // Texte exact de routes/documents.py (TASK-19) : l'identifiant de tablette réglé à la
        // création n'est pas celui de la clé, le message doit le dire.
        val d = texte(
            "num_document 'CMD-22020104-T3-20260908-0007' ne correspond pas a cette cle " +
                "(prefixe attendu : CMD-22020104-T2-)"
        )
        val r = ReponsesNirgescom.envoi(403, d, null)
        assertTrue(r is ResultatEnvoi.NumDocumentRefuse)
        assertEquals(d.texte, (r as ResultatEnvoi.NumDocumentRefuse).detail)
        assertTrue(ReponsesNirgescom.estNumDocumentRefuse(d))
        assertFalse(ReponsesNirgescom.estSessionAutreMagasin(d))
    }

    @Test
    fun `envoi 403 magasin ou session n'est pas un refus de num_document`() {
        assertFalse(
            ReponsesNirgescom.estNumDocumentRefuse(
                texte("Magasin 'DEPOT SUPER MARCHE PREVA' non autorise pour cette cle")
            )
        )
        assertFalse(
            ReponsesNirgescom.estNumDocumentRefuse(
                texte("session_id '8f3c2a1e-4b7d-4f6a-9c2e-1d5b7a9e3f01' appartient a un autre magasin")
            )
        )
        assertFalse(ReponsesNirgescom.estNumDocumentRefuse(null))
    }

    @Test
    fun `envoi 403 sans corps est un magasin refuse avec message par defaut`() {
        val r = ReponsesNirgescom.envoi(403, null, null)
        assertEquals(ResultatEnvoi.MagasinRefuse("Magasin non autorisé pour cette clé."), r)
    }

    @Test
    fun `envoi 422 detail liste met un champ par ligne`() {
        val d = DetailApi.Champs(
            listOf(
                ErreurChamp("lignes[0].code_produit", "ne doit ni commencer ni finir par un espace"),
                ErreurChamp("lignes[3].quantite", "accepte au maximum 3 decimales")
            )
        )
        val r = ReponsesNirgescom.envoi(422, d, null)
        assertEquals(
            ResultatEnvoi.Invalide(
                "lignes[0].code_produit : ne doit ni commencer ni finir par un espace\n" +
                    "lignes[3].quantite : accepte au maximum 3 decimales"
            ),
            r
        )
    }

    @Test
    fun `envoi 422 detail chaine est repris tel quel`() {
        val r = ReponsesNirgescom.envoi(422, texte("JSON invalide"), null)
        assertEquals(ResultatEnvoi.Invalide("JSON invalide"), r)
    }

    @Test
    fun `envoi 422 detail liste vide retombe sur le message par defaut`() {
        val r = ReponsesNirgescom.envoi(422, DetailApi.Champs(emptyList()), null)
        assertEquals(ResultatEnvoi.Invalide("Données refusées par le serveur."), r)
    }

    @Test
    fun `envoi 400 n'est pas reessayable`() {
        assertTrue(ReponsesNirgescom.envoi(400, texte("JSON mal forme"), null) is ResultatEnvoi.Invalide)
    }

    @Test
    fun `envoi 500 est une configuration serveur et non une indisponibilite`() {
        val r = ReponsesNirgescom.envoi(500, texte("Configuration de la cle incorrecte"), null)
        assertEquals(ResultatEnvoi.ConfigurationServeur("Configuration de la cle incorrecte"), r)
    }

    @Test
    fun `envoi 500 sans corps reste une configuration serveur`() {
        assertTrue(ReponsesNirgescom.envoi(500, null, null) is ResultatEnvoi.ConfigurationServeur)
    }

    @Test
    fun `envoi 503 est une indisponibilite`() {
        val r = ReponsesNirgescom.envoi(503, null, null)
        assertEquals(
            ResultatEnvoi.Indisponible("Le serveur ne peut pas enregistrer pour l'instant."), r
        )
    }

    @Test
    fun `envoi code inconnu sans corps est une reponse inattendue au detail vide`() {
        assertEquals(ResultatEnvoi.ReponseInattendue(502, ""), ReponsesNirgescom.envoi(502, null, null))
    }

    // --- GET /documents/{session_id} ---------------------------------------------------------

    private val etat = EtatDocument(2, 0, 1, 1, "2026-09-08T16:43:12", listOf("1001099999 : x"))

    @Test
    fun `etat 200 lisible`() {
        assertEquals(ResultatEtat.Ok(etat), ReponsesNirgescom.etat(200, null, etat))
    }

    @Test
    fun `etat 200 illisible est une reponse inattendue`() {
        assertEquals(
            ResultatEtat.ReponseInattendue(200, "Réponse illisible."),
            ReponsesNirgescom.etat(200, null, null)
        )
    }

    @Test
    fun `etat 404 est une session inconnue`() {
        val d = texte("Aucune ligne pour cette session")
        assertEquals(ResultatEtat.Inconnue, ReponsesNirgescom.etat(404, d, null))
    }

    @Test
    fun `etat 401 est une cle refusee`() {
        assertTrue(ReponsesNirgescom.etat(401, null, null) is ResultatEtat.CleRefusee)
    }

    @Test
    fun `etat 403 est une session non autorisee, pas une cle refusee`() {
        val r = ReponsesNirgescom.etat(403, texte("Session non autorisee pour cette cle"), null)
        assertEquals(ResultatEtat.NonAutorisee("Session non autorisee pour cette cle"), r)
    }

    @Test
    fun `etat 422 est un identifiant invalide`() {
        val d = DetailApi.Champs(listOf(ErreurChamp("session_id", "doit etre un UUID")))
        assertEquals(
            ResultatEtat.IdentifiantInvalide("session_id : doit etre un UUID"),
            ReponsesNirgescom.etat(422, d, null)
        )
    }

    @Test
    fun `etat 500 est une configuration serveur`() {
        assertTrue(ReponsesNirgescom.etat(500, null, null) is ResultatEtat.ConfigurationServeur)
    }

    @Test
    fun `etat 503 est une indisponibilite`() {
        assertTrue(ReponsesNirgescom.etat(503, null, null) is ResultatEtat.Indisponible)
    }

    // --- GET /magasins -----------------------------------------------------------------------

    @Test
    fun `magasins 200 garde les codes tels quels, numeriques ou non`() {
        val liste = listOf(
            MagasinDistant("22020104", "DEPOT SUPER MARCHE PREVA"),
            MagasinDistant("220301A1", null)
        )
        assertEquals(
            ResultatMagasins.Ok(liste, "\"abc\""),
            ReponsesNirgescom.magasins(200, null, liste, "\"abc\"")
        )
    }

    @Test
    fun `magasins 200 illisible n'est pas une liste vide`() {
        assertTrue(
            ReponsesNirgescom.magasins(200, null, null, null) is ResultatMagasins.ReponseInattendue
        )
    }

    @Test
    fun `magasins 304 est un succes`() {
        assertEquals(ResultatMagasins.Inchangee, ReponsesNirgescom.magasins(304, null, null, null))
    }

    @Test
    fun `magasins 500 est une configuration serveur, 503 une base injoignable`() {
        val d = texte("Configuration de la base incorrecte")
        assertEquals(
            ResultatMagasins.ConfigurationServeur("Configuration de la base incorrecte"),
            ReponsesNirgescom.magasins(500, d, null, null)
        )
        assertTrue(ReponsesNirgescom.magasins(503, null, null, null) is ResultatMagasins.ApiSansBase)
    }

    // --- GET /catalog et GET /codes-barres ----------------------------------------------------

    private val article = ArticleDistant("1001010033", "6291106811234", "CREME MAINS", 1500.0)

    @Test
    fun `referentiel 200 est un succes qui porte son ETag`() {
        val r = ReponsesNirgescom.referentiel(200, null, listOf(article), "\"abc\"")
        assertEquals(ResultatReferentiel.Ok(listOf(article), "\"abc\""), r)
    }

    @Test
    fun `referentiel 200 sans ETag ou avec un ETag blanc garde null`() {
        val r = ReponsesNirgescom.referentiel(200, null, listOf(article), "  ")
        assertEquals(ResultatReferentiel.Ok(listOf(article), null), r)
    }

    @Test
    fun `referentiel 200 vide reste un succes, la decision revient a l'import`() {
        val r = ReponsesNirgescom.referentiel(200, null, emptyList<CodeBarreDistant>(), "\"e\"")
        assertEquals(ResultatReferentiel.Ok(emptyList<CodeBarreDistant>(), "\"e\""), r)
    }

    @Test
    fun `referentiel 200 illisible n'est pas une liste vide`() {
        val r = ReponsesNirgescom.referentiel<List<ArticleDistant>>(200, null, null, "\"e\"")
        assertTrue(r is ResultatReferentiel.ReponseInattendue)
        assertEquals(200, (r as ResultatReferentiel.ReponseInattendue).code)
    }

    @Test
    fun `referentiel 304 est un succes sans donnees`() {
        assertEquals(
            ResultatReferentiel.Inchange,
            ReponsesNirgescom.referentiel<List<ArticleDistant>>(304, null, null, "\"e\"")
        )
    }

    @Test
    fun `referentiel 401 403 422 500 503 sont distingues avec leur detail`() {
        fun r(code: Int, t: String) =
            ReponsesNirgescom.referentiel<List<ArticleDistant>>(code, texte(t), null, null)

        assertEquals(
            ResultatReferentiel.CleRefusee("Cle d'API absente ou inconnue"),
            r(401, "Cle d'API absente ou inconnue")
        )
        assertEquals(ResultatReferentiel.NonAutorise("interdit"), r(403, "interdit"))
        assertEquals(
            ResultatReferentiel.ParametreRefuse("parametre inconnu (acceptes : aucun)"),
            r(422, "parametre inconnu (acceptes : aucun)")
        )
        assertEquals(
            ResultatReferentiel.ConfigurationServeur("Configuration de la cle incorrecte"),
            r(500, "Configuration de la cle incorrecte")
        )
        assertEquals(ResultatReferentiel.Indisponible("Base injoignable"), r(503, "Base injoignable"))
    }

    @Test
    fun `referentiel 422 en liste de champs garde une ligne par champ`() {
        val d = DetailApi.Champs(listOf(ErreurChamp("limite", "parametre inconnu")))
        val r = ReponsesNirgescom.referentiel<List<ArticleDistant>>(422, d, null, null)
        assertEquals(ResultatReferentiel.ParametreRefuse("limite : parametre inconnu"), r)
    }

    @Test
    fun `referentiel sans detail a un texte par defaut, code inconnu inattendu`() {
        val r401 = ReponsesNirgescom.referentiel<List<ArticleDistant>>(401, null, null, null)
        assertTrue((r401 as ResultatReferentiel.CleRefusee).detail.isNotBlank())
        val r500 = ReponsesNirgescom.referentiel<List<ArticleDistant>>(500, null, null, null)
        assertTrue((r500 as ResultatReferentiel.ConfigurationServeur).detail.isNotBlank())
        assertEquals(
            ResultatReferentiel.ReponseInattendue(418, ""),
            ReponsesNirgescom.referentiel<List<ArticleDistant>>(418, null, null, null)
        )
    }

    // --- URL ---------------------------------------------------------------------------------

    @Test
    fun `url sans parametre de requete ni double barre`() {
        val u = ReponsesNirgescom.url(
            " http://192.168.1.10:8000/ ", "/api/documents/8f3c2a1e-4b7d-4f6a-9c2e-1d5b7a9e3f01"
        )
        assertEquals("http://192.168.1.10:8000/api/documents/8f3c2a1e-4b7d-4f6a-9c2e-1d5b7a9e3f01", u)
        assertFalse(u.contains('?'))
    }

    // --- GET /stock (TASK-20) -----------------------------------------------------------------

    @Test
    fun `stock, magasin est le seul parametre et le code est encode`() {
        assertEquals("/api/stock?magasin=22020104", ReponsesNirgescom.cheminStock("22020104"))
        assertEquals("/api/stock?magasin=220301A1", ReponsesNirgescom.cheminStock("220301A1"))
        // Texte opaque : rien ne garantit qu'il reste alphanumérique.
        assertEquals("/api/stock?magasin=A+B%26C%3D1", ReponsesNirgescom.cheminStock("A B&C=1"))
        assertEquals(
            "http://192.168.1.10:8000/api/stock?magasin=22020104",
            ReponsesNirgescom.url("http://192.168.1.10:8000/", ReponsesNirgescom.cheminStock("22020104"))
        )
    }

    @Test
    fun `stock d'un article, code_produit est le seul parametre et le code est encode`() {
        assertEquals("/api/stock?code_produit=1001010033", ReponsesNirgescom.cheminStockArticle("1001010033"))
        assertEquals("/api/stock?code_produit=A+B%26magasin%3D1", ReponsesNirgescom.cheminStockArticle("A B&magasin=1"))
        assertEquals("/api/stock?code_produit=%C3%89T%C3%89", ReponsesNirgescom.cheminStockArticle("ÉTÉ"))
        val u = ReponsesNirgescom.url("http://192.168.1.10:8000/", ReponsesNirgescom.cheminStockArticle("1001"))
        assertEquals("http://192.168.1.10:8000/api/stock?code_produit=1001", u)
        assertFalse(u.contains("magasin="))
    }

    @Test
    fun `stock 200 porte ses lignes, arrete_le et son ETag`() {
        val stock = StockDistant(listOf(LigneStockDistante("1001010033", -2.0)), "2026-09-09T14:20:00")
        assertEquals(
            ResultatReferentiel.Ok(stock, "\"st\""),
            ReponsesNirgescom.referentiel(200, null, stock, "\"st\"")
        )
    }

    @Test
    fun `stock, codes HTTP classes comme les autres routes`() {
        fun r(code: Int, detail: DetailApi? = null) =
            ReponsesNirgescom.referentiel<StockDistant>(code, detail, null, null)

        assertEquals(ResultatReferentiel.Inchange, r(304))
        assertEquals(ResultatReferentiel.CleRefusee("Cle d'API absente ou inconnue"), r(401, texte("Cle d'API absente ou inconnue")))
        assertTrue(r(403) is ResultatReferentiel.NonAutorise)
        assertEquals(
            ResultatReferentiel.ParametreRefuse("parametre inconnu (acceptes : magasin, code_produit)"),
            r(422, texte("parametre inconnu (acceptes : magasin, code_produit)"))
        )
        assertTrue(r(500) is ResultatReferentiel.ConfigurationServeur)
        assertTrue(r(503) is ResultatReferentiel.Indisponible)
        // Un 200 illisible n'est pas un stock vide.
        assertTrue(r(200) is ResultatReferentiel.ReponseInattendue)
    }

    @Test
    fun `message d'un detail absent ou blanc est null`() {
        assertNull(ReponsesNirgescom.message(null))
        assertNull(ReponsesNirgescom.message(texte("  ")))
    }

    // --- GET /recettes (TASK-26, SPEC §4.7) -----------------------------------------------------

    @Test
    fun `chemin des recettes toujours borne par du et au`() {
        val du = java.time.LocalDate.of(2026, 10, 15)
        val au = java.time.LocalDate.of(2026, 10, 21)
        assertEquals("/api/recettes?du=2026-10-15&au=2026-10-21", ReponsesNirgescom.cheminRecettes(du, au))
        assertEquals("/api/recettes?du=2026-10-15&au=2026-10-21", ReponsesNirgescom.cheminRecettes(du, au, "  "))
        assertEquals(
            "http://192.168.1.10:8000/api/recettes?du=2026-10-15&au=2026-10-21&caisse=220201C1",
            ReponsesNirgescom.url("http://192.168.1.10:8000/", ReponsesNirgescom.cheminRecettes(du, au, "220201C1")),
        )
    }

    @Test
    fun `code caisse encode, aucun autre parametre`() {
        val jour = java.time.LocalDate.of(2025, 1, 2)
        val chemin = ReponsesNirgescom.cheminRecettes(jour, jour, "A B&par=caisse")
        assertEquals("/api/recettes?du=2025-01-02&au=2025-01-02&caisse=A+B%26par%3Dcaisse", chemin)
        val noms = chemin.substringAfter('?').split('&').map { it.substringBefore('=') }
        assertEquals(listOf("du", "au", "caisse"), noms)
    }

    @Test
    fun `recettes 422 explique le champ refuse`() {
        val d = DetailApi.Champs(listOf(ErreurChamp("au", "doit etre posterieur ou egal a du")))
        val r = ReponsesNirgescom.referentiel<Any>(422, d, null, null)
        assertEquals(ResultatReferentiel.ParametreRefuse("au : doit etre posterieur ou egal a du"), r)
    }

    @Test
    fun `recettes 500 et 503 distingues`() {
        assertTrue(ReponsesNirgescom.referentiel<Any>(500, null, null, null) is ResultatReferentiel.ConfigurationServeur)
        assertTrue(ReponsesNirgescom.referentiel<Any>(503, null, null, null) is ResultatReferentiel.Indisponible)
    }
}
