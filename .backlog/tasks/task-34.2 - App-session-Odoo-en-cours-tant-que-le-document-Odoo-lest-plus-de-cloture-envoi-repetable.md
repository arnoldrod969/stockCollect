---
id: TASK-34.2
title: >-
  App : session Odoo en cours tant que le document Odoo l'est (plus de cloture,
  envoi repetable)
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 03:19'
updated_date: '2026-12-01 04:15'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.1
parent_task_id: TASK-34
ordinal: 41000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
En mode Odoo, plus de bouton Cloturer : la session reste modifiable apres envoi, le bouton Envoyer renvoie les totaux de la session, et l'etat du document Odoo (en cours, valide, annule) est relu a chaque envoi et a la demande. Valide ou annule dans Odoo : la session passe en lecture seule. Les sessions Odoo d'avant (deja cloturees) restent lisibles. Nirgescom inchange. Changement de schema probable (base v8 : id du document Odoo, etat, date du dernier envoi, valeurs par ligne).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Une session Odoo n'a plus de cloture : apres un envoi reussi, on peut ajouter, corriger, retirer des lignes et renvoyer
- [x] #2 L'etat du document Odoo est affiche (Accueil, Sessions, Detail, Saisie) et relu a chaque envoi et par une action Rafraichir
- [x] #3 Document valide ou annule dans Odoo : la session devient lecture seule ; des comptages faits apres le dernier envoi sont signales comme non transmis
- [x] #4 Sans reseau, la saisie continue ; l'envoi echoue proprement et se refait plus tard
- [x] #5 Le mode Nirgescom garde cloture, envoi unique et export CSV a l'identique (tests existants verts)
- [x] #6 Migration v7 vers v8 testee (MigrationTest), tests JVM des decisions, recette sur le telephone
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Base v8 : sessions.inventaire_odoo_id, etat_odoo, etat_odoo_lu_le ; lignes_collecte.quantite_envoyee (null = jamais envoyee). MIGRATION_7_8 (ALTER ADD COLUMN), schema 8 commite, MigrationTest 7->8 et 1->8.
2. Pur (JVM) domain/service/InventairePartage.kt : concerne(session) = Odoo + INVENTAIRE + emplacement + (brouillon ou deja rattache) ; les anciennes sessions Odoo cloturees gardent le chemin POST /documents. Etats EN_COURS/VALIDE/ANNULE et libelles, lignes non transmises, retirable(ligne), lignes a marquer envoyees (moins les erreurs de resolution), corps du PUT (lignes au format de CorpsEnvoi).
3. Client data/remote/InventairesOdooClient.kt (POST/GET /inventaires, PUT sessions) + decisions HTTP pures ReponsesInventaires (200/201, 409 clos vs 409 rejoindre vs 409 autre, 401, 403, 404, 422, 500, 503, reseau). Auth partagee avec NirgescomClient (jeton, 401 -> oublierJeton).
4. SyncService : pour une session partagee, pas d'exigence de cloture ; premier envoi = creer ou rejoindre l'inventaire de l'emplacement (34.3 le deplacera a la creation), puis PUT des totaux ; quantite_envoyee posee ligne par ligne ; document valide/annule -> session CLOTUREE (lecture seule) avec etat_odoo ; rafraichirEtat(id) par GET.
5. Saisie : en mode partage, Envoyer remplace Cloturer, action Rafraichir, etat Odoo et nombre de comptages non envoyes dans le bandeau ; une ligne deja envoyee ne se retire plus (ni corbeille, ni balayage, ni appui long) mais descend a 0 ; abandon seulement avant tout envoi. Document clos -> dialogue (non transmis) puis Detail.
6. Detail, Sessions, Accueil : pastille d'etat Odoo, Envoyer / Rafraichir dans Detail, A envoyer = brouillon partage avec comptages non envoyes.
7. Nirgescom inchange : tests existants verts ; tests JVM des decisions ; recette telephone contre l'Odoo local.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Decision utilisateur (01/12) : un article compte et envoye ne doit plus pouvoir etre retire de la session (perte de trace) ; sa quantite reste corrigeable, y compris a 0. Sans reseau, pas de creation de session Odoo (34.3).

AC#1 nuance par decision utilisateur : une ligne deja envoyee ne se retire plus (trace), elle se corrige jusqu'a 0 ; une ligne jamais envoyee se retire comme avant.
Ecart au plan (etape 6) : Envoyer / Rafraichir ne sont que dans la Saisie ; un inventaire partage ouvert renvoie de Detail vers la saisie (message « Inventaire en cours »).
Bandeau de Saisie : etat · reste a envoyer · emplacement, sur 2 lignes (l'emplacement long coupait l'etat) ; une fois ferme, « N non transmis » remplace « a envoyer ».
Validation : 443 tests JVM verts (InventairePartageTest, ReponsesInventairesTest, LogiqueSaisieTest, PresentationSessionsTest) ; 189 tests instrumentes verts sur l'emulateur MEmu (MigrationTest 7->8 et 1->8, InventairePartageLignesTest).
Recette telephone (SM-A075F) contre l'Odoo local via odoo-api : migration v8 sur donnees reelles ; rejoindre le document ouvert 4792 (mode du document repris) ; somme des parts 14 = 8+3+3 puis remplacement au renvoi ; ligne envoyee sans corbeille ni balayage, « − » jusqu'a 0, mention « Envoye : 1 » ; Rafraichir en cours -> snackbar ; document annule -> dialogue « 1 comptage ... n'a pas ete transmis » -> Detail lecture seule (« Fermee le », Non transmis, export CSV en bouton principal), sortie de « A envoyer », pastille « Annule dans Odoo » ; sans reseau (adb reverse retire) : « Tout envoyer » -> « Serveur injoignable ... vos comptages restent sur la tablette », saisie +1 hors ligne, puis tunnel retabli -> Envoyer cree le document 4794 avec 2 pour 00104. Documents de test 4792 et 4794 annules ensuite (aucun document valide).
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Inventaire Odoo partage cote tablette : plus de cloture pour une session Odoo d'inventaire avec emplacement, bouton Envoyer repetable (PUT de tous les totaux, qui remplacent la part de la session dans le document odoo-api), creation ou ralliement du document de l'emplacement au premier envoi, etat du document (en cours / valide / annule) relu a chaque envoi et par « Rafraichir l'etat Odoo », document ferme -> session en lecture seule avec les comptages non transmis signales. Une ligne envoyee ne se retire plus mais se corrige jusqu'a 0 (decision utilisateur). Base v8 (inventaire_odoo_id, etat_odoo, etat_odoo_lu_le, quantite_envoyee). Nirgescom et anciennes sessions Odoo cloturees inchanges. Verifie par 443 tests JVM, 189 tests instrumentes (dont migrations 7->8 et 1->8) et une recette complete sur le telephone contre l'Odoo local, hors ligne compris.
<!-- SECTION:FINAL_SUMMARY:END -->
