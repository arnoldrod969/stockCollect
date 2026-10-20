---
id: TASK-22
title: 'API : nom_produit dans GET /stock'
status: To Do
assignee: []
created_date: '2026-10-20 15:41'
labels:
  - api
  - stock
dependencies: []
references:
  - ../nirgescom-api/docs/SPEC.md
ordinal: 23000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Pour consulter le stock d'un autre depot ou d'un article dans tous les depots, l'app doit nommer des articles absents de son catalogue (GET /catalog est filtre sur le depot de la cle). La vue consultation_stock porte deja arDesignation ; la route /stock de nirgescom-api ne l'expose pas. Changement dans le depot ../nirgescom-api (routes/stock.py, tests, SPEC §9, OpenAPI).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 GET /stock renvoie nom_produit (nullable) sur chaque ligne
- [ ] #2 SPEC §9 et OpenAPI documentent le champ
- [ ] #3 La suite de tests de l'API passe
<!-- AC:END -->
