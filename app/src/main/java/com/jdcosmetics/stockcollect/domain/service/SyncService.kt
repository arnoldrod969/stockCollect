package com.jdcosmetics.stockcollect.domain.service

import com.jdcosmetics.stockcollect.data.remote.ConsultationEmplacement
import com.jdcosmetics.stockcollect.data.db.dao.LigneCollecteDao
import com.jdcosmetics.stockcollect.data.db.dao.LigneOdooDao
import com.jdcosmetics.stockcollect.data.db.dao.SessionDao
import com.jdcosmetics.stockcollect.data.db.entity.Catalogue
import com.jdcosmetics.stockcollect.data.db.entity.EtatOdoo
import com.jdcosmetics.stockcollect.data.db.entity.ModeInventaire
import com.jdcosmetics.stockcollect.data.db.entity.LigneCollecteEntity
import com.jdcosmetics.stockcollect.data.db.entity.SessionEntity
import com.jdcosmetics.stockcollect.data.db.entity.StatutSession
import com.jdcosmetics.stockcollect.data.db.entity.TypeOperation
import com.jdcosmetics.stockcollect.data.prefs.ParametresSync
import com.jdcosmetics.stockcollect.data.remote.InventairesOdooClient
import com.jdcosmetics.stockcollect.data.remote.NirgescomClient
import com.jdcosmetics.stockcollect.data.remote.ResultatInventaire
import com.jdcosmetics.stockcollect.data.remote.ReponsesInventaires
import com.jdcosmetics.stockcollect.data.remote.ResultatEnvoi
import com.jdcosmetics.stockcollect.data.remote.ResultatSante
import com.jdcosmetics.stockcollect.util.DateUtils
import com.jdcosmetics.stockcollect.data.db.entity.LigneOdooEntity
import com.jdcosmetics.stockcollect.data.remote.PreparationDocument
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.math.BigDecimal
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ce que la synchronisation d'une session a donné, du point de vue de l'écran.
 *
 * [Refuse] et [Reessayable] sont distingués parce qu'ils appellent des gestes opposés : un refus
 * (mauvais magasin, clé invalide, données non conformes, serveur mal configuré — `500`) ne
 * changera pas en réessayant, il faut corriger les Paramètres ou remonter le problème ; une
 * indisponibilité (`503`, réseau), elle, se réessaie. Les deux passent la session en échec de
 * synchro, et l'envoi reste proposé : c'est le message qui dit s'il a une chance d'aboutir.
 */
sealed class ResultatSync {
    /** [message] : ce que l'écran doit dire tel quel (inventaire partagé), sinon il le compose. */
    data class Ok(val inserees: Int, val ignorees: Int, val message: String? = null) : ResultatSync()
    data class Refuse(val message: String) : ResultatSync()
    data class Reessayable(val message: String) : ResultatSync()

    /** Rien n'a été tenté : la session ou les réglages ne s'y prêtent pas. */
    data class Impossible(val message: String) : ResultatSync()
}

/**
 * Envoi d'une session clôturée vers Nirgescom (contrat §4.2 et §5).
 *
 * Service et non méthode de repository : il compose deux DAO, les préférences et le client HTTP,
 * comme [CsvExportService] compose DAO et SAF. `SessionRepository` ne connaît pas le réseau et il
 * n'y a pas de raison de l'y faire entrer.
 */
/** Ce qu'a donné la relecture de l'état d'un inventaire partagé (TASK-34.2). */
sealed class ResultatEtatOdoo {
    /** [clos] : la session vient de passer en lecture seule ; [message] le dit. */
    data class Lu(val etat: String, val clos: Boolean, val message: String) : ResultatEtatOdoo()
    data class Echec(val message: String) : ResultatEtatOdoo()
}

