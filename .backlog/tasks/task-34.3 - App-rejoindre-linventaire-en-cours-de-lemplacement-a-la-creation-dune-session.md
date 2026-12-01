---
id: TASK-34.3
title: >-
  App : rejoindre l'inventaire en cours de l'emplacement a la creation d'une
  session
status: To Do
assignee: []
created_date: '2026-12-01 03:19'
updated_date: '2026-12-01 03:29'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.2
parent_task_id: TASK-34
ordinal: 42000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Nouvelle session en mode Odoo : l'app demande a odoo-api s'il existe un inventaire StockCollect en cours sur l'emplacement ; si oui elle propose de le rejoindre (mode, ouvert par, depuis quand) au lieu d'en creer un autre ; sinon elle propose partiel ou complet comme aujourd'hui. Plusieurs tablettes ou comptes comptent ainsi dans le meme document Odoo.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Avec un inventaire en cours sur l'emplacement, la seule option est de le rejoindre ; son mode est repris, non choisi
- [ ] #2 Sans inventaire en cours, partiel ou complet se choisissent comme avant et l'inventaire est cree
- [ ] #3 Sans reseau a la creation : comportement explique a l'utilisateur et decide avec lui (creation locale rattachee au premier envoi, ou refus)
- [ ] #4 Recette a deux appareils (telephone + emulateur) sur le meme emplacement : les deux comptages arrivent dans un seul document Odoo
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Decision utilisateur (01/12) : sans reseau, la creation d'une session Odoo est refusee (pas de creation locale rattachee plus tard).
<!-- SECTION:NOTES:END -->
