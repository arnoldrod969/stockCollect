---
id: TASK-26
title: 'Recettes des caisses : consulter GET /recettes'
status: Done
assignee: []
created_date: '2026-10-21 12:19'
updated_date: '2026-10-21 12:51'
labels:
  - api
  - ui
dependencies: []
ordinal: 27000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
L'API Nirgescom expose GET /recettes (SPEC §4.7, branche feat/stock-nom-produit de nirgescom-api, commit e86f58b) : recette de chaque caisse jour par jour, ventilee especes / MoMo / Orange Money / cheque, avec totaux. Filtres du, au (AAAA-MM-JJ, inclus) et caisse ; 422 sur parametre inconnu, au < du ou date impossible ; ETag/304. Toute cle voit toutes les caisses. Ajouter un ecran Compose de consultation en ligne, sans rien stocker en base, a la maniere du stock en ligne (TASK-23).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Le client appelle GET /recettes avec du, au et caisse optionnels, encodes, et n'envoie aucun autre parametre
- [x] #2 Les codes HTTP sont interpretes par ReponsesNirgescom (422 explique, 500 vers l'IT, 503 reessayable), decisions pures testees en JVM
- [x] #3 Un ecran Recettes affiche par defaut une periode courte, permet de choisir la periode et la caisse, montre les totaux par moyen de paiement et la liste jour par caisse en FCFA formates
- [x] #4 Etats chargement, vide, erreur et non configure ; rien n'est ecrit en base
- [x] #5 Tests Compose de l'ecran et verification sur emulateur sans appel a l'API reelle
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
21/10 : cfd81ce. 329 tests JVM, 146 tests instrumentes sur MEmu. Verifie sur emulateur contre un faux serveur local (donnees inventees, adb reverse) : erreur 404 affichee avec Reessayer, 7 jours -> GET /api/recettes?du=2026-10-15&au=2026-10-21, totaux par moyen de paiement et liste par jour, filtre caisse local sans nouvel appel, 30 jours -> nouvel appel du/au. Aucun appel a l'API reelle.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Ecran Recettes (depuis l'accueil quand adresse et cle sont reglees) : periode Aujourd'hui / 7 jours / 30 jours / Ce mois / libre (92 jours max), filtre caisse, totaux especes / MoMo / Orange Money / cheque et detail par jour et par caisse en FCFA ; consultation en ligne de GET /recettes, rien stocke. Verifie par tests JVM et Compose et sur emulateur contre un faux serveur.
<!-- SECTION:FINAL_SUMMARY:END -->
