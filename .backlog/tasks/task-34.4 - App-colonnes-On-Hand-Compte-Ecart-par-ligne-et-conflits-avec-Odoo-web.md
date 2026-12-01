---
id: TASK-34.4
title: 'App : colonnes On Hand / Compte / Ecart par ligne et conflits avec Odoo web'
status: To Do
assignee: []
created_date: '2026-12-01 03:19'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.2
parent_task_id: TASK-34
ordinal: 43000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Chaque ligne d'une session Odoo montre, apres envoi, On Hand (stock theorique du document Odoo), Compte (total de toutes les personnes), Ecart, et la part de cette tablette. Une ligne en conflit (modifiee dans Odoo web) est signalee avec qui et quand ; l'utilisateur s'entend avec cette personne puis choisit explicitement de garder la valeur Odoo ou d'ecrire son comptage.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Apres un envoi, chaque ligne affiche On Hand, Compte, Ecart et la part de la tablette, identiques au document Odoo
- [ ] #2 Avant tout envoi, la ligne dit que les valeurs Odoo ne sont pas encore connues (pas de chiffre invente)
- [ ] #3 Une ligne en conflit est visible dans la liste avec la valeur Odoo, l'auteur et la date, et n'est jamais ecrasee sans choix explicite confirme
- [ ] #4 Les valeurs restent visibles sans reseau (dernier envoi), avec leur date
- [ ] #5 Tests JVM de la presentation ; recette telephone avec une modification faite dans Odoo web
<!-- AC:END -->
