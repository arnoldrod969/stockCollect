---
id: TASK-21
title: 'Import des codes-barres Nirgescom : lister les codes-barres ecartes'
status: In Progress
assignee:
  - '@claude'
created_date: '2026-10-20 15:40'
updated_date: '2026-10-20 16:04'
labels:
  - import
  - nirgescom
dependencies:
  - TASK-16
ordinal: 22000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
GET /codes-barres n'est pas filtre par depot : un code-barres dont l'article n'est pas au catalogue de la tablette est ecarte sans erreur (decision utilisateur du 20/10, TASK-16). Aujourd'hui l'ecran n'en donne que le nombre. L'operateur doit voir lesquels (code-barres -> article) pour pouvoir verifier ou prevenir, sans que ce soit compte en erreur.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 ImportResult porte la liste des codes-barres ecartes (code-barres et code produit), distincte des erreurs
- [ ] #2 L'ecran d'import affiche la liste complete et defilante des ecartes, avec le conseil de mettre d'abord le catalogue a jour
- [ ] #3 Un test Room en memoire couvre le contenu de la liste
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
71ca76c : ImportResult.ecartes (« code → article »), plus dans erreurs ; toResume + conseil ; liste complete defilante dans le dialogue actuel (dialog_rapport_import.xml). ImportResultTest 4/4 JVM. Reste : passer ImportNirgescomServiceTest sur emulateur (AC3) et refaire l'affichage dans l'ecran Import Compose (AC2).
<!-- SECTION:NOTES:END -->