@Singleton
class SyncService @Inject constructor(
    private val sessionDao: SessionDao,
    private val ligneDao: LigneCollecteDao,
    private val client: NirgescomClient,
    private val parametres: ParametresSync,
    private val inventaires: InventairesOdooClient,
    private val ligneOdooDao: LigneOdooDao,
) {

    /**
     * Où en est la préparation du document de chaque inventaire complet (TASK-34.7), par session,
     * telle que lue au dernier envoi, « Rafraîchir » ou choix de conflit. Absente : finie, ou
     * jamais lue depuis le lancement de l'application.
     */
    private val _preparations = MutableStateFlow<Map<Long, PreparationDocument>>(emptyMap())
    val preparations: StateFlow<Map<Long, PreparationDocument>> = _preparations

    suspend fun synchroniser(idSession: Long): ResultatSync {
        val session = sessionDao.getById(idSession)
            ?: return ResultatSync.Impossible("Cette session n'existe plus sur la tablette.")

        // Inventaire Odoo partagé (TASK-34.2) : pas de clôture, envoi répétable, l'état est
        // celui du document Odoo. Les autres sessions gardent le chemin ci-dessous, inchangé.
        if (InventairePartage.concerne(session)) return envoyerInventairePartage(session)

        // L'export CSV reste possible sur une session clôturée quoi qu'il arrive (contrat §5) ;
        // c'est l'envoi qui exige une clôture, parce que le contenu ne doit plus bouger après coup.
        // Le serveur que vise la session, nommé dans les messages (TASK-33.3) : « Nirgescom »
        // ou « Odoo ». Une session Odoo ne parle jamais de Nirgescom, et inversement.
        val systeme = Catalogue.label(session.catalogue)

        if (session.statut == StatutSession.BROUILLON) {
            return ResultatSync.Impossible("Clôturez la session avant de la synchroniser.")
        }
        if (session.statut == StatutSession.ABANDONNEE) {
            return ResultatSync.Impossible("Ce brouillon a été abandonné : il ne s'envoie pas à $systeme.")
        }
        if (!parametres.estConfigure) {
            return ResultatSync.Impossible(
                if (parametres.modeOdoo) {
                    "La tablette n'est pas connectée à Odoo. Connectez-vous avec votre compte " +
                        "Odoo ; la session reste sur la tablette en attendant."
                } else {
                    "La tablette n'est pas encore reliée à Nirgescom. Réglez l'adresse du serveur, " +
                        "la clé d'API et le dépôt dans Paramètres."
                }
            )
        }

        // Avec un compte Odoo, odoo-api exige l'emplacement compté. Une session Odoo d'avant la
        // connexion par compte n'en a pas : en inventer un rangerait la collecte ailleurs.
        if (session.catalogue == Catalogue.ODOO && session.emplacementId == null &&
            parametres.jetonActif != null
        ) {
            return ResultatSync.Impossible(
                "Cette session a été comptée avant la connexion par compte Odoo : elle ne dit " +
                    "pas dans quel emplacement. Exportez-la en CSV."
            )
        }

        // Une session d'avant le réglage du dépôt n'a rien à envoyer sous quel nom que ce soit :
        // inventer le dépôt courant rangerait la collecte là où elle n'a pas eu lieu.
        if (session.lieu.isNullOrBlank()) {
            return ResultatSync.Impossible(
                "Cette session a été collectée avant qu'un dépôt soit réglé : $systeme ne " +
                    "saurait pas où la ranger. Exportez-la en CSV."
            )
        }

        // Les sessions ENTREE / SORTIE d'avant la V2 restent lisibles et exportables, mais le
        // contrat n'accepte que INVENTAIRE et COMMANDE : l'envoi finirait en 422.
        if (session.typeOperation !in ValidationEnvoi.TYPES_ENVOYABLES) {
            return ResultatSync.Impossible(
                "$systeme n'accepte que les inventaires et les pré-commandes : une session " +
                    "« ${TypeOperation.label(session.typeOperation)} » ne peut pas lui être " +
                    "envoyée. Exportez-la en CSV."
            )
        }

        val lignes = ligneDao.getLignesBySessionSync(idSession)
        if (lignes.isEmpty()) {
            return ResultatSync.Impossible(
                "Cette session ne contient aucun article : il n'y a rien à envoyer."
            )
        }
        if (lignes.size > ValidationEnvoi.LIGNES_MAX) {
            return ResultatSync.Impossible(
                "Cette session compte ${lignes.size} articles, et $systeme en accepte " +
                    "${ValidationEnvoi.LIGNES_MAX} au plus par envoi. Exportez-la en CSV."
            )
        }

        // Une session ne part qu'au système de son catalogue (TASK-32) : odoo-api lirait les codes
        // d'une session Nirgescom dans Odoo, et inversement. Le serveur est demandé au moment de
        // l'envoi, pas pris du dernier test : l'URL a pu changer depuis. S'il ne répond pas,
        // l'envoi qui suit le dira avec ses propres messages.
        val sante = client.tester(parametres.urlApi)
        if (sante is ResultatSante.Ok) {
            parametres.memoriserSysteme(parametres.urlApi, sante.systeme)
            if (sante.systeme != session.catalogue) {
                return ResultatSync.Impossible(
                    "Cette session a été comptée sur le catalogue ${Catalogue.label(session.catalogue)}, " +
                        "mais le serveur réglé est ${Catalogue.label(sante.systeme)}. Réglez la " +
                        "connexion ${Catalogue.label(session.catalogue)} dans Paramètres pour " +
                        "l'envoyer ; l'export CSV reste possible."
                )
            }
        }

        // Mieux vaut refuser ici, en nommant l'article, qu'envoyer pour recevoir un 422 formulé
        // en « lignes[37].code_barre ». Rien n'est tenté : pas d'échec de synchro à consigner.
        val problemes = ValidationEnvoi.verifier(
            magasin = session.lieu.orEmpty(),
            utilisateur = parametres.utilisateurEnvoi,
            lignes = lignes,
            typeOperation = session.typeOperation,
            numDocument = session.numDocument,
            nomClient = session.nomClient
        )
        if (problemes.isNotEmpty()) {
            return ResultatSync.Impossible(ValidationEnvoi.message(problemes, systeme))
        }

        // Les sessions créées avant la migration 1→2 n'ont pas d'UUID : SQLite ne savait pas en
        // générer. On leur en pose un ici, une seule fois — la garde SQL empêche qu'un second
        // envoi n'en change un déjà écrit, ce qui recalculerait tous les hash côté API.
        val uuid = session.uuidSession ?: UUID.randomUUID().toString().also {
            sessionDao.poserUuidSiAbsent(idSession, it)
        }

        val corps = CorpsEnvoi.construire(
            session = session,
            uuid = uuid,
            utilisateur = parametres.utilisateurEnvoi,
            lignes = lignes,
            maintenant = DateUtils.nowIso()
        )
        val resultat = client.envoyerDocument(CorpsEnvoi.versJson(corps))
        val maintenant = DateUtils.nowIso()

        return when (resultat) {
            is ResultatEnvoi.Ok -> {
                sessionDao.marquerSynchronisee(idSession, maintenant)
                ResultatSync.Ok(resultat.inserees, resultat.ignorees)
            }
            is ResultatEnvoi.MagasinRefuse -> echec(
                idSession, maintenant,
                "Cette session a été collectée pour le dépôt « ${session.lieu.orEmpty()} », qui " +
                    "ne correspond pas à la clé d'API réglée sur la tablette. Corrigez le dépôt " +
                    "ou la clé dans Paramètres, ou appelez le service informatique. L'export CSV " +
                    "reste possible.\n\n${resultat.detail}"
            ) { ResultatSync.Refuse(it) }
            is ResultatEnvoi.SessionAutreMagasin -> echec(
                idSession, maintenant,
                "$systeme a déjà reçu cette session sous un autre dépôt : elle a été envoyée " +
                    "une première fois avec la clé d'API d'un autre dépôt. Elle ne peut pas être " +
                    "rangée sous « ${session.lieu.orEmpty()} », et réessayer n'y changera rien. " +
                    "Appelez le service informatique ; l'export CSV reste possible." +
                    "\n\n${resultat.detail}"
            ) { ResultatSync.Refuse(it) }
            is ResultatEnvoi.ConfigurationServeur -> echec(
                idSession, maintenant,
                "Le serveur $systeme est mal configuré (${if (session.catalogue == Catalogue.ODOO) "réglages" else "clé d'API ou base de données"} côté " +
                    "serveur). Ni le WiFi ni la tablette ne sont en cause, et réessayer ne " +
                    "servira à rien tant que le serveur n'est pas corrigé : prévenez le service " +
                    "informatique. L'export CSV reste possible.\n\n${resultat.detail}"
            ) { ResultatSync.Refuse(it) }
            is ResultatEnvoi.NumDocumentRefuse -> echec(
                idSession, maintenant,
                "Le numéro de cette pré-commande (${session.numDocument.orEmpty()}) ne correspond " +
                    "pas à la clé d'API de la tablette : l'identifiant de tablette ou le dépôt " +
                    "réglés à sa création ne sont pas ceux que le service informatique a associés " +
                    "à la clé. Le numéro est figé, réessayer n'y changera rien. Vérifiez " +
                    "l'identifiant de la tablette dans Paramètres pour les prochaines " +
                    "pré-commandes, et appelez le service informatique pour celle-ci ; l'export " +
                    "CSV reste possible.\n\n${resultat.detail}"
            ) { ResultatSync.Refuse(it) }
            is ResultatEnvoi.CleRefusee -> echec(
                idSession, maintenant,
                if (session.catalogue == Catalogue.ODOO) {
                    "Votre connexion Odoo a expiré. Reconnectez-vous avec votre compte Odoo, " +
                        "puis renvoyez la session : elle reste sur la tablette.\n\n${resultat.detail}"
                } else {
                    "Clé d'API refusée par Nirgescom. Vérifiez la clé dans Paramètres ; si elle est " +
                        "correcte, appelez le service informatique.\n\n${resultat.detail}"
                }
            ) { ResultatSync.Refuse(it) }
            is ResultatEnvoi.Invalide -> echec(
                idSession, maintenant,
                "$systeme a refusé le contenu de cette session. Réessayer n'y changera rien : " +
                    "signalez-le au service informatique. L'export CSV reste possible." +
                    "\n\n${resultat.detail}"
            ) { ResultatSync.Refuse(it) }
            is ResultatEnvoi.UrlInvalide -> echec(
                idSession, maintenant, resultat.detail
            ) { ResultatSync.Refuse(it) }
            is ResultatEnvoi.Indisponible -> echec(
                idSession, maintenant,
                "$systeme ne peut pas enregistrer pour le moment. Réessayez dans quelques " +
                    "minutes ; l'export CSV reste possible.\n\n${resultat.detail}"
            ) { ResultatSync.Reessayable(it) }
            is ResultatEnvoi.Injoignable -> echec(
                idSession, maintenant,
                "Serveur injoignable. Vérifiez que la tablette est sur le WiFi de l'entrepôt, " +
                    "puis réessayez.\n\n${resultat.detail}"
            ) { ResultatSync.Reessayable(it) }
            is ResultatEnvoi.ReponseInattendue -> echec(
                idSession, maintenant,
                "Réponse inattendue du serveur. Réessayez ; si cela se reproduit, prévenez le " +
                    "service informatique.\n\nCode ${resultat.code}. ${resultat.detail}"
            ) { ResultatSync.Reessayable(it) }
        }
    }

    /**
     * Envoi d'un inventaire partagé : les totaux de la session remplacent sa part dans le document
     * Odoo de l'emplacement (créé ou rejoint au premier envoi). La session reste un brouillon ; elle
     * ne se ferme que lorsque le document est validé ou annulé dans Odoo.
     */
    private suspend fun envoyerInventairePartage(session: SessionEntity): ResultatSync {
        val idSession = session.idSession
        if (session.statut == StatutSession.ABANDONNEE) {
            return ResultatSync.Impossible("Ce brouillon a été abandonné : il ne s'envoie pas à Odoo.")
        }
        if (session.statut != StatutSession.BROUILLON) {
            return ResultatSync.Impossible(
                "Cet inventaire est ${InventairePartage.libelleEtat(session).lowercase()} : il ne reçoit " +
                    "plus de comptage. L'export CSV reste possible."
            )
        }
        if (!parametres.estConfigure) {
            return ResultatSync.Impossible(
                "La tablette n'est pas connectée à Odoo. Connectez-vous avec votre compte Odoo ; la " +
                    "session reste sur la tablette en attendant."
            )
        }
        val emplacementId = session.emplacementId
            ?: return ResultatSync.Impossible("Cette session ne dit pas dans quel emplacement elle compte.")

        val lignes = ligneDao.getLignesBySessionSync(idSession)
        if (lignes.isEmpty()) {
            return ResultatSync.Impossible("Cette session ne contient aucun article : il n'y a rien à envoyer.")
        }
        if (lignes.size > ValidationEnvoi.LIGNES_MAX) {
            return ResultatSync.Impossible(
                "Cette session compte ${lignes.size} articles, et Odoo en accepte " +
                    "${ValidationEnvoi.LIGNES_MAX} au plus par envoi. Exportez-la en CSV."
            )
        }

        val sante = client.tester(parametres.urlApi)
        if (sante is ResultatSante.Ok) {
            parametres.memoriserSysteme(parametres.urlApi, sante.systeme)
            if (sante.systeme != session.catalogue) {
                return ResultatSync.Impossible(
                    "Cette session a été comptée sur le catalogue Odoo, mais le serveur réglé est " +
                        "${Catalogue.label(sante.systeme)}. Réglez la connexion Odoo pour l'envoyer ; " +
                        "l'export CSV reste possible."
                )
            }
        }

        val problemes = ValidationEnvoi.verifier(
            magasin = session.lieu.orEmpty(),
            utilisateur = parametres.utilisateurEnvoi,
            lignes = lignes,
        )
        if (problemes.isNotEmpty()) {
            return ResultatSync.Impossible(ValidationEnvoi.message(problemes, "Odoo"))
        }

        val uuid = session.uuidSession ?: UUID.randomUUID().toString().also {
            sessionDao.poserUuidSiAbsent(idSession, it)
        }
        val maintenant = DateUtils.nowIso()

        // Premier envoi : l'inventaire de l'emplacement est créé, ou rejoint s'il est déjà en
        // cours (une seule part par session, un seul document par emplacement).
        val inventaireId = session.inventaireOdooId ?: when (
            val r = inventaires.creerOuRejoindre(emplacementId, session.modeInventaire ?: ModeInventaire.PARTIEL)
        ) {
            is ResultatInventaire.Ok -> {
                sessionDao.rattacherInventaireOdoo(idSession, r.inventaire.id, r.inventaire.mode)
                sessionDao.noterEtatOdoo(idSession, r.inventaire.etat, maintenant)
                sessionDao.getById(idSession)?.inventaireOdooId ?: r.inventaire.id
            }
            else -> return echecInventaire(session, r, maintenant)
        }

        val corps = CorpsEnvoi.versJson(InventairePartage.corps(lignes, parametres.utilisateurEnvoi))
        return when (val r = inventaires.envoyerComptages(inventaireId, uuid, corps)) {
            is ResultatInventaire.Ok -> {
                // La quantité envoyée, celle de l'instantané : une ligne changée pendant l'envoi
                // reste « non transmise », comme il se doit.
                val recues = InventairePartage.lignesRecues(lignes, r.erreurs)
                recues.forEach { ligneDao.marquerEnvoyee(it.idLigne, it.quantite) }
                garderLignesOdoo(session, r)
                sessionDao.noterEtatOdoo(idSession, r.inventaire.etat, maintenant)
                sessionDao.marquerSynchronisee(idSession, maintenant)
                ResultatSync.Ok(
                    inserees = recues.size,
                    ignorees = 0,
                    message = InventairePartage.messageEnvoi(recues.size, r.erreurs, r.inventaire.etat),
                )
            }
            else -> echecInventaire(session, r, maintenant)
        }
    }

    /**
     * Relit l'état du document Odoo d'un inventaire partagé (action « Rafraîchir », TASK-34.2) ;
     * un document validé ou annulé ferme la session.
     */
    /**
     * L'inventaire StockCollect en cours sur l'emplacement choisi (TASK-34.3), lu à l'ouverture de
     * Nouvelle session : s'il y en a un, la tablette ne peut que le rejoindre.
     */
    suspend fun consulterEmplacement(): ConsultationEmplacement {
        val emplacementId = parametres.emplacementOdooId
        if (!parametres.estConfigure || emplacementId == null) {
            return ConsultationEmplacement.Echec(
                ResultatInventaire.UrlInvalide("La tablette n'est pas connectée à Odoo, ou aucun emplacement n'est choisi.")
            )
        }
        return inventaires.consulterEmplacement(emplacementId)
    }

    /**
     * Crée l'inventaire de l'emplacement, ou rejoint celui en cours (`POST`, 409 = rejoindre) :
     * la session naît rattachée. Rien n'est écrit sur la tablette ici.
     *
     * @param attendu l'inventaire en cours que l'utilisateur a choisi de rejoindre, `null` s'il en crée un.
     * @param documentId un document ouvert dans Odoo web à rejoindre (TASK-35).
     */
    suspend fun ouvrirInventaire(mode: String, attendu: Long?, documentId: Long? = null): OuvertureInventaire.Decision {
        val emplacementId = parametres.emplacementOdooId
        if (!parametres.estConfigure || emplacementId == null) {
            return OuvertureInventaire.Decision.Refus(
                "La tablette n'est pas connectée à Odoo, ou aucun emplacement n'est choisi : " +
                    "reconnectez-vous et choisissez l'emplacement dans Réglages."
            )
        }
        return OuvertureInventaire.decision(inventaires.creerOuRejoindre(emplacementId, mode, documentId), attendu)
    }

    suspend fun rafraichirEtatOdoo(idSession: Long): ResultatEtatOdoo {
        val session = sessionDao.getById(idSession)
            ?: return ResultatEtatOdoo.Echec("Cette session n'existe plus sur la tablette.")
        val inventaireId = session.inventaireOdooId
        if (!InventairePartage.concerne(session) || inventaireId == null) {
            return ResultatEtatOdoo.Echec(
                "Cette session n'a pas encore été envoyée : elle n'est rattachée à aucun inventaire Odoo."
            )
        }
        if (!parametres.estConfigure) {
            return ResultatEtatOdoo.Echec("La tablette n'est pas connectée à Odoo.")
        }
        val maintenant = DateUtils.nowIso()
        val etat = when (val r = inventaires.consulter(inventaireId, session.uuidSession)) {
            is ResultatInventaire.Ok -> {
                garderLignesOdoo(session, r)
                r.inventaire.etat
            }
            is ResultatInventaire.Clos -> r.etat
            else -> return ResultatEtatOdoo.Echec(messageInventaire(r))
        }
        if (EtatOdoo.estClos(etat)) {
            val nonTransmises = InventairePartage.nombreNonTransmises(ligneDao.getLignesBySessionSync(idSession))
            if (session.statut == StatutSession.BROUILLON) {
                sessionDao.fermerDepuisOdoo(idSession, etat, maintenant)
            } else {
                sessionDao.noterEtatOdoo(idSession, etat, maintenant)
            }
            return ResultatEtatOdoo.Lu(etat, clos = true, message = InventairePartage.messageClos(etat, nonTransmises))
        }
        sessionDao.noterEtatOdoo(idSession, etat, maintenant)
        return ResultatEtatOdoo.Lu(etat, clos = false, message = "L'inventaire est toujours en cours dans Odoo.")
    }

    /**
     * Le choix explicite de l'utilisateur sur une ligne en conflit avec Odoo web (TASK-34.4) :
     * garder la valeur d'Odoo, ou y écrire le total des tablettes. Rien n'est jamais choisi sans
     * lui ; une ligne qui n'est plus en conflit (un autre l'a réglée) est relue, pas forcée.
     */
    suspend fun resoudreConflit(
        idSession: Long,
        idProduitOdoo: Long,
        lot: String?,
        choix: String,
        /** Le sous-emplacement de la ligne (TASK-34.8) ; null : celui de la session. */
        emplacementId: Long? = null,
    ): ResultatEtatOdoo {
        val session = sessionDao.getById(idSession)
            ?: return ResultatEtatOdoo.Echec("Cette session n'existe plus sur la tablette.")
        val inventaireId = session.inventaireOdooId
        if (!InventairePartage.concerne(session) || inventaireId == null) {
            return ResultatEtatOdoo.Echec("Cette session n'est rattachée à aucun inventaire Odoo.")
        }
        if (!parametres.estConfigure) {
            return ResultatEtatOdoo.Echec("La tablette n'est pas connectée à Odoo.")
        }
        val maintenant = DateUtils.nowIso()
        return when (
            val r = inventaires.resoudreConflit(
                inventaireId, session.uuidSession, idProduitOdoo, lot?.ifEmpty { null }, choix, emplacementId,
            )
        ) {
            is ResultatInventaire.Ok -> {
                garderLignesOdoo(session, r)
                sessionDao.noterEtatOdoo(idSession, r.inventaire.etat, maintenant)
                ResultatEtatOdoo.Lu(
                    r.inventaire.etat,
                    clos = false,
                    message = when (choix) {
                        ReponsesInventaires.CHOIX_GARDER_ODOO ->
                            "La valeur d'Odoo est gardée. La ligne ne bouge plus jusqu'à un nouveau choix."
                        ReponsesInventaires.CHOIX_ADDITIONNER ->
                            "La valeur d'Odoo et le comptage des tablettes sont additionnés. Les " +
                                "prochains envois s'y ajoutent aussi."
                        else -> "Le comptage des tablettes est écrit dans Odoo."
                    },
                )
            }
            is ResultatInventaire.Conflit -> {
                val relu = rafraichirEtatOdoo(idSession)
                ResultatEtatOdoo.Echec(
                    "Cette ligne n'est plus en conflit : quelqu'un l'a déjà réglée. Les valeurs " +
                        "d'Odoo viennent d'être relues." +
                        if (relu is ResultatEtatOdoo.Echec) "\n\n${relu.message}" else ""
                )
            }
            is ResultatInventaire.Clos -> {
                val nonTransmises = InventairePartage.nombreNonTransmises(ligneDao.getLignesBySessionSync(idSession))
                if (session.statut == StatutSession.BROUILLON) {
                    sessionDao.fermerDepuisOdoo(idSession, r.etat, maintenant)
                } else {
                    sessionDao.noterEtatOdoo(idSession, r.etat, maintenant)
                }
                ResultatEtatOdoo.Lu(r.etat, clos = true, message = InventairePartage.messageClos(r.etat, nonTransmises))
            }
            else -> ResultatEtatOdoo.Echec(messageInventaire(r))
        }
    }

    /** Les lignes du document Odoo d'une session partagée, telles que lues la dernière fois. */
    fun observerLignesOdoo(idSession: Long): Flow<List<LigneOdooEntity>> =
        ligneOdooDao.observerPourSession(idSession)

    /** La copie locale des lignes du document, quand la réponse en porte (TASK-34.4). */
    private suspend fun garderLignesOdoo(session: SessionEntity, resultat: ResultatInventaire.Ok) {
        val preparation = resultat.inventaire.preparation?.takeUnless { it.finie }
        _preparations.update { if (preparation == null) it - session.idSession else it + (session.idSession to preparation) }
        val lignes = resultat.lignes ?: return
        val emplacement = session.emplacementId ?: resultat.inventaire.emplacementId ?: return
        ligneOdooDao.remplacer(
            session.idSession,
            lignes.map { LignesOdoo.versEntite(session.idSession, it, emplacement) },
        )
    }

    private suspend fun echecInventaire(
        session: SessionEntity,
        resultat: ResultatInventaire,
        date: String,
    ): ResultatSync {
        val idSession = session.idSession
        if (resultat is ResultatInventaire.Clos) {
            val nonTransmises = InventairePartage.nombreNonTransmises(ligneDao.getLignesBySessionSync(idSession))
            sessionDao.fermerDepuisOdoo(idSession, resultat.etat, date)
            return ResultatSync.Refuse(InventairePartage.messageClos(resultat.etat, nonTransmises))
        }
        val message = messageInventaire(resultat)
        sessionDao.marquerEchecSync(idSession, date, message)
        return when (resultat) {
            is ResultatInventaire.Indisponible,
            is ResultatInventaire.Injoignable,
            is ResultatInventaire.ReponseInattendue -> ResultatSync.Reessayable(message)
            else -> ResultatSync.Refuse(message)
        }
    }

    /** Le message d'un échec des routes d'inventaire partagé : qui peut agir, et quoi faire. */
    private fun messageInventaire(resultat: ResultatInventaire): String = when (resultat) {
        is ResultatInventaire.Ok -> ""
        is ResultatInventaire.Clos -> InventairePartage.messageClos(resultat.etat, 0)
        is ResultatInventaire.Conflit ->
            "Odoo refuse de ranger cette session dans l'inventaire en cours : elle appartient déjà à " +
                "un autre inventaire. Appelez le service informatique ; l'export CSV reste possible." +
                "\n\n${resultat.detail}"
        is ResultatInventaire.NonAutorise ->
            "Votre compte Odoo n'a pas accès à cet emplacement. Faites-le ajouter dans Odoo, ou " +
                "choisissez un autre emplacement.\n\n${resultat.detail}"
        is ResultatInventaire.DocumentsOuverts ->
            "Un inventaire est ouvert dans Odoo sur cet emplacement : cette session ne peut pas en " +
                "ouvrir un autre. Commencez une nouvelle session qui le rejoint ; l'export CSV reste " +
                "possible.\n\n${resultat.detail}"
        is ResultatInventaire.Inconnu ->
            "Le serveur ne connaît plus cet inventaire (sa base a peut-être été remise à zéro). " +
                "Appelez le service informatique ; l'export CSV reste possible.\n\n${resultat.detail}"
        is ResultatInventaire.Invalide ->
            "Odoo a refusé ces comptages. Réessayer n'y changera rien : signalez-le au service " +
                "informatique. L'export CSV reste possible.\n\n${resultat.detail}"
        is ResultatInventaire.CleRefusee ->
            "Votre connexion Odoo a expiré. Reconnectez-vous avec votre compte Odoo, puis renvoyez " +
                "la session : elle reste sur la tablette.\n\n${resultat.detail}"
        is ResultatInventaire.ConfigurationServeur ->
            "Le serveur Odoo est mal configuré. Ni le WiFi ni la tablette ne sont en cause : " +
                "prévenez le service informatique.\n\n${resultat.detail}"
        is ResultatInventaire.UrlInvalide -> resultat.detail
        is ResultatInventaire.Indisponible ->
            "Odoo ne répond pas au serveur pour le moment. Réessayez dans quelques minutes ; vos " +
                "comptages restent sur la tablette.\n\n${resultat.detail}"
        is ResultatInventaire.Injoignable ->
            "Serveur injoignable. Vérifiez que la tablette est sur le WiFi de l'entrepôt, puis " +
                "réessayez : vos comptages restent sur la tablette.\n\n${resultat.detail}"
        is ResultatInventaire.ReponseInattendue ->
            "Réponse inattendue du serveur. Réessayez ; si cela se reproduit, prévenez le service " +
                "informatique.\n\nCode ${resultat.code}. ${resultat.detail}"
    }

    private suspend fun echec(
        idSession: Long,
        date: String,
        message: String,
        emballer: (String) -> ResultatSync
    ): ResultatSync {
        sessionDao.marquerEchecSync(idSession, date, message)
        return emballer(message)
    }
}

