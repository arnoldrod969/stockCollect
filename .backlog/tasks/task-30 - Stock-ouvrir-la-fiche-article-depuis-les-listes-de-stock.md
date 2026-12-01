---
id: TASK-30
title: 'Stock : ouvrir la fiche article depuis les listes de stock'
status: Done
assignee: []
created_date: '2026-10-21 15:38'
updated_date: '2026-10-21 16:55'
labels:
  - ui
dependencies: []
ordinal: 31000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Dans l'ecran Stock, onglets Mon depot et Autre depot, un appui sur un article doit ouvrir sa fiche (EcranArticle), qui montre deja le stock dans tous les depots.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Un appui sur une ligne de Mon depot ou d'Autre depot ouvre la fiche article du code produit
- [x] #2 Un article absent du catalogue local ouvre une fiche qui montre au moins son stock dans tous les depots
- [x] #3 Tests Compose et verification sur emulateur
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Verification : testDebugUnitTest OK, connectedDebugAndroidTest 174/174 sur l'emulateur 127.0.0.1:21503 (apres 3a85fef). Emulateur : une ligne de Mon depot ouvre la fiche, « Voir le stock en ligne » liste tous les depots (le mien en evidence, zero masque, negatif en rouge). Article hors catalogue : ArticleViewModelTest.article_hors_catalogue_montre_code_et_tous_les_depots_sans_impasse.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Les lignes de Mon depot et d'Autre depot ouvrent la fiche article (Routes.article(codeProduit)), qui montre le stock dans tous les depots, y compris pour un code absent du catalogue local. Verifie par tests Compose/instrumentes et sur emulateur.
<!-- SECTION:FINAL_SUMMARY:END -->
