---
id: TASK-33
title: 'Mode Odoo : separer l''app de Nirgescom, connexion par compte Odoo'
status: Done
assignee:
  - '@claude'
created_date: '2026-11-16 05:12'
updated_date: '2026-11-30 12:10'
labels:
  - odoo
  - ui
  - sync
dependencies: []
ordinal: 34000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Decision utilisateur (16/11) : Nirgescom reste longtemps, mais pour le moment l'app ne doit montrer que ce qui sert a Odoo. Pre-commandes, recettes, import CSV articles / codes-barres, stock Nirgescom et libelles Nirgescom disparaissent en mode Odoo ; le code Nirgescom est garde (mode masque), rien n'est supprime. Fonctions communes : saisie, cloture, historique, export CSV de secours, apparence. Decisions : documents crees dans Odoo par le compte technique d'odoo-api avec le nom du magasinier connecte inscrit ; le magasinier se connecte avec son compte Odoo ; il ne voit que les entrepots autorises par son compte, puis un emplacement interne ; a la creation de la session il choisit inventaire partiel (articles comptes seulement) ou complet (stock de l'emplacement pre-rempli, non comptes a 0 a la validation) ; tout le catalogue stockable est telecharge, avec un filtre en stock dans l'emplacement a la saisie ; l'utilisateur voit que les lots viennent d'Odoo et de quand.
<!-- SECTION:DESCRIPTION:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Mode Odoo complet : odoo-api accepte le compte Odoo du magasinier, ses entrepots autorises et l'inventaire partiel ou complet (33.1) ; l'app se connecte avec ce compte, choisit l'emplacement et telecharge son catalogue (33.2) ; elle masque tout ce qui est propre a Nirgescom (33.3) ; elle propose partiel ou complet, filtre la recherche sur le stock de l'emplacement et dit d'ou viennent les lots (33.4). Recette sur le telephone contre l'Odoo local : documents 4789 (PARTIEL) et 4790 (COMPLET) crees, non valides.
<!-- SECTION:FINAL_SUMMARY:END -->
