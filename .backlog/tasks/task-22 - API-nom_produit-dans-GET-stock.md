---
id: TASK-22
title: 'API : nom_produit dans GET /stock'
status: Done
assignee:
  - '@claude'
created_date: '2026-10-20 15:41'
updated_date: '2026-10-20 16:04'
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
- [x] #1 GET /stock renvoie nom_produit (nullable) sur chaque ligne
- [x] #2 SPEC §9 et OpenAPI documentent le champ
- [x] #3 La suite de tests de l'API passe
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Fait dans nirgescom-api (commit f47db28, non pousse) : COLONNE_NOM_PRODUIT = arDesignation, nom_produit nullable sur chaque ligne ; filtres, tri, 422 inchanges ; l'ETag change une fois. Tests : 177 passes (integration via docker compose db, MariaDB 127.0.0.1:3307, conteneur laisse demarre).
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
GET /stock renvoie nom_produit (arDesignation, nullable) ; SPEC §9, OpenAPI et README a jour ; suite de tests de l'API passee (177).
<!-- SECTION:FINAL_SUMMARY:END -->