/**
 * Contrôles que `POST /documents` ferait en `422` (SPEC §4.2, `validation/champs.py` et
 * `validation/document.py` de nirgescom-api), rejoués avant l'envoi pour nommer l'article fautif.
 *
 * **Rien n'est corrigé**, seulement signalé : l'API refuse plutôt que nettoyer parce qu'une valeur
 * retouchée changerait `hash_ligne`, et un renvoi ultérieur de la même session ne retrouverait
 * plus ses lignes. Retirer un espace ou arrondir une quantité ici aurait le même effet.
 *
 * Les contrôles déjà garantis par construction (UUID, date, `null` en inventaire — `CorpsEnvoi`
 * n'y lit jamais client, numéro ni prix) ne sont pas rejoués. Le type d'opération et le nombre de
 * lignes sont vérifiés dans `synchroniser`.
 *
 * Pour une COMMANDE s'ajoutent les refus propres à la pré-commande : client absent ou invalide,
 * `num_document` hors du format SPEC §2.1, `prix_vente` absent, négatif, au-delà de 999999.99 ou à
 * plus de 2 décimales.
 */
object ValidationEnvoi {

    /** Plafond de `quantite` : colonne `decimal(10,4)`, et 3 décimales au plus. */
    val QUANTITE_MAX = BigDecimal("999999.999")
    const val DECIMALES_MAX = 3

