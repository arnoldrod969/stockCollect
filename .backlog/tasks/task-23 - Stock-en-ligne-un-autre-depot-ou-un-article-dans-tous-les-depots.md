---
id: TASK-23
title: 'Stock en ligne : un autre depot ou un article dans tous les depots'
status: In Progress
assignee:
  - '@claude'
created_date: '2026-10-20 15:41'
updated_date: '2026-10-20 16:04'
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
- [x] #1 Un service consulte le stock d'un depot ou d'un article sans ecrire en base ni utiliser d'ETag
- [x] #2 Les depots sont nommes par le cache magasins, les articles par nom_produit puis le catalogue local en repli
- [x] #3 Absence de ligne = stock inconnu, jamais 0 ; zeros masquables ; erreurs HTTP par ReponsesNirgescom
- [x] #4 Decisions pures testees en JVM
- [ ] #5 L'ecran Stock propose les deux consultations en plus de la copie du depot regle
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Domaine fait (28e1903, fusionne 97bfe72) : StockEnLigneService.consulterDepot/consulterArticle, StockEnLigne (pur, StockEnLigneTest 15 tests), cheminStockArticle, DecodageStock lit code_magasin et nom_produit, ArticleDao.findByCodesProduit. testDebugUnitTest OK. Reste AC5 (ecran Stock, dans la refonte Compose TASK-25) et le passage de DecodageStockTest sur emulateur.
<!-- SECTION:NOTES:END -->
