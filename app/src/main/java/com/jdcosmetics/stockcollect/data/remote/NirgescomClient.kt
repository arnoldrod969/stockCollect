package com.jdcosmetics.stockcollect.data.remote

import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import android.util.JsonReader
import android.util.JsonToken
import android.util.MalformedJsonException
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Résultat d'un test de connexion, tel que l'écran Paramètres doit le raconter à l'opérateur.
 *
 * Les cas sont distingués parce qu'ils appellent des gestes différents : une URL fautive se
 * corrige à l'écran, un serveur injoignable se règle côté WiFi, une base injoignable côté serveur
 * n'est pas du ressort du magasinier et doit remonter à l'IT.
 */
sealed class ResultatSante {
    /**
     * [systeme] : [Catalogue.ODOO] si le serveur est odoo-api (sa réponse porte la clé `odoo`),
     * [Catalogue.NIRGESCOM] sinon (TASK-32).
     */
    data class Ok(val version: String, val systeme: String = Catalogue.NIRGESCOM) : ResultatSante()

    /** L'API répond mais sa base est injoignable — `503`, `"db": "unreachable"` (SPEC §4.1). */
    data class ApiSansBase(val detail: String) : ResultatSante()

    data class Injoignable(val detail: String) : ResultatSante()
    data class UrlInvalide(val detail: String) : ResultatSante()
    data class ReponseInattendue(val code: Int) : ResultatSante()
}

/**
 * Un dépôt tel que `GET /magasins` le renvoie. `nomMagasin` est nullable côté API.
 *
 * `codeMagasin` est le `siCode` Nirgescom, traité comme un texte opaque : les codes réels sont
 * surtout numériques (`22020104`) mais pas tous (`220301A1`). Rien dans l'app ne doit en supposer
 * le format.
 */
data class MagasinDistant(val codeMagasin: String, val nomMagasin: String?)

/**
 * Résultat d'une récupération de la liste des dépôts.
 *
 * [Inchangee] est un **succès** : le serveur a répondu `304`, la liste en cache est à jour. Le
 * distinguer de [Ok] évite de réécrire la base pour rien et permet de le dire à l'opérateur.
 */
sealed class ResultatMagasins {
    data class Ok(val magasins: List<MagasinDistant>, val etag: String?) : ResultatMagasins()
    object Inchangee : ResultatMagasins()

    /** `401` : la clé d'API est refusée. Rien à voir avec le réseau, d'où un cas à part. */
    data class CleRefusee(val detail: String) : ResultatMagasins()

    /** `503` : l'API répond mais ne joint pas sa base. Se réessaie plus tard. */
    data class ApiSansBase(val detail: String) : ResultatMagasins()

    /**
     * `500` : serveur mal configuré — vue absente, `GRANT` incomplet, clé sans `code_magasin`
     * valide (SPEC §4.2 et §4.6). Ni la tablette ni un réessai n'y peuvent rien.
     */
    data class ConfigurationServeur(val detail: String) : ResultatMagasins()

    data class Injoignable(val detail: String) : ResultatMagasins()
    data class UrlInvalide(val detail: String) : ResultatMagasins()
    data class ReponseInattendue(val code: Int, val detail: String) : ResultatMagasins()
}

/**
 * Ce que l'API a fait d'un envoi.
 *
 * [Ok] couvre **tout** `201`, y compris un renvoi intégral où `lignesIgnorees` vaut le total : le
 * contrat §4.2 le dit explicitement, les doublons sont ignorés et non rejetés. Traiter ce cas comme
 * une erreur ferait réessayer indéfiniment une session pourtant arrivée.
 */
sealed class ResultatEnvoi {
    data class Ok(val recues: Int, val inserees: Int, val ignorees: Int) : ResultatEnvoi()

    /** `403` : le magasin envoyé ne correspond pas à celui de la clé. */
    data class MagasinRefuse(val detail: String) : ResultatEnvoi()

    /**
     * `403` : ce `session_id` est déjà rangé sous un autre magasin — la session a été envoyée
     * une première fois avec la clé d'un autre dépôt. Réessayer ne la déplacera pas.
     */
    data class SessionAutreMagasin(val detail: String) : ResultatEnvoi()

    /**
     * `403` : le préfixe `CMD-<code_magasin>-<tablette>-` du `num_document` d'une pré-commande
     * n'est pas celui de la clé — l'identifiant de tablette (ou le dépôt) réglé à la création
     * n'est pas celui que le serveur associe à la clé. Le numéro étant figé, réessayer n'y fait rien.
     */
    data class NumDocumentRefuse(val detail: String) : ResultatEnvoi()

    data class CleRefusee(val detail: String) : ResultatEnvoi()

    /** `422` (validation, détail par champ) ou `400`. Inutile de réessayer tel quel. */
    data class Invalide(val detail: String) : ResultatEnvoi()

    /**
     * `500` : clé sans `code_magasin` valide (« Configuration de la cle incorrecte »), base mal
     * configurée ou erreur interne. **Pas** réessayable en l'état : il faut intervenir sur le
     * serveur (SPEC §4.2).
     */
    data class ConfigurationServeur(val detail: String) : ResultatEnvoi()

    /** `503` : base injoignable. Le seul refus serveur qui se réessaie. */
    data class Indisponible(val detail: String) : ResultatEnvoi()

    data class Injoignable(val detail: String) : ResultatEnvoi()
    data class UrlInvalide(val detail: String) : ResultatEnvoi()
    data class ReponseInattendue(val code: Int, val detail: String) : ResultatEnvoi()
}

