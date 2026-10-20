---
id: TASK-23
title: 'Stock en ligne : un autre depot ou un article dans tous les depots'
status: To Do
assignee: []
created_date: '2026-10-20 15:41'
labels:
  - stock
  - nirgescom
dependencies: []
ordinal: 24000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Decision utilisateur (20/10) : consulter en ligne, sans rien stocker, le stock de n'importe quel depot (GET /stock?magasin=) ou d'un article dans tous les depots (GET /stock?code_produit=). La copie hors ligne du depot regle (TASK-20) reste inchangee. Jamais d'appel sans filtre (~42 000 lignes).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Un service consulte le stock d'un depot ou d'un article sans ecrire en base ni utiliser d'ETag
- [ ] #2 Les depots sont nommes par le cache magasins, les articles par nom_produit puis le catalogue local en repli
- [ ] #3 Absence de ligne = stock inconnu, jamais 0 ; zeros masquables ; erreurs HTTP par ReponsesNirgescom
- [ ] #4 Decisions pures testees en JVM
- [ ] #5 L'ecran Stock propose les deux consultations en plus de la copie du depot regle
<!-- AC:END -->
