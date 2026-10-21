---
id: TASK-27
title: 'Recettes : filtres periode et caisse plus clairs'
status: Done
assignee: []
created_date: '2026-10-21 12:58'
updated_date: '2026-10-21 13:27'
labels:
  - ui
dependencies: []
ordinal: 28000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Retour utilisateur : le champ « Autre periode » n'est pas intuitif et les puces de caisse ne tiennent pas a 100 caisses. Remplacer par un selecteur de periode (fleches precedent/suivant + volet avec raccourcis et deux champs Du / Au a date unique) et un champ Caisse ouvrant un volet avec recherche nom/code, dernieres caisses choisies, liste triee par montant. Suite de TASK-26.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 La periode se change par fleches (decalage de la duree courante, pas de futur) ou par un volet avec raccourcis et deux champs Du / Au a date unique, 92 jours au plus
- [x] #2 La caisse se choisit dans un volet avec recherche par nom ou code, « Toutes les caisses » et les dernieres caisses choisies en tete, puis la liste triee par montant de la periode
- [x] #3 Les filtres tiennent sur une barre compacte ; utilisable a 100+ caisses
- [x] #4 Logique pure testee en JVM, tests Compose, verification sur emulateur contre un faux serveur a 100 caisses
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
21/10 : 7cff1d9 (agent, caisse en liste deroulante avec recherche a la demande de l'utilisateur, pas de volet) + retouches. 351+ tests JVM, 152 tests instrumentes sur MEmu. Verifie sur emulateur contre un faux serveur a 100 caisses inventees : recherche « gare » -> 10 caisses, selection sans nouvel appel, Mois dernier -> du=2026-09-01&au=2026-09-30, fleche precedente -> aout, caisse conservee. Aucun appel a l'API reelle.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Periode : selecteur a fleches et volet (7 raccourcis + Du / Au). Caisse : liste deroulante avec recherche nom/code, recentes, tri par montant ; utilisable a 100 caisses. Verifie par tests JVM/Compose et sur emulateur avec 100 caisses.
<!-- SECTION:FINAL_SUMMARY:END -->