/**
 * Un article tel que `GET /catalog` le renvoie (SPEC §8), réduit aux champs que la tablette garde.
 *
 * Tout est nullable : ce sont les colonnes de la vue `liste_article`, que rien ne garantit
 * remplies. Les contrôles (code absent, nom trop long, caractères refusés) sont ceux de l'import
 * CSV et se font plus loin, dans `CsvImportService`, pas au décodage.
 *
 * Les cinq autres niveaux de prix, `reference_origine` et `prix_revient` sont ignorés : l'app n'a
 * qu'une colonne `prix`, et c'est `prix_detail`, le prix rayon, qui y va.
 */
data class ArticleDistant(
    val codeProduit: String?,
    val codeBarre: String?,
    val nomProduit: String?,
    val prixDetail: Double?
)

/**
 * Un article du catalogue Odoo, tel que `GET /catalog` d'odoo-api le sert (TASK-32). En plus des
 * champs Nirgescom : l'id du produit dans Odoo (seul identifiant unique), l'unité, le suivi par
 * lot et les lots en stock dans l'emplacement du magasin de la clé. Nullable comme
 * [ArticleDistant] : les contrôles se font à l'import, pas au décodage.
 */
data class ArticleOdooDistant(
    val idProduitOdoo: Long?,
    val codeProduit: String?,
    val codeBarre: String?,
    val nomProduit: String?,
    val unite: String?,
    val suiviLot: Boolean,
    val lots: List<String>,
    val prixDetail: Double?,
    /** Quantité en stock dans l'emplacement demandé (TASK-33.4), `null` sans emplacement. */
    val stock: Double? = null
)

/**
 * Le corps d'un `200` de `GET /catalog` d'odoo-api (TASK-33.4) : les articles, et d'où viennent
 * leurs lots et leur stock — [luLe], l'heure de lecture dans Odoo (ISO sans fuseau, heure du
 * serveur), et [emplacementNom], l'emplacement lu (`null` sans emplacement).
 */
data class CatalogueOdooDistant(
    val articles: List<ArticleOdooDistant>,
    val luLe: String?,
    val emplacementNom: String?
)

/** Une correspondance code-barres secondaire → code produit (`GET /codes-barres`, SPEC §8). */
data class CodeBarreDistant(val codeBarre: String?, val codeProduit: String?)

/**
 * Résultat d'une consultation d'un référentiel mis en cache par `ETag` — `GET /catalog` et
 * `GET /codes-barres`, qui répondent de la même façon (SPEC §4.6 et §8).
 *
 * [Inchange] est un **succès** : `304`, la copie locale est à jour, il n'y a rien à réécrire.
 */
sealed class ResultatReferentiel<out T> {
    data class Ok<T>(val donnees: T, val etag: String?) : ResultatReferentiel<T>()
    object Inchange : ResultatReferentiel<Nothing>()

    /** `401` : clé absente ou inconnue. */
    data class CleRefusee(val detail: String) : ResultatReferentiel<Nothing>()

    /** `403` : la route n'en renvoie pas aujourd'hui, mais la clé serait alors en cause. */
    data class NonAutorise(val detail: String) : ResultatReferentiel<Nothing>()

    /**
     * `422` : paramètre de requête inconnu (SPEC §4.6). L'app n'en envoie aucun : si ça arrive,
     * l'app et l'API ne parlent plus le même contrat.
     */
    data class ParametreRefuse(val detail: String) : ResultatReferentiel<Nothing>()

    /** `500` : clé sans `code_magasin` valide, vue absente… Pas réessayable en l'état. */
    data class ConfigurationServeur(val detail: String) : ResultatReferentiel<Nothing>()

    /** `503` : base injoignable. Se réessaie plus tard. */
    data class Indisponible(val detail: String) : ResultatReferentiel<Nothing>()

    data class Injoignable(val detail: String) : ResultatReferentiel<Nothing>()
    data class UrlInvalide(val detail: String) : ResultatReferentiel<Nothing>()
    data class ReponseInattendue(val code: Int, val detail: String) : ResultatReferentiel<Nothing>()
}

/** État d'une session côté Nirgescom (`GET /documents/{session_id}`). */
data class EtatDocument(
    val total: Int,
    val enAttente: Int,
    val traite: Int,
    val erreur: Int,
    val dateReception: String?,
    val erreurs: List<String>
)

sealed class ResultatEtat {
    data class Ok(val etat: EtatDocument) : ResultatEtat()

    /** `404` : l'API ne connaît aucune ligne pour cette session. */
    object Inconnue : ResultatEtat()

    /** `401` : clé absente ou inconnue. */
    data class CleRefusee(val detail: String) : ResultatEtat()

    /** `403` : la session appartient à un autre magasin que celui de la clé. */
    data class NonAutorisee(val detail: String) : ResultatEtat()

    /** `422` : l'identifiant de session n'est pas un UUID. */
    data class IdentifiantInvalide(val detail: String) : ResultatEtat()

    /** `500` : serveur mal configuré, voir [ResultatEnvoi.ConfigurationServeur]. */
    data class ConfigurationServeur(val detail: String) : ResultatEtat()

    /** `503` : base injoignable. */
    data class Indisponible(val detail: String) : ResultatEtat()

    data class Injoignable(val detail: String) : ResultatEtat()
    data class ReponseInattendue(val code: Int, val detail: String) : ResultatEtat()
}

