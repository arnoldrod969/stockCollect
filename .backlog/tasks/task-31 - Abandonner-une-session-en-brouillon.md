---
id: TASK-31
title: Abandonner une session en brouillon (gardee en trace)
status: Done
assignee: []
created_date: '2026-10-21 15:54'
updated_date: '2026-10-21 16:55'
labels:
  - ui
  - data
dependencies: []
ordinal: 32000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Aucun moyen aujourd'hui d'annuler un inventaire ou une pre-commande en brouillon. Decision utilisateur (21/10) : garder une trace. Nouveau statut ABANDONNEE (texte, pas de migration), transition BROUILLON -> ABANDONNEE par UPDATE garde, lignes conservees, date d'abandon dans date_heure_cloture. Une session abandonnee reste lisible dans l'historique mais ne peut plus etre modifiee, cloturee, exportee ni envoyee ; son num_document n'est jamais reutilise.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Depuis la saisie d'un brouillon, « Abandonner le brouillon » passe la session en ABANDONNEE apres confirmation nommant le type, le client/numero et le nombre d'articles ; lignes conservees
- [x] #2 La transition est gardee en SQL par statut = BROUILLON ; une session abandonnee ne peut etre ni reprise, ni cloturee, ni exportee, ni envoyee, ni comptee « a envoyer »
- [x] #3 L'historique montre les sessions abandonnees (pastille neutre, filtre si besoin) et leur detail en lecture seule ; apres abandon, retour a l'accueil
- [x] #4 Tests Room instrumentes (garde de statut, lignes conservees) et Compose
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Verification : testDebugUnitTest OK, connectedDebugAndroidTest 174/174 sur l'emulateur 127.0.0.1:21503 (apres 3a85fef). Emulateur : abandon d'une pre-commande (dialogue nommant client, numero, 3 articles), retour a l'accueil, pastille Abandonnee grise, puce « Abandonnees (1) », detail en lecture seule. Correctif 5fd4175 : le detail affichait « Pas encore envoyee » pour un abandon, il dit maintenant « Ne s'envoie pas ».
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
BROUILLON -> ABANDONNEE par UPDATE garde (SessionDao.abandonner), lignes et numero conserves (jamais reutilise), jamais repris/exporte/envoye ni compte a envoyer ; pastille neutre, filtre Abandonnees, detail en lecture seule. Verifie par tests Room/Compose et sur emulateur.
<!-- SECTION:FINAL_SUMMARY:END -->
