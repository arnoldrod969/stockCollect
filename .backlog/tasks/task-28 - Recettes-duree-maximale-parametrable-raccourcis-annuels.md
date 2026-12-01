---
id: TASK-28
title: 'Recettes : duree maximale parametrable, raccourcis annuels'
status: Done
assignee: []
created_date: '2026-10-21 15:37'
updated_date: '2026-10-21 16:55'
labels:
  - ui
dependencies: []
ordinal: 29000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Le plafond de 92 jours de TASK-27 n'est pas une regle de l'API (SPEC §4.7 n'en a pas). L'utilisateur veut que la duree maximale soit parametrable dans les Reglages. Ajouter aussi les raccourcis Cette annee / Annee derniere.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Un reglage dans Reglages fixe la duree maximale de consultation des recettes (Sans limite par defaut, ou 1, 3, 6, 12 mois), lu par la validation Du / Au et par les raccourcis
- [x] #2 Raccourcis Cette annee et Annee derniere, desactives ou signales si le reglage les interdit
- [x] #3 Le message de depassement cite la limite reglee et ou la changer
- [x] #4 Tests JVM et Compose, verification sur emulateur
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Verification : testDebugUnitTest OK, connectedDebugAndroidTest 174/174 sur l'emulateur 127.0.0.1:21503 (apres 3a85fef). Emulateur : dialogue Reglages › Recettes (5 choix), limite 1 mois -> Cette annee / Annee derniere grises avec « limite reglee : 1 mois ».
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Duree maximale des recettes parametrable (DureeMaxRecettes, sans limite par defaut, PreferencesRecettes cle duree_max), raccourcis Cette annee / Annee derniere, refus avant requete (horsLimite) et raccourcis desactives (refusRaccourci). Verifie par tests JVM/Compose et sur emulateur avec le faux serveur.
<!-- SECTION:FINAL_SUMMARY:END -->
