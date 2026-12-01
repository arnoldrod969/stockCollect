---
id: TASK-35
title: Rejoindre un inventaire deja ouvert dans Odoo web
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 11:18'
updated_date: '2026-12-01 11:52'
labels:
  - odoo
dependencies: []
ordinal: 48000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Decision utilisateur (01/12, inventaire reel en prod) : les magasiniers ont deja commence l'inventaire dans Odoo web ; l'app doit pouvoir rejoindre ce document au lieu d'en creer un autre (valider deux documents sur un emplacement applique deux fois les ecarts : deltatech genere un mouvement par ligne = Compte - theorique). Decisions : (1) un article deja saisi dans Odoo web et compte aussi par une tablette est un conflit, choisi sur la tablette : garder Odoo, ecrire les tablettes, ou ADDITIONNER (rayons differents) ; (2) tant qu'un document est ouvert dans Odoo sur l'emplacement, l'app ne peut que le rejoindre, plus de creation en parallele.
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Les deux volets sont livres : odoo-api adopte un document ouvert dans Odoo web (TASK-35.1, commit f25c9a4 du depot odoo-api) et l'app le rejoint, avec le choix Additionner (TASK-35.2, commit c4ceacf). Recette de bout en bout sur l'Odoo de test.
<!-- SECTION:FINAL_SUMMARY:END -->
