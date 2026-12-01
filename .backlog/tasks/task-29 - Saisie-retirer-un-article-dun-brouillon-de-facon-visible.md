---
id: TASK-29
title: 'Saisie : retirer un article d''un brouillon de facon visible'
status: Done
assignee: []
created_date: '2026-10-21 15:37'
updated_date: '2026-10-21 16:55'
labels:
  - ui
dependencies: []
ordinal: 30000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
L'utilisateur ne trouve pas comment retirer un article d'un inventaire ou d'une pre-commande en brouillon : seul le balayage (geste cache) le permet. Rendre la suppression visible, avec annulation.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Sur une ligne d'un brouillon, un geste visible retire l'article (bouton − a la quantite minimale devenant une corbeille, ou menu), en inventaire comme en pre-commande
- [x] #2 Un Snackbar Annuler restaure la ligne a l'identique ; le balayage reste possible
- [x] #3 Impossible sur une session cloturee
- [x] #4 Tests Compose et verification sur emulateur
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Verification : testDebugUnitTest OK, connectedDebugAndroidTest 174/174 sur l'emulateur 127.0.0.1:21503 (apres 3a85fef). Correctif 3a85fef : les Snackbars de retour etaient en file (une coroutine chacun) ; apres 5 scans, le « Annuler » d'un retrait defaisait un ancien +1. montrerSnackbar annule maintenant le job precedent. Emulateur : corbeille a la quantite 1, appui long › Retirer de la session puis Annuler restaure la ligne.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Retrait visible d'une ligne de brouillon : corbeille a la derniere unite, appui long « Retirer de la session », balayage conserve, Snackbar Annuler qui restaure a l'identique (et vise toujours la derniere action). Verifie par EcranSaisieTest et sur emulateur.
<!-- SECTION:FINAL_SUMMARY:END -->
