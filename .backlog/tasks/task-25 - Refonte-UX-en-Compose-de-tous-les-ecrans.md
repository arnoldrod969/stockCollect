---
id: TASK-25
title: Refonte UX en Compose de tous les ecrans
status: To Do
assignee: []
created_date: '2026-10-20 15:43'
labels:
  - compose
  - ui
  - ux
dependencies:
  - TASK-21
  - TASK-23
  - TASK-24
ordinal: 26000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Reecrire les 12 ecrans en Compose (Navigation Compose, ViewModels conserves) avec la nouvelle UX : saisie unique avec scan +1 en inventaire, feuille de quantite en pre-commande, suppression avec annulation, envoi propose apres cloture, sessions a envoyer a l'accueil, consultation d'article depuis l'accueil sans ajout a une session, stock en 3 onglets, parametres avec Apparence, tablette et telephone, clair et sombre. Direction visuelle validee par l'utilisateur sur maquettes avant le code.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Tous les ecrans sont en Compose ; fragments, layouts XML, adapters et Safe Args supprimes
- [ ] #2 Inventaire : un scan (camera ou clavier) ajoute 1 sans quitter la saisie, avec annulation possible
- [ ] #3 Apres cloture, l'envoi a Nirgescom et l'export CSV sont proposes sur place
- [ ] #4 Le scan depuis l'accueil n'ajoute jamais de ligne a une session
- [ ] #5 Un article sans code-barres principal trouve par la recherche s'affiche correctement
- [ ] #6 Tests UI Compose sur scan +1, pre-commande, cloture puis envoi, suppression annulee
- [ ] #7 Le build release fonctionne sur l'emulateur
<!-- AC:END -->