    /** `TYPES_OPERATION` de validation/document.py. ENTREE / SORTIE sont réservés, non acceptés. */
    val TYPES_ENVOYABLES = setOf(TypeOperation.INVENTAIRE, TypeOperation.COMMANDE)

    /** `PRIX_MAX` de validation/document.py : `decimal(10,4)`, et 2 décimales au plus. */
    val PRIX_MAX = BigDecimal("999999.99")
    const val DECIMALES_PRIX = 2

    /** `MAX_LIGNES` de validation/document.py. */
    const val LIGNES_MAX = 5000

    // Longueurs maximales de validation/document.py.
    const val LONGUEUR_CODE = 50

    /** Lot d'un article Odoo (TASK-32), la limite d'odoo-api. */
    const val LONGUEUR_LOT = 64
    const val LONGUEUR_NOM_PRODUIT = 255
    const val LONGUEUR_MAGASIN = 100
    const val LONGUEUR_UTILISATEUR = 100
    const val LONGUEUR_NOM_CLIENT = 150

    /** Au-delà, le message devient illisible : on en montre quelques-uns et on compte le reste. */
    private const val PROBLEMES_AFFICHES = 8

    /**
     * La liste des problèmes, vide si l'envoi peut partir. [numDocument] et [nomClient] ne sont
     * lus que pour une COMMANDE, comme le prix des lignes.
     */
    fun verifier(
        magasin: String,
        utilisateur: String?,
        lignes: List<LigneCollecteEntity>,
        typeOperation: String = TypeOperation.INVENTAIRE,
        numDocument: String? = null,
        nomClient: String? = null
    ): List<String> {
        val problemes = mutableListOf<String>()
        val commande = typeOperation == TypeOperation.COMMANDE

        if (commande) {
            problemeNomClient(nomClient)?.let { problemes += it }
            when {
                numDocument.isNullOrBlank() ->
                    problemes += "La pré-commande n'a pas de numéro (num_document)."
                !NumeroDocument.estBienForme(numDocument) ->
                    problemes += "Le numéro de la pré-commande « $numDocument » ne suit pas le " +
                        "format CMD-MAGASIN-TABLETTE-AAAAMMJJ-NNNN."
            }
        }

        problemeTexte(magasin, LONGUEUR_MAGASIN)?.let {
            problemes += "Le dépôt de la session « $magasin » $it."
        }
        if (utilisateur != null) {
            problemeTexte(utilisateur, LONGUEUR_UTILISATEUR)?.let {
                problemes += "L'identifiant de la tablette « $utilisateur » $it : corrigez-le " +
                    "dans Paramètres."
            }
        }

        lignes.forEach { ligne ->
            val article = "Article « ${ligne.codeProduit} » (${ligne.nomProduitSnap})"
            if (ligne.codeProduit.isBlank()) {
                // Un article Odoo peut n'avoir aucun code : son id l'identifie (TASK-32).
                if (ligne.idProduitOdoo == null) {
                    problemes += "Un article sans code produit (${ligne.nomProduitSnap})."
                }
            } else {
                problemeTexte(ligne.codeProduit, LONGUEUR_CODE, code = true)?.let {
                    problemes += "$article : le code produit $it."
                }
            }
            ligne.codeBarreScanne?.let { cb ->
                problemeTexte(cb, LONGUEUR_CODE, code = true)?.let {
                    problemes += "$article : le code-barres « $cb » $it."
                }
            }
            problemeTexte(ligne.nomProduitSnap, LONGUEUR_NOM_PRODUIT)?.let {
                problemes += "$article : le nom du produit $it."
            }
            problemeQuantite(ligne.quantite)?.let {
                problemes += "$article : la quantité $it."
            }
            ligne.lot?.let { lot ->
                problemeTexte(lot, LONGUEUR_LOT, code = true)?.let {
                    problemes += "$article : le lot « $lot » $it."
                }
            }
            if (commande) {
                problemePrix(ligne.prixVenteSnap)?.let {
                    problemes += "$article : le prix $it."
                }
            }
        }
        return problemes
    }

