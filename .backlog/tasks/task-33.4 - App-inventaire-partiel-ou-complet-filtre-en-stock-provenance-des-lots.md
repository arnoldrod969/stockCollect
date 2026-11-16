---
id: TASK-33.4
title: 'App : inventaire partiel ou complet, filtre en stock, provenance des lots'
status: To Do
assignee: []
created_date: '2026-11-16 05:12'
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
- [ ] #1 Nouvelle session Odoo : choix partiel ou complet, explique, transmis a odoo-api
- [ ] #2 La recherche peut se limiter aux articles en stock dans l'emplacement ; un article a stock nul reste trouvable et comptable
- [ ] #3 Feuille de lot et ecran d'import indiquent que les lots viennent d'Odoo, avec la date
- [ ] #4 Recette sur le telephone : un inventaire partiel et un complet, documents Odoo verifies
<!-- AC:END -->
