package com.jdcosmetics.stockcollect.data.repository

import com.jdcosmetics.stockcollect.data.db.dao.ArticleDao
import com.jdcosmetics.stockcollect.data.db.dao.ArticleOdooDao
import com.jdcosmetics.stockcollect.data.db.dao.LigneCollecteDao
import com.jdcosmetics.stockcollect.data.db.dao.SessionDao
import com.jdcosmetics.stockcollect.data.db.entity.ArticleEntity
import com.jdcosmetics.stockcollect.data.db.entity.ArticleOdooEntity
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.domain.ArticleSaisie
import com.jdcosmetics.stockcollect.domain.service.NumeroDocument
import com.jdcosmetics.stockcollect.domain.versSaisie
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.util.FormatUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepository @Inject constructor(
    private val sessionDao: SessionDao,
    private val ligneDao: LigneCollecteDao,
    private val articleDao: ArticleDao,
    private val articleOdooDao: ArticleOdooDao
) {
    fun getAllSessions(): Flow<List<SessionEntity>> = sessionDao.getAllSessions()

    suspend fun getById(id: Long): SessionEntity? = sessionDao.getById(id)

    /**
     * L'UUID est posé **à la création**, pas à la première synchronisation : l'API calcule
     * `hash_ligne` à partir de lui, et un renvoi après coupure réseau doit produire exactement les
     * mêmes hash, sinon la session est insérée deux fois côté Nirgescom. Le générer plus tard
     * ouvrirait une fenêtre où deux envois concurrents porteraient deux identifiants différents.
     */
    suspend fun creerSession(
        typeOperation: String,
        lieu: String?,
        observations: String?,
        catalogue: String = Catalogue.NIRGESCOM,
        emplacementId: Long? = null,
        modeInventaire: String? = null,
        inventaireOdooId: Long? = null,
        etatOdoo: String? = null,
        preremplissageOdoo: String? = null
    ): Long {
        // Un inventaire Odoo partagé naît rattaché à son document (TASK-34.3), état lu à l'instant.
        val maintenant = DateUtils.nowIso()
        val session = SessionEntity(
            typeOperation = typeOperation,
            dateHeureDebut = maintenant,
            statut = StatutSession.BROUILLON,
            lieu = lieu,
            observations = observations,
            uuidSession = UUID.randomUUID().toString(),
            catalogue = catalogue,
            emplacementId = emplacementId,
            modeInventaire = modeInventaire,
            inventaireOdooId = inventaireOdooId,
            etatOdoo = etatOdoo.takeIf { inventaireOdooId != null },
            etatOdooLuLe = maintenant.takeIf { inventaireOdooId != null },
            preremplissageOdoo = preremplissageOdoo.takeIf { inventaireOdooId != null }
        )
        return sessionDao.insert(session)
    }

    /**
     * Sérialise la numérotation des pré-commandes : lire le plus grand compteur puis insérer n'est
     * pas atomique, et deux créations entrelacées recevraient le même numéro. Le repository est un
     * singleton, le verrou couvre donc toute l'app.
     */
    private val verrouNumerotation = Mutex()

    /**
     * Crée une pré-commande (`COMMANDE`) avec son client et son `num_document` (SPEC §2.1), posés
     * ici et figés ensuite, comme l'UUID : c'est la référence que le client donne en caisse.
     *
     * Le compteur est le plus grand du jour pour ce préfixe, plus un ; le préfixe portant la date,
     * il repart de 1 chaque jour. [codeMagasin] et [identifiantTablette] doivent avoir passé
     * [NumeroDocument.problemeReglages] : sinon [IllegalArgumentException].
     *
     * @throws IllegalStateException si les 9999 numéros du jour sont épuisés.
     */
    suspend fun creerCommande(
        lieu: String?,
        observations: String?,
        nomClient: String,
        codeMagasin: String,
        identifiantTablette: String,
        maintenant: LocalDateTime = LocalDateTime.now()
    ): Long {
        require(NumeroDocument.problemeReglages(codeMagasin, identifiantTablette) == null) {
            "Réglages insuffisants pour numéroter une pré-commande"
        }
        return verrouNumerotation.withLock {
            val prefixe = NumeroDocument.prefixe(
                codeMagasin, identifiantTablette, maintenant.toLocalDate()
            )
            val compteur = NumeroDocument.compteurSuivant(
                sessionDao.plusGrandCompteurNumDocument(prefixe)
            ) ?: throw IllegalStateException(
                "Les ${NumeroDocument.COMPTEUR_MAX} numéros de pré-commande du jour sont épuisés."
            )
            sessionDao.insert(
                SessionEntity(
                    typeOperation = TypeOperation.COMMANDE,
                    dateHeureDebut = DateUtils.toIso(maintenant),
                    statut = StatutSession.BROUILLON,
                    lieu = lieu,
                    observations = observations,
                    uuidSession = UUID.randomUUID().toString(),
                    nomClient = nomClient,
                    numDocument = NumeroDocument.formater(prefixe, compteur)
                )
            )
        }
    }

    suspend fun cloturer(idSession: Long): Boolean {
        val nb = sessionDao.cloturer(idSession, DateUtils.nowIso())
        return nb > 0
    }

    /**
     * Abandonne le brouillon [idSession] (TASK-31) : `false` s'il n'en était plus un. Les lignes
     * restent, la session devient une trace en lecture seule.
     */
    suspend fun abandonner(idSession: Long): Boolean =
        sessionDao.abandonner(idSession, DateUtils.nowIso()) > 0

    suspend fun getLastBrouillon(): SessionEntity? = sessionDao.getLastBrouillon()

    suspend fun getLastBrouillonDuType(typeOperation: String): SessionEntity? =
        sessionDao.getLastBrouillonDuType(typeOperation)

    fun getLignes(idSession: Long): Flow<List<LigneCollecteEntity>> =
        ligneDao.getLignesBySession(idSession)

    suspend fun getLignesSync(idSession: Long): List<LigneCollecteEntity> =
        ligneDao.getLignesBySessionSync(idSession)

    /**
     * Sur une pré-commande, le prix rayon (`articles.prix`) est figé sur la ligne au premier ajout,
     * comme le nom : un cumul par rescan garde le prix déjà figé, et une mise à jour du catalogue
     * ne change ni la commande saisie ni le total annoncé au client. Sur tout autre type, le prix
     * reste null (l'API exige `prix_vente = null` pour un inventaire).
     *
     * Le prix est figé tel quel, jamais arrondi : s'il n'est pas envoyable (plus de 2 décimales),
     * `ValidationEnvoi` le dit avant l'envoi en nommant l'article.
     */
    suspend fun ajouterLigne(
        idSession: Long,
        article: ArticleEntity,
        codeBarreScanne: String?,
        quantite: Double
    ): Long = ajouterLigne(idSession, article.versSaisie(), codeBarreScanne, quantite, lot = null)

    /**
     * Une ligne par article et, pour Odoo, par lot (TASK-32) : un article Odoo est retrouvé par
     * son id, jamais par son code, que deux produits peuvent porter.
     */
    suspend fun ajouterLigne(
        idSession: Long,
        article: ArticleSaisie,
        codeBarreScanne: String?,
        quantite: Double,
        lot: String?,
        /** Un sous-emplacement de la session (liste de l'inventaire, TASK-34.8) ; null : le sien. */
        emplacementId: Long? = null,
    ): Long {
        val ligneExistante = ligneDe(idSession, article, lot, emplacementId)
        if (ligneExistante != null) {
            // La somme de deux Double dérive (1.1 + 2.2 = 3.3000000000000003) : normalisée, sinon
            // la session deviendrait inenvoyable après sa clôture.
            val nouvelleQuantite = FormatUtils.normaliserQuantite(ligneExistante.quantite + quantite)
            ligneDao.changerQuantite(ligneExistante.idLigne, nouvelleQuantite)
            return ligneExistante.idLigne
        }
        val estCommande = sessionDao.getById(idSession)?.typeOperation == TypeOperation.COMMANDE
        val ligne = LigneCollecteEntity(
            idSession = idSession,
            codeProduit = article.codeProduit,
            codeBarreScanne = codeBarreScanne,
            nomProduitSnap = article.nomProduit,
            quantite = FormatUtils.normaliserQuantite(quantite),
            dateSaisie = DateUtils.nowIso(),
            prixVenteSnap = if (estCommande) article.prix else null,
            idProduitOdoo = article.idProduitOdoo,
            lot = lot,
            emplacementId = emplacementId,
        )
        val id = ligneDao.insert(ligne)
        val nb = ligneDao.countBySession(idSession)
        sessionDao.updateNbLignes(idSession, nb)
        return id
    }

    /**
     * [ajouterLigne], en disant en plus si la ligne vient d'être **créée** ou si la quantité s'est
     * ajoutée à une ligne existante : c'est ce qu'il faut savoir pour annuler exactement cet ajout
     * (« Annuler » du scan +1 — retirer la ligne créée, ou retrancher la quantité ajoutée).
     */
    suspend fun ajouterLigneTracee(
        idSession: Long,
        article: ArticleEntity,
        codeBarreScanne: String?,
        quantite: Double
    ): AjoutLigne = ajouterLigneTracee(idSession, article.versSaisie(), codeBarreScanne, quantite, lot = null)

    suspend fun ajouterLigneTracee(
        idSession: Long,
        article: ArticleSaisie,
        codeBarreScanne: String?,
        quantite: Double,
        lot: String?
    ): AjoutLigne {
        val existait = ligneDe(idSession, article, lot) != null
        val id = ajouterLigne(idSession, article, codeBarreScanne, quantite, lot)
        return AjoutLigne(idLigne = id, creee = !existait)
    }

    /** La ligne de [codeProduit] dans la session, ou `null` : lecture ponctuelle, hors Flow. */
    suspend fun getLigne(idSession: Long, codeProduit: String): LigneCollecteEntity? =
        ligneDao.getLigneBySessionAndProduit(idSession, codeProduit)

    /** La ligne de [article] (et de [lot] et du sous-emplacement, pour Odoo) dans la session, ou `null`. */
    suspend fun ligneDe(
        idSession: Long,
        article: ArticleSaisie,
        lot: String?,
        emplacementId: Long? = null,
    ): LigneCollecteEntity? =
        if (article.idProduitOdoo != null) {
            ligneDao.getLigneOdoo(idSession, article.idProduitOdoo, lot, emplacementId)
        } else {
            ligneDao.getLigneBySessionAndProduit(idSession, article.codeProduit)
        }

    /**
     * Remet une ligne supprimée (« Annuler » après un balayage), **telle qu'elle était** : même
     * quantité, même nom, même code-barres, même prix figé — rien n'est relu dans le catalogue,
     * qui a pu changer entre-temps.
     *
     * Si l'article a été recompté entre la suppression et l'annulation, une ligne neuve existe
     * déjà pour lui : la quantité restaurée s'y ajoute (une seule ligne par article, comme
     * [ajouterLigne]), et la ligne existante garde son prix figé.
     */
    suspend fun restaurerLigne(ligne: LigneCollecteEntity) {
        val existante = if (ligne.idProduitOdoo != null) {
            ligneDao.getLigneOdoo(ligne.idSession, ligne.idProduitOdoo, ligne.lot, ligne.emplacementId)
        } else {
            ligneDao.getLigneBySessionAndProduit(ligne.idSession, ligne.codeProduit)
        }
        if (existante != null) {
            ligneDao.changerQuantite(
                existante.idLigne, FormatUtils.normaliserQuantite(existante.quantite + ligne.quantite)
            )
            return
        }
        // Seule une ligne jamais envoyée peut avoir été retirée : elle revient sans marque d'envoi.
        ligneDao.insert(ligne.copy(quantite = FormatUtils.normaliserQuantite(ligne.quantite), quantiteEnvoyee = null))
        sessionDao.updateNbLignes(ligne.idSession, ligneDao.countBySession(ligne.idSession))
    }

    /** Saisie au clavier ou boutons ± de la liste : même normalisation que [ajouterLigne]. */
    suspend fun mettreAJourQuantite(ligne: LigneCollecteEntity, nouvelleQuantite: Double) {
        ligneDao.changerQuantite(ligne.idLigne, FormatUtils.normaliserQuantite(nouvelleQuantite))
    }

    /**
     * Retire la ligne, sauf si elle a déjà été envoyée à un inventaire Odoo partagé (TASK-34.2) :
     * `false` alors, et elle reste. La garde est en SQL, pas sur l'objet reçu, qui peut dater
     * d'avant un envoi.
     */
    suspend fun supprimerLigne(ligne: LigneCollecteEntity): Boolean {
        val retiree = ligneDao.supprimerSiJamaisEnvoyee(ligne.idLigne) > 0
        if (retiree) {
            sessionDao.updateNbLignes(ligne.idSession, ligneDao.countBySession(ligne.idSession))
        }
        return retiree
    }

    suspend fun searchArticles(query: String): List<ArticleEntity> =
        articleDao.searchAllSync(query)

    /** Recherche dans le catalogue de la session : Nirgescom ou Odoo (TASK-32). */
    suspend fun rechercherArticles(
        query: String,
        catalogue: String,
        enStockSeulement: Boolean = false,
    ): List<ArticleSaisie> =
        if (catalogue == Catalogue.ODOO) {
            (if (enStockSeulement) articleOdooDao.rechercherEnStock(query) else articleOdooDao.rechercher(query))
                .map { it.versSaisie() }
        } else {
            articleDao.searchAllSync(query).map { it.versSaisie() }
        }

    /**
     * Code lu par la caméra ou la douchette, dans le catalogue Odoo : le code-barres (unique dans
     * Odoo), sinon le code produit s'il ne désigne qu'**un** article. Un code porté par deux
     * produits n'est pas tranché au hasard : `null`, le magasinier passe par la recherche.
     */
    /** Résultats que le filtre « en stock ici » écarte pour [query] (TASK-33.4). */
    suspend fun compterHorsStockOdoo(query: String): Int = articleOdooDao.compterHorsStock(query)

    /** Le catalogue Odoo de la tablette connaît le stock de l'emplacement. */
    suspend fun stockOdooConnu(): Boolean = articleOdooDao.stockConnu()

    /** Le stock du catalogue Odoo de ces articles (null inconnu), par id (TASK-34.6). */
    suspend fun stocksOdoo(ids: Collection<Long>): Map<Long, Double?> =
        ids.distinct().chunked(500).flatMap { articleOdooDao.parIds(it) }.associate { it.idProduitOdoo to it.stock }

    /** Les articles du catalogue Odoo de ces ids, par id (liste de l'inventaire, TASK-34.8). */
    suspend fun articlesOdoo(ids: Collection<Long>): Map<Long, ArticleOdooEntity> =
        ids.distinct().chunked(500).flatMap { articleOdooDao.parIds(it) }.associateBy { it.idProduitOdoo }

    /** Les articles du catalogue Odoo en stock dans son emplacement (reste à compter, TASK-34.5). */
    suspend fun articlesOdooEnStock(): List<ArticleOdooEntity> = articleOdooDao.enStock()

    suspend fun resoudreCodeOdoo(code: String): ArticleSaisie? {
        articleOdooDao.parCodeBarre(code)?.let { return it.versSaisie() }
        val parCode = articleOdooDao.rechercher(code).filter { it.codeProduit == code }
        return parCode.singleOrNull()?.versSaisie()
    }

    suspend fun codeBarreOdoo(idProduitOdoo: Long): String? = articleOdooDao.parId(idProduitOdoo)?.codeBarre

    /** Les lots en stock de l'article Odoo, à proposer (le dernier import). */
    suspend fun lotsOdoo(idProduitOdoo: Long): List<String> = articleOdooDao.lots(idProduitOdoo)

    suspend fun getNbArticles(): Int = articleDao.count()
}

/** Résultat de [SessionRepository.ajouterLigneTracee] : la ligne touchée, et si elle est neuve. */
data class AjoutLigne(val idLigne: Long, val creee: Boolean)