/**
 * Client HTTP de l'API Nirgescom.
 *
 * `HttpURLConnection` plutôt qu'OkHttp ou Retrofit : six appels, en clair, sur un LAN, sans
 * authentification négociée ni retry automatique à câbler. Une pile HTTP complète grossirait l'APK
 * et demanderait des keep rules R8 supplémentaires pour un bénéfice nul à cette échelle. Le seuil
 * serait un vrai besoin de streaming, de reprise, ou d'intercepteurs.
 *
 * Ce fichier ne fait que les E/S et le décodage JSON ; ce que veut dire un code HTTP est décidé
 * par [ReponsesNirgescom], testable sans réseau ni SDK Android.
 */
@Singleton
class NirgescomClient @Inject constructor(private val parametres: ParametresSync) {

    /**
     * `GET /health` — sans authentification (SPEC §4.1), ce qui en fait justement un bon test :
     * il isole un problème de réseau d'un problème de clé d'API.
     */
    suspend fun tester(urlRacine: String): ResultatSante = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(urlRacine, CHEMIN_SANTE))
        } catch (e: MalformedURLException) {
            return@withContext ResultatSante.UrlInvalide(
                "Adresse illisible. Attendu : http://192.168.1.10:8000"
            )
        }

        var connexion: HttpURLConnection? = null
        try {
            connexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = DELAI_MS
                readTimeout = DELAI_MS
            }
            val code = connexion.responseCode
            val corps = lireCorps(connexion, code)

            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val json = runCatching { JSONObject(corps) }.getOrNull()
                    val cles = json?.keys()?.asSequence()?.toSet().orEmpty()
                    val systeme = ReponsesNirgescom.systemeDepuisSante(cles)
                    val version = json?.let {
                        if (systeme == Catalogue.ODOO) it.optString("version_odoo", "?")
                        else it.optString("version", "?")
                    } ?: "?"
                    ResultatSante.Ok(version, systeme)
                }
                HttpURLConnection.HTTP_UNAVAILABLE -> {
                    val db = runCatching { JSONObject(corps).optString("db", "?") }.getOrDefault("?")
                    ResultatSante.ApiSansBase("L'API répond mais sa base est « $db ».")
                }
                else -> ResultatSante.ReponseInattendue(code)
            }
        } catch (e: SocketTimeoutException) {
            ResultatSante.Injoignable("Pas de réponse après ${DELAI_MS / 1000} s.")
        } catch (e: IOException) {
            ResultatSante.Injoignable(e.message ?: "Serveur injoignable.")
        } finally {
            connexion?.disconnect()
        }
    }

    /** Teste l'adresse déjà enregistrée. */
    suspend fun tester(): ResultatSante = tester(parametres.urlApi)

    /**
     * `GET /magasins` — authentifié, contrairement à `/health` (SPEC §9).
     *
     * L'`ETag` du dernier appel est rejoué en `If-None-Match` : le serveur répond alors `304` sans
     * corps, ce qui évite de réécrire la table pour une liste identique. L'appelant reçoit
     * [ResultatMagasins.Inchangee] et n'a rien à faire.
     */
    suspend fun recupererMagasins(
        urlRacine: String = parametres.urlApi,
        cleApi: String = parametres.cleApi,
        etag: String = parametres.etagMagasins
    ): ResultatMagasins = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(urlRacine, CHEMIN_MAGASINS))
        } catch (e: MalformedURLException) {
            return@withContext ResultatMagasins.UrlInvalide(
                "Adresse illisible. Attendu : http://192.168.1.10:8000"
            )
        }

        var connexion: HttpURLConnection? = null
        try {
            connexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = DELAI_MS
                readTimeout = DELAI_MS
                setRequestProperty(EN_TETE_CLE, cleApi)
                if (etag.isNotBlank()) setRequestProperty("If-None-Match", etag)
            }
            val code = connexion.responseCode
            val corps = lireCorps(connexion, code)
            val magasins = if (code == HttpURLConnection.HTTP_OK) lireMagasins(corps) else null

            ReponsesNirgescom.magasins(
                code, lireDetail(corps), magasins, connexion.getHeaderField("ETag")
            )
        } catch (e: SocketTimeoutException) {
            ResultatMagasins.Injoignable("Pas de réponse après ${DELAI_MS / 1000} s.")
        } catch (e: IOException) {
            ResultatMagasins.Injoignable(e.message ?: "Serveur injoignable.")
        } finally {
            connexion?.disconnect()
        }
    }

    /** `null` sur un corps illisible, que [ReponsesNirgescom.magasins] traite en réponse inattendue. */
    private fun lireMagasins(corps: String): List<MagasinDistant>? = try {
        val tableau = JSONObject(corps).getJSONArray("magasins")
        (0 until tableau.length()).map { i ->
            val objet = tableau.getJSONObject(i)
            MagasinDistant(
                codeMagasin = objet.getString("code_magasin"),
                // optString rendrait "null" (la chaîne) sur un null JSON.
                nomMagasin = if (objet.isNull("nom_magasin")) null
                else objet.getString("nom_magasin")
            )
        }
    } catch (e: org.json.JSONException) {
        null
    }

    /**
     * `GET /catalog` — les articles du dépôt de la clé (SPEC §8). Aucun paramètre : la route n'en
     * accepte pas et répond `422` au moindre (SPEC §4.6).
     *
     * [etag] vide : pas d'`If-None-Match`, le catalogue complet revient. C'est à l'appelant de
     * décider quand rejouer l'ETag — seulement si la copie locale correspond encore à cette
     * version-là.
     */
    suspend fun recupererCatalogue(etag: String): ResultatReferentiel<List<ArticleDistant>> =
        recupererReferentiel(CHEMIN_CATALOGUE, etag) { lecteur ->
            lireTableau(lecteur, "articles") { lireArticle(it) }
        }

    /**
     * `GET /catalog` d'**odoo-api** (TASK-32) : même route, mêmes codes HTTP et même ETag que
     * [recupererCatalogue], articles décodés avec leurs champs Odoo. Avec [emplacementId]
     * (connexion par compte, TASK-33.2), les lots sont ceux de cet emplacement.
     */
    suspend fun recupererCatalogueOdoo(
        etag: String,
        emplacementId: Long? = parametres.emplacementOdooId,
    ): ResultatReferentiel<CatalogueOdooDistant> =
        recupererReferentiel(ReponsesConnexion.cheminCatalogue(emplacementId), etag) { lecteur ->
            lireCatalogueOdoo(lecteur)
        }

    /**
     * `GET /entrepots` d'odoo-api (TASK-33.2) : les entrepôts autorisés pour le compte connecté,
     * avec leurs emplacements internes. Jamais d'`ETag` : la liste est relue à chaque choix.
     */
    suspend fun recupererEntrepots(): ResultatReferentiel<List<EntrepotDistant>> =
        recupererReferentiel(CHEMIN_ENTREPOTS, "") { lecteur ->
            lireTableau(lecteur, "entrepots") { lireEntrepot(it) }
        }

    /**
     * `POST /connexion` d'odoo-api (TASK-33.2) : le compte Odoo du magasinier contre un jeton.
     *
     * Le mot de passe ne fait que traverser cet appel : il n'est ni gardé, ni journalisé, ni
     * repris dans un message d'erreur.
     */
    suspend fun connecter(
        urlRacine: String,
        login: String,
        motDePasse: String,
        tablette: String,
    ): ResultatConnexion = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(urlRacine, CHEMIN_CONNEXION))
        } catch (e: MalformedURLException) {
            return@withContext ResultatConnexion.UrlInvalide(
                "Adresse illisible. Attendu : http://192.168.1.10:8000"
            )
        }
        val corps = JSONObject().apply {
            put("login", login)
            put("mot_de_passe", motDePasse)
            put("tablette", tablette.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        }

        var connexion: HttpURLConnection? = null
        try {
            connexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = DELAI_MS
                // Odoo vérifie le mot de passe puis odoo-api relit le compte : plusieurs appels.
                readTimeout = DELAI_CONNEXION_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            connexion.outputStream.bufferedWriter().use { it.write(corps.toString()) }

            val code = connexion.responseCode
            val texte = lireCorps(connexion, code)
            val ouverte = if (code == HttpURLConnection.HTTP_OK) lireConnexion(texte) else null
            ReponsesConnexion.connexion(code, lireDetail(texte), ouverte)
        } catch (e: SocketTimeoutException) {
            ResultatConnexion.Injoignable("Pas de réponse après ${DELAI_CONNEXION_MS / 1000} s.")
        } catch (e: IOException) {
            ResultatConnexion.Injoignable(e.message ?: "Serveur injoignable.")
        } finally {
            connexion?.disconnect()
        }
    }

    /**
     * `POST /deconnexion` : le jeton ne servira plus côté serveur. Au mieux : sans réseau, la
     * tablette l'oublie quand même, et il expirera de lui-même.
     */
    suspend fun deconnecter(): Boolean = withContext(Dispatchers.IO) {
        val jeton = parametres.jetonActif ?: return@withContext false
        var connexion: HttpURLConnection? = null
        try {
            connexion = (URL(ReponsesNirgescom.url(parametres.urlApi, CHEMIN_DECONNEXION))
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = DELAI_MS
                readTimeout = DELAI_MS
                setRequestProperty(EN_TETE_JETON, PREFIXE_JETON + jeton)
            }
            connexion.responseCode == HttpURLConnection.HTTP_OK
        } catch (e: IOException) {
            false
        } finally {
            connexion?.disconnect()
        }
    }

    /** `null` sur un corps illisible ou sans jeton : [ReponsesConnexion.connexion] le refuse. */
    private fun lireConnexion(corps: String): ConnexionDistante? = try {
        val objet = JSONObject(corps)
        val utilisateur = objet.getJSONObject("utilisateur")
        val jeton = objet.getString("jeton")
        if (jeton.isBlank()) null else ConnexionDistante(
            jeton = jeton,
            expireLe = if (objet.isNull("expire_le")) null else objet.optString("expire_le").takeIf { it.isNotBlank() },
            utilisateur = UtilisateurOdooDistant(
                id = utilisateur.getLong("id"),
                login = utilisateur.getString("login"),
                nom = utilisateur.optString("nom").ifBlank { utilisateur.getString("login") },
            ),
        )
    } catch (e: org.json.JSONException) {
        null
    }

    /** `GET /codes-barres` — la correspondance code-barres secondaire → code produit (SPEC §8). */
    suspend fun recupererCodesBarres(etag: String): ResultatReferentiel<List<CodeBarreDistant>> =
        recupererReferentiel(CHEMIN_CODES_BARRES, etag) { lecteur ->
            lireTableau(lecteur, "codes_barres") { lireCodeBarre(it) }
        }

    /**
     * `GET /stock?magasin=<code>` — le stock réel du dépôt [magasinCode] (SPEC §9, TASK-20).
     *
     * `magasin` est le **seul** paramètre envoyé : la tablette télécharge le bloc puis consulte
     * hors ligne. (La consultation en ligne, sans copie, passe par [consulterStockDepot] et
     * [consulterStockArticle].) Le code est encodé dans l'URL ([ReponsesNirgescom.cheminStock]) :
     * c'est un texte opaque.
     *
     * Même mécanique que le catalogue — même délai de lecture, `ETag` rejoué en
     * `If-None-Match` quand [etag] n'est pas vide, corps lu en flux ([DecodageStock]) : un dépôt
     * porte plusieurs milliers de lignes, dont 82 % à zéro (SPEC §9).
     */
    suspend fun recupererStock(magasinCode: String, etag: String): ResultatReferentiel<StockDistant> =
        recupererReferentiel(ReponsesNirgescom.cheminStock(magasinCode), etag) { lecteur ->
            DecodageStock.lire(lecteur)
        }

    /**
     * `GET /stock?magasin=<code>` **en ligne** (TASK-23) : le stock de n'importe quel dépôt, la clé
     * ne restreignant pas `/stock` (SPEC §9). Jamais d'`ETag` : rien n'est gardé, chaque
     * consultation relit le serveur. Le corps est le même que pour [recupererStock].
     */
    suspend fun consulterStockDepot(magasinCode: String): ResultatReferentiel<StockDistant> =
        recupererReferentiel(ReponsesNirgescom.cheminStock(magasinCode), "") { lecteur ->
            DecodageStock.lire(lecteur)
        }

    /**
     * `GET /stock?code_produit=<code>` **en ligne** (TASK-23) : un article dans tous les dépôts,
     * une ligne par dépôt. Sans `ETag`, rien n'est gardé.
     */
    suspend fun consulterStockArticle(codeProduit: String): ResultatReferentiel<StockDistant> =
        recupererReferentiel(ReponsesNirgescom.cheminStockArticle(codeProduit), "") { lecteur ->
            DecodageStock.lire(lecteur)
        }

    /**
     * `GET /recettes?du=&au=[&caisse=]` **en ligne** (TASK-26, SPEC §4.7) : la recette de chaque
     * caisse jour par jour. Toujours une période ([ReponsesNirgescom.cheminRecettes]), jamais
     * d'`ETag` : rien n'est gardé, chaque consultation relit le serveur. Toute clé voit toutes les
     * caisses. Les codes HTTP sont classés comme pour les référentiels (`422` expliqué, `500`
     * configuration serveur, `503` réessayable).
     */
    suspend fun consulterRecettes(
        du: LocalDate,
        au: LocalDate,
        caisse: String? = null,
    ): ResultatReferentiel<RecettesDistantes> =
        recupererReferentiel(ReponsesNirgescom.cheminRecettes(du, au, caisse), "") { lecteur ->
            DecodageRecettes.lire(lecteur)
        }

    /**
     * Les deux routes de référentiel partagent tout sauf le décodage d'un élément.
     *
     * Le corps d'un `200` est lu **en flux** ([JsonReader]) : le catalogue d'un dépôt fait
     * plusieurs milliers d'articles à dix champs chacun, dont la tablette n'en garde que quatre.
     * Le charger en `String` puis en arbre `JSONObject` en aurait tenu trois copies en mémoire.
     * Les erreurs, courtes, passent par [lireCorps] comme ailleurs.
     */
    private suspend fun <T> recupererReferentiel(
        chemin: String,
        etag: String,
        decoder: (JsonReader) -> T?
    ): ResultatReferentiel<T> = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(parametres.urlApi, chemin))
        } catch (e: MalformedURLException) {
            return@withContext ResultatReferentiel.UrlInvalide(
                "Adresse du serveur illisible. Vérifiez les Paramètres."
            )
        }

        var connexion: HttpURLConnection? = null
        try {
            connexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = DELAI_MS
                // La requête du catalogue prend déjà ~2 s côté base (mesure SPEC), avant le
                // transfert de plusieurs milliers d'articles sur le WiFi du magasin.
                readTimeout = DELAI_REFERENTIEL_MS
                authentifier()
                setRequestProperty("Accept", "application/json")
                if (etag.isNotBlank()) setRequestProperty("If-None-Match", etag)
            }
            val code = connexion.responseCode
            signalerRefus(code)

            if (code == HttpURLConnection.HTTP_OK) {
                val donnees = connexion.inputStream.use { flux ->
                    decoderFlux(JsonReader(InputStreamReader(flux, Charsets.UTF_8)), decoder)
                }
                ReponsesNirgescom.referentiel(code, null, donnees, connexion.getHeaderField("ETag"))
            } else {
                val corps = lireCorps(connexion, code)
                ReponsesNirgescom.referentiel<T>(code, lireDetail(corps), null, null)
            }
        } catch (e: SocketTimeoutException) {
            ResultatReferentiel.Injoignable("Pas de réponse après ${DELAI_REFERENTIEL_MS / 1000} s.")
        } catch (e: IOException) {
            ResultatReferentiel.Injoignable(e.message ?: "Serveur injoignable.")
        } finally {
            connexion?.disconnect()
        }
    }

    /**
     * `null` sur un JSON malformé ou d'une autre forme que prévu, que
     * [ReponsesNirgescom.referentiel] traite en réponse illisible. Une coupure réseau en cours de
     * lecture, elle, n'est **pas** avalée : c'est une [IOException] ordinaire, qui remonte en
     * « injoignable » — la réponse n'est pas illisible, elle est incomplète.
     */
    private fun <T> decoderFlux(lecteur: JsonReader, decoder: (JsonReader) -> T?): T? = try {
        lecteur.use { decoder(it) }
    } catch (e: MalformedJsonException) {
        null
    } catch (e: IllegalStateException) {
        // Jeton inattendu : un objet là où un tableau était attendu, par exemple.
        null
    } catch (e: NumberFormatException) {
        null
    }

    /**
     * Le tableau [cle] d'un objet racine `{"<cle>": [...], "total": n}`. `null` si la clé manque :
     * une réponse sans le tableau n'est pas un référentiel vide.
     */
    private fun <E> lireTableau(
        lecteur: JsonReader,
        cle: String,
        lireElement: (JsonReader) -> E
    ): List<E>? {
        var elements: List<E>? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            if (lecteur.nextName() == cle && lecteur.peek() == JsonToken.BEGIN_ARRAY) {
                val liste = ArrayList<E>()
                lecteur.beginArray()
                while (lecteur.hasNext()) liste.add(lireElement(lecteur))
                lecteur.endArray()
                elements = liste
            } else {
                lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return elements
    }

    private fun lireArticle(lecteur: JsonReader): ArticleDistant {
        var codeProduit: String? = null
        var codeBarre: String? = null
        var nomProduit: String? = null
        var prixDetail: Double? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "code_produit" -> codeProduit = lireTexte(lecteur)
                "code_barre" -> codeBarre = lireTexte(lecteur)
                "nom_produit" -> nomProduit = lireTexte(lecteur)
                "prix_detail" -> prixDetail = lireNombre(lecteur)
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return ArticleDistant(codeProduit, codeBarre, nomProduit, prixDetail)
    }

    /**
     * `{"articles": [...], "total": n, "emplacement": {"id", "nom"} | null, "lu_le": "..."}`.
     * Sans tableau `articles`, la réponse est illisible (`null`), comme pour [lireTableau].
     */
    private fun lireCatalogueOdoo(lecteur: JsonReader): CatalogueOdooDistant? {
        var articles: List<ArticleOdooDistant>? = null
        var luLe: String? = null
        var emplacementNom: String? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "articles" -> if (lecteur.peek() == JsonToken.BEGIN_ARRAY) {
                    val liste = ArrayList<ArticleOdooDistant>()
                    lecteur.beginArray()
                    while (lecteur.hasNext()) liste.add(lireArticleOdoo(lecteur))
                    lecteur.endArray()
                    articles = liste
                } else {
                    lecteur.skipValue()
                }
                "lu_le" -> luLe = lireTexte(lecteur)
                "emplacement" -> emplacementNom = if (lecteur.peek() == JsonToken.BEGIN_OBJECT) {
                    var nom: String? = null
                    lecteur.beginObject()
                    while (lecteur.hasNext()) {
                        if (lecteur.nextName() == "nom") nom = lireTexte(lecteur) else lecteur.skipValue()
                    }
                    lecteur.endObject()
                    nom
                } else {
                    lecteur.skipValue(); null
                }
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return articles?.let { CatalogueOdooDistant(it, luLe, emplacementNom) }
    }

    private fun lireArticleOdoo(lecteur: JsonReader): ArticleOdooDistant {
        var id: Long? = null
        var codeProduit: String? = null
        var codeBarre: String? = null
        var nomProduit: String? = null
        var unite: String? = null
        var suiviLot = false
        var lots: List<String> = emptyList()
        var prixDetail: Double? = null
        var stock: Double? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "id_produit_odoo" -> id = lireNombre(lecteur)?.toLong()
                "stock" -> stock = lireNombre(lecteur)
                "code_produit" -> codeProduit = lireTexte(lecteur)
                "code_barre" -> codeBarre = lireTexte(lecteur)
                "nom_produit" -> nomProduit = lireTexte(lecteur)
                "unite" -> unite = lireTexte(lecteur)
                "suivi_lot" -> suiviLot = if (lecteur.peek() == JsonToken.BOOLEAN) {
                    lecteur.nextBoolean()
                } else {
                    lecteur.skipValue(); false
                }
                "lots" -> lots = lireListeTextes(lecteur)
                "prix_detail" -> prixDetail = lireNombre(lecteur)
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return ArticleOdooDistant(id, codeProduit, codeBarre, nomProduit, unite, suiviLot, lots, prixDetail, stock)
    }

    /** Un tableau de textes ; `null` ou autre chose qu'un tableau donne une liste vide. */
    private fun lireListeTextes(lecteur: JsonReader): List<String> {
        if (lecteur.peek() != JsonToken.BEGIN_ARRAY) {
            lecteur.skipValue()
            return emptyList()
        }
        val textes = ArrayList<String>()
        lecteur.beginArray()
        while (lecteur.hasNext()) lireTexte(lecteur)?.let { textes.add(it) }
        lecteur.endArray()
        return textes
    }

    private fun lireEntrepot(lecteur: JsonReader): EntrepotDistant {
        var id: Long? = null
        var code: String? = null
        var nom: String? = null
        var principal: Long? = null
        var emplacements: List<EmplacementDistant> = emptyList()
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "id" -> id = lireNombre(lecteur)?.toLong()
                "code" -> code = lireTexte(lecteur)
                "nom" -> nom = lireTexte(lecteur)
                "emplacement_principal_id" -> principal = lireNombre(lecteur)?.toLong()
                "emplacements" -> emplacements = lireEmplacements(lecteur)
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        // Un entrepôt sans id ni code est illisible : decoderFlux en fait une réponse inattendue.
        return EntrepotDistant(
            id = id ?: throw IllegalStateException("entrepot sans id"),
            code = code ?: throw IllegalStateException("entrepot sans code"),
            nom = nom ?: code,
            emplacementPrincipalId = principal,
            emplacements = emplacements,
        )
    }

    private fun lireEmplacements(lecteur: JsonReader): List<EmplacementDistant> {
        if (lecteur.peek() != JsonToken.BEGIN_ARRAY) {
            lecteur.skipValue()
            return emptyList()
        }
        val liste = ArrayList<EmplacementDistant>()
        lecteur.beginArray()
        while (lecteur.hasNext()) {
            var id: Long? = null
            var nom: String? = null
            lecteur.beginObject()
            while (lecteur.hasNext()) {
                when (lecteur.nextName()) {
                    "id" -> id = lireNombre(lecteur)?.toLong()
                    "nom" -> nom = lireTexte(lecteur)
                    else -> lecteur.skipValue()
                }
            }
            lecteur.endObject()
            if (id != null && nom != null) liste.add(EmplacementDistant(id, nom))
        }
        lecteur.endArray()
        return liste
    }

    private fun lireCodeBarre(lecteur: JsonReader): CodeBarreDistant {
        var codeBarre: String? = null
        var codeProduit: String? = null
        lecteur.beginObject()
        while (lecteur.hasNext()) {
            when (lecteur.nextName()) {
                "code_barre" -> codeBarre = lireTexte(lecteur)
                "code_produit" -> codeProduit = lireTexte(lecteur)
                else -> lecteur.skipValue()
            }
        }
        lecteur.endObject()
        return CodeBarreDistant(codeBarre, codeProduit)
    }

    /**
     * Texte ou `null`. Un nombre est accepté et rendu sous sa forme textuelle : un code produit
     * purement numérique pourrait sortir de la base en entier sans que la tablette y perde rien.
     */
    private fun lireTexte(lecteur: JsonReader): String? =
        if (lecteur.peek() == JsonToken.NULL) {
            lecteur.nextNull(); null
        } else {
            lecteur.nextString()
        }

    private fun lireNombre(lecteur: JsonReader): Double? =
        if (lecteur.peek() == JsonToken.NULL) {
            lecteur.nextNull(); null
        } else {
            lecteur.nextDouble()
        }

    /**
     * `POST /documents` — envoi d'une session clôturée, session et lignes en un seul appel.
     *
     * `hash_ligne` n'est **pas** envoyé : l'API le calcule et fait foi (SPEC §4.2). L'envoyer
     * n'apporterait rien et ferait diverger les deux implémentations au premier changement.
     */
    suspend fun envoyerDocument(corps: JSONObject): ResultatEnvoi = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(parametres.urlApi, CHEMIN_DOCUMENTS))
        } catch (e: MalformedURLException) {
            return@withContext ResultatEnvoi.UrlInvalide(
                "Adresse du serveur illisible. Vérifiez les Paramètres."
            )
        }

        var connexion: HttpURLConnection? = null
        try {
            connexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = DELAI_MS
                // Un inventaire peut porter des milliers de lignes : le serveur a besoin de plus
                // de temps pour répondre que pour un simple GET.
                readTimeout = DELAI_ENVOI_MS
                doOutput = true
                authentifier()
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            connexion.outputStream.bufferedWriter().use { it.write(corps.toString()) }

            val code = connexion.responseCode
            signalerRefus(code)
            val texte = lireCorps(connexion, code)
            val recap = if (code == HttpURLConnection.HTTP_CREATED) lireRecapitulatif(texte) else null

            ReponsesNirgescom.envoi(code, lireDetail(texte), recap)
        } catch (e: SocketTimeoutException) {
            ResultatEnvoi.Injoignable("Pas de réponse après ${DELAI_ENVOI_MS / 1000} s.")
        } catch (e: IOException) {
            ResultatEnvoi.Injoignable(e.message ?: "Serveur injoignable.")
        } finally {
            connexion?.disconnect()
        }
    }

    /**
     * `null` sur un corps illisible : [ReponsesNirgescom.envoi] en fait quand même un succès, la
     * session **est** arrivée. Réessayer réenverrait des lignes déjà en base.
     */
    private fun lireRecapitulatif(corps: String): RecapEnvoi? = runCatching {
        val objet = JSONObject(corps)
        RecapEnvoi(
            recues = objet.optInt("lignes_recues", -1),
            inserees = objet.optInt("lignes_inserees", -1),
            ignorees = objet.optInt("lignes_ignorees", -1)
        )
    }.getOrNull()

    /**
     * `GET /documents/{session_id}` — état de traitement côté Nirgescom (SPEC §4.3). Aucun
     * paramètre de requête : la route répond `422` à tout paramètre (SPEC §4.6).
     */
    suspend fun consulterDocument(uuidSession: String): ResultatEtat = withContext(Dispatchers.IO) {
        val url = try {
            URL(ReponsesNirgescom.url(parametres.urlApi, "$CHEMIN_DOCUMENTS/$uuidSession"))
        } catch (e: MalformedURLException) {
            return@withContext ResultatEtat.ReponseInattendue(0, "Adresse du serveur illisible.")
        }

        var connexion: HttpURLConnection? = null
        try {
            connexion = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = DELAI_MS
                readTimeout = DELAI_MS
                authentifier()
            }
            val code = connexion.responseCode
            signalerRefus(code)
            val texte = lireCorps(connexion, code)
            val etat = if (code == HttpURLConnection.HTTP_OK) lireEtat(texte) else null

            ReponsesNirgescom.etat(code, lireDetail(texte), etat)
        } catch (e: SocketTimeoutException) {
            ResultatEtat.Injoignable("Pas de réponse après ${DELAI_MS / 1000} s.")
        } catch (e: IOException) {
            ResultatEtat.Injoignable(e.message ?: "Serveur injoignable.")
        } finally {
            connexion?.disconnect()
        }
    }

    private fun lireEtat(corps: String): EtatDocument? = try {
        val objet = JSONObject(corps)
        val tableau = objet.optJSONArray("erreurs")
        val erreurs = (0 until (tableau?.length() ?: 0)).map { i ->
            val e = tableau!!.getJSONObject(i)
            "${e.optString("code_produit")} : ${e.optString("message_erreur")}"
        }
        EtatDocument(
            total = objet.optInt("total"),
            enAttente = objet.optInt("en_attente"),
            traite = objet.optInt("traite"),
            erreur = objet.optInt("erreur"),
            dateReception = objet.optString("date_reception").takeIf { it.isNotBlank() },
            erreurs = erreurs
        )
    } catch (e: org.json.JSONException) {
        null
    }

    /**
     * L'en-tête d'authentification : le jeton du compte Odoo connecté (`Authorization: Bearer`),
     * sinon la clé d'API, comme avant la connexion par compte.
     */
    private fun HttpURLConnection.authentifier() {
        val jeton = parametres.jetonActif
        if (jeton != null) {
            setRequestProperty(EN_TETE_JETON, PREFIXE_JETON + jeton)
        } else {
            setRequestProperty(EN_TETE_CLE, parametres.cleApi)
        }
    }

    /**
     * Un `401` sur une requête faite avec le jeton veut dire qu'il a expiré ou été révoqué : la
     * tablette l'oublie, et la racine de l'interface redemande la connexion. Les sessions, elles,
     * restent sur la tablette.
     */
    private fun signalerRefus(code: Int) {
        if (code == HttpURLConnection.HTTP_UNAUTHORIZED && parametres.jetonActif != null) {
            parametres.oublierJeton(expiree = true)
        }
    }

    /** Les erreurs (≥ 400) arrivent par `errorStream`, pas par `inputStream`. */
    private fun lireCorps(connexion: HttpURLConnection, code: Int): String =
        if (code < HttpURLConnection.HTTP_BAD_REQUEST) {
            connexion.inputStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } else {
            connexion.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        }

    /**
     * Décode `{"detail": ...}` (SPEC §4) : chaîne, ou liste de `{champ, message}` en `422`.
     * `null` pour un corps vide, non JSON ou sans `detail` exploitable ; `message` et `erreur`
     * sont gardés en repli pour un intermédiaire (proxy) qui répondrait autrement.
     */
    private fun lireDetail(corps: String): DetailApi? = runCatching {
        val objet = JSONObject(corps)
        objet.optJSONArray("detail")?.let { tableau ->
            return@runCatching DetailApi.Champs(
                (0 until tableau.length()).map { i ->
                    val e = tableau.optJSONObject(i)
                    ErreurChamp(e?.optString("champ").orEmpty(), e?.optString("message").orEmpty())
                }
            )
        }
        listOf("detail", "message", "erreur")
            .firstNotNullOfOrNull { cle -> objet.optString(cle).takeIf { it.isNotBlank() } }
            ?.let { DetailApi.Texte(it) }
    }.getOrNull()

    private companion object {
        /** Pas de numéro de version dans l'URL, et c'est délibéré côté API (SPEC §4). */
        const val CHEMIN_SANTE = "/api/health"
        const val CHEMIN_MAGASINS = "/api/magasins"
        const val CHEMIN_DOCUMENTS = "/api/documents"
        const val CHEMIN_CATALOGUE = "/api/catalog"
        const val CHEMIN_CODES_BARRES = "/api/codes-barres"
        const val EN_TETE_CLE = "X-Api-Key"
        const val CHEMIN_CONNEXION = "/api/connexion"
        const val CHEMIN_DECONNEXION = "/api/deconnexion"
        const val CHEMIN_ENTREPOTS = "/api/entrepots"
        const val EN_TETE_JETON = "Authorization"
        const val PREFIXE_JETON = "Bearer "

        /** Connexion : Odoo vérifie le mot de passe, odoo-api relit le compte et ses entrepôts. */
        const val DELAI_CONNEXION_MS = 30_000

        /** Catalogue et codes-barres : requête lourde côté base, puis un gros transfert. */
        const val DELAI_REFERENTIEL_MS = 60_000

        /** Un inventaire complet fait des milliers de lignes ; l'insertion prend son temps. */
        const val DELAI_ENVOI_MS = 60_000

        /** Un LAN qui ne répond pas en 5 s ne répondra pas ; l'opérateur attend devant l'écran. */
        const val DELAI_MS = 5_000
    }
}