    /**
     * Le nom du client d'une pré-commande : obligatoire, puis les règles de `lire_texte` à
     * 150 caractères. Sert à la création (refus immédiat, tant que le client est là) comme à
     * l'envoi. `null` s'il convient.
     */
    fun problemeNomClient(nomClient: String?): String? {
        if (nomClient.isNullOrBlank()) return "Le nom du client est obligatoire pour une pré-commande."
        return problemeTexte(nomClient, LONGUEUR_NOM_CLIENT)?.let {
            "Le nom du client « $nomClient » $it."
        }
    }

    /**
     * Le prix rayon figé sur une ligne de pré-commande, jugé tel qu'il partira dans le JSON, comme
     * [problemeQuantite]. Un prix absent est refusé : l'API exige `prix_vente` sur chaque ligne
     * d'une COMMANDE, et en inventer un fausserait le total annoncé au client.
     */
    fun problemePrix(prix: Double?): String? {
        if (prix == null) return "est absent (article ajouté sans prix figé)"
        if (prix.isNaN() || prix.isInfinite()) return "est illisible"
        if (prix < 0) return "est négatif (${prix})"
        val envoye = commeEnvoye(prix)
        return when {
            envoye > PRIX_MAX -> "dépasse 999999.99 (${envoye.toPlainString()})"
            envoye.scale() > DECIMALES_PRIX ->
                "a plus de $DECIMALES_PRIX décimales (${envoye.toPlainString()})"
            else -> null
        }
    }

