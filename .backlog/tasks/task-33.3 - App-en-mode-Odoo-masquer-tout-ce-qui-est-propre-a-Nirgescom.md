---
id: TASK-33.3
title: 'App : en mode Odoo, masquer tout ce qui est propre a Nirgescom'
status: To Do
assignee: []
created_date: '2026-11-16 05:12'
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
- [ ] #1 En mode Odoo, aucun ecran ni libelle ne mentionne Nirgescom ; pre-commandes, recettes, import CSV et stock Nirgescom sont absents de la navigation
- [ ] #2 En mode Nirgescom (masque), l'app se comporte comme avant TASK-33 ; les tests existants passent
- [ ] #3 Verifie sur l'appareil en parcourant chaque onglet en mode Odoo
<!-- AC:END -->
