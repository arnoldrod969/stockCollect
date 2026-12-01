---
id: TASK-34.1
title: >-
  odoo-api : inventaire partage par emplacement, comptages remplaces et
  additionnes, etat et conflits
status: To Do
assignee: []
created_date: '2026-12-01 03:18'
labels:
  - odoo
  - api
dependencies: []
parent_task_id: TASK-34
ordinal: 40000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Cote odoo-api (depot ../odoo-api). Un inventaire StockCollect en cours au plus par emplacement (documents crees par StockCollect ; les autres documents Odoo ouverts sur l'emplacement sont signales, pas bloquants). Une tablette cree ou rejoint l'inventaire ; chaque envoi d'une session remplace sa part (ses totaux par article et lot) au lieu de l'ajouter ; la quantite comptee d'une ligne Odoo est la somme des parts. Les lignes modifiees dans Odoo web depuis la derniere ecriture de l'API sont des conflits, jamais ecrasees. Les envois Nirgescom (POST /documents historique) ne changent pas.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Une route donne l'inventaire StockCollect en cours d'un emplacement (id, nom, mode, ouvert par, date, etat), ou aucun
- [ ] #2 Creer un inventaire sur un emplacement qui en a deja un en cours est refuse avec l'inventaire existant ; le rejoindre est possible quel que soit le mode
- [ ] #3 Renvoyer une session remplace ses quantites : apres plusieurs envois, chaque ligne Odoo vaut la somme des derniers totaux de chaque session, y compris a la baisse ; rien n'est compte deux fois
- [ ] #4 Une ligne Odoo modifiee hors de l'API depuis sa derniere ecriture n'est pas ecrasee : la reponse la signale avec la valeur Odoo, l'auteur et la date ; une resolution explicite (garder Odoo / ecrire le comptage) existe
- [ ] #5 La reponse d'envoi et une route de lecture donnent l'etat du document Odoo et, par ligne, On Hand, compte total, part de la session et ecart
- [ ] #6 Un envoi vers un document valide ou annule est refuse avec un code distinct ; le document n'est jamais valide par l'API
- [ ] #7 Tests Django couvrant creer/rejoindre, remplacement et somme des parts, conflit, document valide ; recette e2e contre l'Odoo local
<!-- AC:END -->
