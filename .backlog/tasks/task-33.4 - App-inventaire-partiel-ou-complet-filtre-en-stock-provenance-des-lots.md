---
id: TASK-33.4
title: 'App : inventaire partiel ou complet, filtre en stock, provenance des lots'
status: Done
assignee:
  - '@claude'
created_date: '2026-11-16 05:12'
updated_date: '2026-11-30 12:09'
labels:
  - odoo
  - ui
dependencies:
  - TASK-33.1
  - TASK-33.2
parent_task_id: TASK-33
ordinal: 38000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
A la creation d'un inventaire Odoo, choix partiel / complet, envoye avec la session. Saisie : filtre en stock dans l'emplacement mis en avant dans la recherche, sans empecher de compter un article a stock nul. Provenance des lots : date de recuperation depuis Odoo affichee a l'import et sur la feuille de lot.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Nouvelle session Odoo : choix partiel ou complet, explique, transmis a odoo-api
- [x] #2 La recherche peut se limiter aux articles en stock dans l'emplacement ; un article a stock nul reste trouvable et comptable
- [x] #3 Feuille de lot et ecran d'import indiquent que les lots viennent d'Odoo, avec la date
- [x] #4 Recette sur le telephone : un inventaire partiel et un complet, documents Odoo verifies
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Base v7 (MIGRATION_6_7) : sessions.mode_inventaire (PARTIEL|COMPLET, null hors Odoo) et articles_odoo.stock (null = inconnu) ; schema 7.json + MigrationTest 6->7.
2. GET /catalog : decoder stock, lu_le et emplacement ; lu_le et nom d'emplacement gardes dans ParametresSync apres ecriture.
3. Nouvelle session en mode Odoo : deux cartes Inventaire partiel / complet expliquees ; mode fige a la creation ; un brouillon d'un autre mode ne se reprend pas en silence. CorpsEnvoi ajoute mode seulement s'il est pose (corps Nirgescom inchange).
4. Saisie Odoo : puce « En stock ici » (par defaut, memorisee) qui limite la recherche, compte des articles masques avec « Tout afficher », stock affiche par resultat ; le scan n'est jamais filtre.
5. Provenance des lots : carte Catalogue Odoo et feuille de lot disent « lus dans Odoo le ... (emplacement) ».
6. Mode affiche dans Detail, Fin de session, Sessions.
7. Tests JVM + MigrationTest, recette sur le telephone : un partiel et un complet, documents Odoo verifies.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Code fait (base v7, MIGRATION_6_7, schema 7.json) : mode partiel/complet fige a la creation et envoye dans mode (absent sinon) ; BrouillonAutreMode ; stock et lu_le/emplacement decodes de GET /catalog ; puce En stock ici (PreferencesSaisie, par defaut active) + compte des articles masques + Tout afficher ; provenance des lots sur la feuille de lot et la carte Catalogue Odoo ; titre « Inventaire partiel/complet » partout (libelleSession).
Tests : 414 JVM OK ; instrumentes : 123 OK sur le telephone (dont MigrationTest 6->7 et 1->7) ; les 60 tests d'ecran Compose plantent sur le telephone (API 37 : Espresso, InputManager.getInstance absent) et passent sur l'emulateur (171 + 18 relances, un plantage de demontage SaisieViewModelTest non reproduit).
Recette telephone bloquee : le compte de test n'a aucun entrepot d'inventaire coche dans l'Odoo local (403 a la connexion).

Recette telephone : inventaire partiel (00018 lot 2001000210 + 00104 a stock nul, compte apres « Tout afficher ») envoye -> odoo-api mode PARTIEL, document Odoo 4789 (state confirm, 2 lignes comptees). Inventaire complet (00036 lot 001) envoye -> mode COMPLET, document 4790 (220 lignes : 219 pre-remplies a 0 depuis le stock de l'emplacement + 1 comptee), non valide. Puce En stock ici memorisee entre sessions. Ajoute pendant la recette : la feuille de cloture d'un inventaire complet rappelle que tout article en stock absent de la liste passera a 0 a la validation dans Odoo (avertissementInventaireComplet, teste en JVM).
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Inventaire Odoo partiel ou complet choisi a la creation, fige (base v7, sessions.mode_inventaire) et envoye dans mode ; la cloture d'un complet rappelle le passage a 0. Recherche Saisie filtree sur le stock de l'emplacement (articles_odoo.stock, puce memorisee, compte des masques, Tout afficher), un article a stock nul reste comptable. Provenance des lots (lu le, emplacement) sur la feuille de lot et la carte Catalogue Odoo. Verifie : 416 tests JVM, MigrationTest 6->7 et 1->7, tests d'ecran sur l'emulateur, et recette telephone avec documents Odoo 4789 (PARTIEL) et 4790 (COMPLET) controles en base.
<!-- SECTION:FINAL_SUMMARY:END -->
