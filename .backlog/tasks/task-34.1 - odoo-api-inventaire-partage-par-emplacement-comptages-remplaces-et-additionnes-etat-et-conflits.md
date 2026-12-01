---
id: TASK-34.1
title: >-
  odoo-api : inventaire partage par emplacement, comptages remplaces et
  additionnes, etat et conflits
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 03:18'
updated_date: '2026-12-01 03:37'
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
- [x] #1 Une route donne l'inventaire StockCollect en cours d'un emplacement (id, nom, mode, ouvert par, date, etat), ou aucun
- [x] #2 Creer un inventaire sur un emplacement qui en a deja un en cours est refuse avec l'inventaire existant ; le rejoindre est possible quel que soit le mode
- [x] #3 Renvoyer une session remplace ses quantites : apres plusieurs envois, chaque ligne Odoo vaut la somme des derniers totaux de chaque session, y compris a la baisse ; rien n'est compte deux fois
- [x] #4 Une ligne Odoo modifiee hors de l'API depuis sa derniere ecriture n'est pas ecrasee : la reponse la signale avec la valeur Odoo, l'auteur et la date ; une resolution explicite (garder Odoo / ecrire le comptage) existe
- [x] #5 La reponse d'envoi et une route de lecture donnent l'etat du document Odoo et, par ligne, On Hand, compte total, part de la session et ecart
- [x] #6 Un envoi vers un document valide ou annule est refuse avec un code distinct ; le document n'est jamais valide par l'API
- [x] #7 Tests Django couvrant creer/rejoindre, remplacement et somme des parts, conflit, document valide ; recette e2e contre l'Odoo local
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Modeles (migration 0005) : Inventaire (document Odoo StockCollect : id Odoo, emplacement, mode, ouvert par, ouvert = au plus un par emplacement via contrainte unique conditionnelle), SessionInventaire (session_id de la tablette, inventaire, utilisateur, login, tablette, dernier envoi), Part (totaux d'une session par produit/lot) et LigneGeree (ligne Odoo ecrite par l'API : cle produit/lot/emplacement, id de ligne, valeur ecrite, prefill, figee_odoo + total des parts au moment du choix).
2. Routes : GET /inventaires?emplacement= (l'inventaire en cours ou null, + nombre d'autres documents Odoo ouverts) ; POST /inventaires (cree, 409 avec l'existant) ; GET /inventaires/<id>?session_id= (etat + lignes) ; PUT /inventaires/<id>/sessions/<session_id> (remplace la part, synchronise, renvoie etat + lignes + erreurs ; 409 + etat si document valide/annule) ; POST /inventaires/<id>/conflits (garder_odoo | ecrire_comptage).
3. Synchronisation : cible d'une ligne = somme des parts ; une ligne Odoo dont la valeur differe de la derniere valeur ecrite par l'API (ou cree hors API) et ou des tablettes ont compte = conflit, jamais ecrasee (valeur Odoo, write_uid, write_date).
4. Decisions utilisateur (01/12) : garder_odoo fige la ligne a la valeur Odoo ; tout changement ulterieur du total des tablettes sur cet article redevient un conflit. Un article envoye ne peut plus etre retire d'une session : un envoi qui omet un article deja envoye est refuse (422) ; corriger a 0 reste possible (c'est un comptage).
5. Complet : lignes a 0 posees a la creation (stock != 0 de l'emplacement et enfants), enregistrees comme lignes gerees ; reprise si coupure.
6. Etat Odoo relu a chaque appel (draft/confirm = EN_COURS, done = VALIDE, cancel/supprime = ANNULE) ; un inventaire clos libere l'emplacement.
7. Tests Django (faux Odoo etendu : write_uid/write_date, theoretical_qty) puis recette e2e contre l'Odoo local. POST /documents historique inchange.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Fait dans ../odoo-api (depot git initialise le 01/12, branche feat/inventaire-partage) : migration 0005 (Inventaire, SessionInventaire, Part, LigneGeree), inventory/inventaires.py (decider pur + synchronisation), inventory/api/vues_inventaires.py, README.
Tests : 125 OK (dont 25 nouveaux dans test_inventaires.py, table de decision comprise).
Recette e2e contre l'Odoo local (cle d'API) : document 4792 PARTIEL sur WH/MAGASIN CENTRAL PF (deux sessions : 5+3=8, renvoi de A a 4 -> 7 ; retrait refuse 422 ; modification Odoo a 10 non ecrasee, conflit avec auteur ; garder_odoo puis nouveau total -> conflit comptage_change_apres_choix ; ecrire_comptage -> 11) ; document 4793 COMPLET sur WH/MAGASIN CENTRAL PF/Retours Marche Central (ligne a 0 pre-remplie geree, comptage 4 -> ecart -1). Aucun document valide. 32 autres documents Odoo ouverts sur l'emplacement 8, signales par GET /inventaires.
write_date d'Odoo (UTC) rendu en heure de Douala.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
odoo-api sait tenir un inventaire partage par emplacement : un seul en cours (contrainte en base), cree ou rejoint par les tablettes ; chaque envoi d'une session remplace sa part et la ligne Odoo vaut la somme des parts ; un article deja envoye ne peut plus etre omis ; une ligne modifiee, ajoutee ou supprimee dans Odoo web est un conflit jamais ecrase (auteur, date), tranche par garder_odoo (fige) ou ecrire_comptage ; etat du document relu a chaque appel, envoi refuse (409) une fois valide ou annule. Chaque ligne rendue porte On Hand, compte, ecart, part et total des tablettes. Verifie par 125 tests Django et une recette e2e sur l'Odoo local (documents 4792 et 4793, non valides). POST /documents inchange.
<!-- SECTION:FINAL_SUMMARY:END -->