    /** Le message à montrer au magasinier quand [verifier] a trouvé quelque chose. */
    fun message(problemes: List<String>, systeme: String = "Nirgescom"): String {
        val affiches = problemes.take(PROBLEMES_AFFICHES).joinToString("\n") { "• $it" }
        val reste = problemes.size - PROBLEMES_AFFICHES
        val suite = if (reste > 0) "\n… et $reste autre${if (reste > 1) "s" else ""}." else ""
        return "Envoi bloqué : $systeme refuserait cette session, et la tablette ne modifie pas " +
            "ce qui a été compté. Rien n'a été envoyé. Signalez-le au service informatique ; " +
            "l'export CSV reste possible.\n\n$affiches$suite"
    }

    /**
     * Même ordre et mêmes règles que `lire_texte` côté API. Un texte vide ou blanc vaut `null`
     * pour l'API et n'est donc pas une erreur.
     *
     * Un caractère hors du plan multilingue de base (emoji…) s'écrit en Kotlin avec deux
     * « surrogates » : c'est ce qu'on cherche, la table Nirgescom en `utf8` sur 3 octets ne
     * saurait pas le stocker.
     */
    fun problemeTexte(valeur: String, longueurMax: Int, code: Boolean = false): String? {
        if (valeur.isBlank()) return null
        val longueur = valeur.codePointCount(0, valeur.length)
        return when {
            longueur > longueurMax -> "dépasse $longueurMax caractères"
            valeur.any { it.isSurrogate() } ->
                "contient un emoji ou un caractère que la base Nirgescom ne sait pas stocker"
            valeur.any { it.code < 0x20 || it.code == 0x7F } ->
                "contient un caractère de contrôle invisible (tabulation, retour à la ligne…)"
            code && valeur != valeur.trim(::estEspacePython) -> "commence ou finit par un espace"
            else -> null
        }
    }

