---
id: TASK-34.2
title: >-
  App : session Odoo en cours tant que le document Odoo l'est (plus de cloture,
  envoi repetable)
status: To Do
assignee: []
created_date: '2026-12-01 03:19'
updated_date: '2026-12-01 03:29'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.1
parent_task_id: TASK-34
ordinal: 41000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
En mode Odoo, plus de bouton Cloturer : la session reste modifiable apres envoi, le bouton Envoyer renvoie les totaux de la session, et l'etat du document Odoo (en cours, valide, annule) est relu a chaque envoi et a la demande. Valide ou annule dans Odoo : la session passe en lecture seule. Les sessions Odoo d'avant (deja cloturees) restent lisibles. Nirgescom inchange. Changement de schema probable (base v8 : id du document Odoo, etat, date du dernier envoi, valeurs par ligne).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Une session Odoo n'a plus de cloture : apres un envoi reussi, on peut ajouter, corriger, retirer des lignes et renvoyer
- [ ] #2 L'etat du document Odoo est affiche (Accueil, Sessions, Detail, Saisie) et relu a chaque envoi et par une action Rafraichir
- [ ] #3 Document valide ou annule dans Odoo : la session devient lecture seule ; des comptages faits apres le dernier envoi sont signales comme non transmis
- [ ] #4 Sans reseau, la saisie continue ; l'envoi echoue proprement et se refait plus tard
- [ ] #5 Le mode Nirgescom garde cloture, envoi unique et export CSV a l'identique (tests existants verts)
- [ ] #6 Migration v7 vers v8 testee (MigrationTest), tests JVM des decisions, recette sur le telephone
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Decision utilisateur (01/12) : un article compte et envoye ne doit plus pouvoir etre retire de la session (perte de trace) ; sa quantite reste corrigeable, y compris a 0. Sans reseau, pas de creation de session Odoo (34.3).
<!-- SECTION:NOTES:END -->
