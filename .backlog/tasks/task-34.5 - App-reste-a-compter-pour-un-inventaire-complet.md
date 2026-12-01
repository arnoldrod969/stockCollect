---
id: TASK-34.5
title: 'App : reste a compter pour un inventaire complet'
status: To Do
assignee: []
created_date: '2026-12-01 03:19'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.4
parent_task_id: TASK-34
ordinal: 44000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Dans un inventaire complet, tout article en stock non compte passe a 0 a la validation. L'app liste les articles attendus dans l'emplacement qui n'ont encore ete comptes par personne, avec la progression, pour qu'aucun ne soit oublie.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Un inventaire complet affiche la progression (comptes / attendus) et la liste des articles en stock non encore comptes
- [ ] #2 Un article compte par une autre tablette du meme inventaire sort de la liste apres envoi ou rafraichissement
- [ ] #3 La liste fonctionne sans reseau a partir du catalogue telecharge
- [ ] #4 Tests JVM ; recette telephone
<!-- AC:END -->