    /**
     * Ce que `str.strip()` retire côté API. `Char.isWhitespace()` en couvre tout sauf U+0085
     * (NEL), que Python compte comme espace — et que le repli ISO-8859-1 du CsvParser produit à
     * partir de l'octet cp1252 0x85 (« … »).
     */
    private fun estEspacePython(c: Char) = c.isWhitespace() || c == '\u0085'

    /**
     * La quantité est jugée **telle qu'elle partira** dans le JSON : `org.json` écrit un nombre
     * entier sans décimale, sinon `Double.toString`. Une somme de rescans en virgule flottante
     * (`0.1 + 0.2` = `0.30000000000000004`) y apparaît donc avec 17 décimales, et l'API la
     * refuserait ; la signaler vaut mieux que de l'arrondir en douce.
     */
    fun problemeQuantite(quantite: Double): String? {
        if (quantite.isNaN() || quantite.isInfinite()) return "est illisible"
        if (quantite < 0) return "est négative (${quantite})"
        val envoyee = commeEnvoye(quantite)
        return when {
            envoyee > QUANTITE_MAX -> "dépasse 999999.999 (${envoyee.toPlainString()})"
            envoyee.scale() > DECIMALES_MAX ->
                "a plus de $DECIMALES_MAX décimales (${envoyee.toPlainString()})"
            else -> null
        }
    }

    /**
     * Le nombre tel que `org.json` l'écrit : entier sans décimale, sinon `Double.toString`.
     * Au-delà de 1e15 le cas est de toute façon hors plafond ; la borne évite l'écrêtage de
     * toLong() sans changer le verdict.
     */
    private fun commeEnvoye(valeur: Double): BigDecimal =
        if (valeur == Math.floor(valeur) && valeur <= 1e15) {
            BigDecimal(valeur.toLong())
        } else {
            BigDecimal(valeur.toString())
        }
}
