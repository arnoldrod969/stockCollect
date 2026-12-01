---
id: TASK-33.3
title: 'App : en mode Odoo, masquer tout ce qui est propre a Nirgescom'
status: Done
assignee:
  - '@claude'
created_date: '2026-11-16 05:12'
updated_date: '2026-11-30 12:09'
labels:
  - odoo
  - ui
dependencies:
  - TASK-33.2
parent_task_id: TASK-33
ordinal: 37000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
En mode Odoo : pas de pre-commande, pas de recettes, pas d'import CSV d'articles ni de codes-barres, pas de stock Nirgescom, aucun libelle Nirgescom (Reglages, Accueil, Import, Fin de session, Detail, Sessions). Le code Nirgescom reste et se reactive en mode Nirgescom. Communs : saisie, cloture, historique, export CSV de secours, apparence.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 En mode Odoo, aucun ecran ni libelle ne mentionne Nirgescom ; pre-commandes, recettes, import CSV et stock Nirgescom sont absents de la navigation
- [x] #2 En mode Nirgescom (masque), l'app se comporte comme avant TASK-33 ; les tests existants passent
- [x] #3 Verifie sur l'appareil en parcourant chaque onglet en mode Odoo
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. ParametresSync.modeOdooFlux (observable, republie avec l'etape) -> navigation sans onglet Stock en mode Odoo.
2. Accueil : ni recettes ni consultation d'article ; libelles « Odoo » (a envoyer, bilan, catalogue lu le).
3. Reglages : section Catalogue Odoo au lieu d'Import, pas de Recettes ; ecran Import = carte Odoo seule.
4. Nouvelle session : pas de pre-commande, « Emplacement » au lieu de « Depot ».
5. Messages d'envoi, d'etat et d'import nommes d'apres le catalogue de la session (SyncService, Detail, Fin de session, ImportNirgescom.messageEchec(odoo)).
6. Tests JVM (onglets, ResumeAccueil, messages d'import Odoo), puis parcours de chaque onglet sur le telephone.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Code fait (etapes 1 a 5), 407 tests unitaires OK. Reste le parcours sur le telephone (avec 33.4).

Recette telephone (SM-A075F, Odoo local, compte TEDAH Marius, WH/MAGASIN CENTRAL PF) : Accueil, Sessions, Detail, Reglages, Catalogue Odoo, Nouvelle session, Saisie et Fin de session parcourus ; aucun libelle Nirgescom ni pre-commande (releve automatique des textes de chaque ecran). Corrige pendant la recette : puce Pre-commande de Sessions masquee en mode Odoo sauf s'il en reste une (typesFiltrables(modeOdoo), HistoriqueViewModel lit modeOdooFlux) ; texte vide de Sessions neutre ; Detail dit Emplacement pour une session Odoo. Mode Nirgescom : defauts inchanges (modeOdoo = false), 416 tests JVM OK, tests instrumentes OK (telephone + emulateur pour les ecrans Compose).
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
En mode Odoo, l'app ne montre plus rien de propre a Nirgescom : pas d'onglet Stock, ni recettes, ni consultation d'article, ni pre-commande, ni import CSV ; Reglages et Import n'ont que le catalogue Odoo ; les messages d'envoi, d'etat et d'import nomment le systeme de la session. Le mode Nirgescom garde ses defauts. Verifie par 416 tests JVM, les tests instrumentes (telephone et emulateur) et un parcours de chaque ecran sur le telephone contre l'Odoo local.
<!-- SECTION:FINAL_SUMMARY:END -->
