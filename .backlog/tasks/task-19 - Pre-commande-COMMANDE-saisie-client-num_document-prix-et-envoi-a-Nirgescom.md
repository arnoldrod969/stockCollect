---
id: TASK-19
title: >-
  Pre-commande (COMMANDE) : saisie client, num_document, prix et envoi a
  Nirgescom
status: In Progress
assignee:
  - '@claude'
created_date: '2026-09-25 14:21'
updated_date: '2026-09-25 14:41'
labels:
  - feature
  - sync
dependencies: []
ordinal: 20000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Mode pre-commande de SPEC Nirgescom (../nirgescom-api/docs/SPEC.md, sections 2.1, 4.2, 5 et 8) : un rayonniste saisit une commande pour un client, la tablette l'envoie en POST /documents avec type_operation COMMANDE, et la caissiere la retrouve dans Nirgescom (ecran 'commandes en attente'). Aujourd'hui seule INVENTAIRE est creable et SyncService refuse tout autre type.
Decisions utilisateur (25/09) : le prix envoye (prix_vente) est le prix rayon du catalogue fige a l'ajout de l'article dans la commande, conserve sur la ligne comme nom_produit_snap ; une mise a jour du catalogue ne change pas une commande deja saisie.
Contrat : num_document = CMD-<code magasin>-<identifiant tablette>-<yyyyMMdd>-<compteur 4 chiffres>, compteur local remis a 1 chaque jour, prefixe verifie par l'API contre la cle (403) ; nom_client obligatoire ; prix_vente >= 0, 2 decimales max, <= 999999.99 ; pour INVENTAIRE ces trois champs restent null. Toute evolution du schema Room suit la procedure de CLAUDE.md (migration, schema JSON commite, MigrationTest).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 L'ecran Nouvelle session propose Inventaire et Pre-commande ; une pre-commande exige le nom du client et un identifiant de tablette regle
- [ ] #2 Chaque pre-commande recoit a la creation un num_document au format CMD-<code>-<tablette>-<yyyyMMdd>-<nnnn>, compteur remis a 1 chaque jour, sans doublon sur la tablette
- [ ] #3 Le prix rayon est fige sur la ligne a l'ajout ; la saisie et le recapitulatif affichent prix et total indicatif ; un reimport du catalogue ne modifie pas une commande existante
- [ ] #4 POST /documents envoie type_operation COMMANDE avec num_document, nom_client et prix_vente ; ValidationEnvoi refuse avant envoi ce que l'API refuserait en 422 (client absent, prix hors bornes ou a plus de 2 decimales)
- [ ] #5 Les sessions INVENTAIRE existantes restent lisibles, exportables et envoyees sans num_document, nom_client ni prix_vente
- [ ] #6 Historique et Detail distinguent les pre-commandes (type, client, numero) et le filtre de l'Historique les couvre
- [ ] #7 Migration Room testee dans MigrationTest ; tests JVM du format de num_document et de la validation COMMANDE
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
Socle fait (7b91875) : base v4 avec sessions.nom_client, sessions.num_document, lignes_collecte.prix_vente_snap, TypeOperation.COMMANDE.
1. Generation de num_document (fonction pure testee JVM) : CMD-<ParametresSync.magasinCode>-<identifiantTablette>-<yyyyMMdd Locale.US>-<nnnn>, compteur = max du jour en base + 1.
2. Nouvelle session : carte Pre-commande, saisie du client, refus si tablette ou depot non regles ; creation via SessionRepository avec client et numero.
3. SessionRepository.ajouterLigne : prix fige (articles.prix) sur les lignes d'une COMMANDE, conserve au cumul.
4. Saisie et recapitulatif : prix par ligne et total indicatif pour une COMMANDE.
5. SyncService / NirgescomClient : type_operation, num_document, nom_client, prix_vente ; ValidationEnvoi etendu (client, prix 2 decimales, <= 999999.99, format du numero).
6. Historique (puce Pre-commande) et Detail (client, numero).
7. Tests JVM + instrumentes, CLAUDE.md.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Implementation (agent worktree, non commitee, schema v4 inchange) :
- num_document : domain/service/NumeroDocument.kt (pur, NumeroDocumentTest) ; motif exact de validation/document.py (^CMD-[A-Z0-9]+-[A-Z0-9]+-(\d{8})-\d{4}$, date reelle, <= 50). Code magasin et tablette passes en majuscules (Locale.US). Compteur = SessionDao.plusGrandCompteurNumDocument(prefixe du jour) + 1, sous Mutex dans SessionRepository.creerCommande ; > 9999 refuse.
- Creation : carte Pre-commande + champ client (ValidationEnvoi.problemeNomClient : obligatoire, <= 150, ni controle ni emoji). Refus si depot ou identifiant tablette non regles ou hors [A-Z0-9]. Une pre-commande en brouillon n'est jamais reprise en silence (SaisieUiState.BrouillonCommandeEnCours, dialogue Reprendre / Ne rien faire).
- Prix : SessionRepository.ajouterLigne fige articles.prix sur prix_vente_snap au premier ajout d'une COMMANDE, garde au cumul, null ailleurs ; jamais arrondi (ValidationEnvoi signale un prix a plus de 2 decimales).
- Affichage : prix unitaire par ligne (LignesCollecteAdapter, conteneur ll_infos_ligne dans item_ligne_collecte.xml reserve aussi au stock TASK-20), total indicatif (domain/service/TotalIndicatif.kt) et en-tete client/numero en Saisie, Recapitulatif, Detail ; Historique : puce Pre-commande et ligne client · numero.
- Envoi : corps construit par domain/service/CorpsEnvoi.kt (pur, CorpsEnvoiTest) ; INVENTAIRE identique a avant (num_document, nom_client, prix_vente null, prix de ligne jamais lu). ValidationEnvoi rejoue les 422 COMMANDE. 403 num_document -> ResultatEnvoi.NumDocumentRefuse (ReponsesNirgescom.estNumDocumentRefuse, teste) avec message sur l'identifiant de tablette.
- CsvExportService non modifie : format CSV identique pour tout type.
- Tests instrumentes ajoutes (PreCommandeTest, 2 cas dans SaisieViewModelTest) compiles mais non executes (pas d'emulateur).
<!-- SECTION:NOTES:END -->
