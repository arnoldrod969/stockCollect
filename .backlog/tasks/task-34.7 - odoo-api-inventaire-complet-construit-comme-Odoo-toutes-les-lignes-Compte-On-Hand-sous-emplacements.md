---
id: TASK-34.7
title: >-
  odoo-api : inventaire complet construit comme Odoo (toutes les lignes, Compte
  = On Hand, sous-emplacements)
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 09:14'
updated_date: '2026-12-01 09:40'
labels:
  - odoo
  - api
dependencies:
  - TASK-34.6
parent_task_id: TASK-34
ordinal: 46000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Decision utilisateur (01/12) apres comparaison avec un inventaire manuel Odoo ('New test 3', 6378 lignes) : le document Odoo d'un inventaire COMPLET doit suivre le principe d'Odoo, une ligne par (article, lot, emplacement) ou l'article a deja eu du stock, meme a 0 aujourd'hui (tous les stock.quant de l'emplacement et de ses enfants), et non plus seulement les ~220 lignes en stock. La colonne Compte est pre-remplie avec l'On Hand (choix utilisateur, comme 'New test 3') : un article non compte garde donc son stock a la validation, il ne passe plus a 0. Les lignes des sous-emplacements (ex. 'Retours Marche Central') sont incluses et doivent pouvoir etre comptees dans leur sous-emplacement. Aujourd'hui (completer_a_zero) seules les lignes a quant != 0 sont posees a 0, et un comptage tablette s'ajoute a la ligne pre-remplie.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Un inventaire complet cree par odoo-api porte une ligne par (produit, lot, emplacement) de chaque stock.quant de l'emplacement et de ses enfants, quantite nulle comprise, sans doublon, de facon idempotente apres une coupure
- [x] #2 Compte vaut l'On Hand a la creation ; le premier comptage des tablettes sur une ligne remplace cette valeur au lieu de s'y ajouter, et les tablettes suivantes s'additionnent comme avant
- [x] #3 Une ligne pre-remplie modifiee dans Odoo web avant tout comptage tablette n'est pas un conflit ; apres, elle l'est (regles TASK-34.4 inchangees)
- [x] #4 PUT accepte un emplacement par ligne (sous-emplacement de l'inventaire, sinon refus 422) et ecrit le comptage sur la ligne de cet emplacement ; sans emplacement, celui de l'inventaire comme avant
- [x] #5 GET /inventaires/<id> renvoie toutes les lignes avec leur emplacement (id et nom), le lot, theorique, compte, ecart, compte_tablettes, part ; temps et taille mesures sur MAGASIN CENTRAL PF
- [x] #6 Inventaire partiel inchange ; tests Django
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
Mesures 01/12 sur MAGASIN CENTRAL PF (docs de test 4806/4807 annules) :
- la regle d'Odoo (deltatech_stock_inventory._get_quantities) = stock.quant read_group [quantity != '0', location in child_of], groupe (produit, emplacement, lot, paquet, proprietaire) : 6378 groupes, identiques cle pour cle aux lignes de 'New test 3', en 7,6 s par read_group (public, appelable en XML-RPC) ;
- creer les lignes coute ~12 ms/ligne (500 = 6,2 s) : 6378 lignes ~80 s, au-dela du delai d'un POST (client 60 s, app 120 s). Le pre-remplissage d'Odoo lui-meme prenait 109 s.
Plan :
1. Creation (POST) : read_group, puis synchrone seulement les lignes a stock != 0 (~220, ~3 s), Compte = On Hand ; le reste (lignes a 0) pose ensuite par paquets de 250 dans un fil d'arriere-plan, reprenable (verrou en base avec expiration, idempotent : relit les cles existantes avant chaque paquet ; reprise au GET suivant si le fil est mort).
2. LigneGeree prefill avec valeur_ecrite = On Hand ; decider() inchange : le total des tablettes remplace la valeur pre-remplie.
3. Part.location_id (migration) ; PUT accepte emplacement_id par ligne (enfant de l'emplacement de l'inventaire, sinon 422) ; synchroniser / conflits / lignes_inventaire par (produit, lot, emplacement) ; synchroniser et la completion se serialisent (meme verrou) pour ne jamais doubler une ligne.
4. synchroniser ne relit que les lignes des produits concernes ; GET renvoie toutes les lignes + avancement de la preparation (lignes posees / attendues).
5. Tests Django (faux Odoo : read_group, create multiple) ; mesure reelle.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Implemente dans odoo-api (75a8f46, branche feat/inventaire-partage) : lignes_attendues (read_group Odoo), creer_lignes par paquets, preparer_complet sous verrou en base + fil d'arriere-plan (lancer_preparation, reprise a la lecture), Part.location_id (migration 0006), emplacement_id par ligne au PUT et aux conflits, synchroniser limite aux produits envoyes, inventaire.preparation dans les reponses. README mis a jour.
Recette 01/12 contre l'Odoo local (doc 4808, annule ensuite) : POST 201 en 16,1 s avec 220/6378 lignes ; preparation finie en ~2 min ; 4808 = 4803 ('New test 3' cree dans Odoo web) cle pour cle (6378), On Hand identiques, 0 doublon. Envoi pendant la preparation : 00004 (stock 0) -> 7 ; 00018 lot 221 dans 'Retours Marche Central' (id 165) 5 -> 4 (le comptage remplace) ; emplacement 99999 -> 422. Apres preparation : 2e session +2 sur 00004 -> compte 9 (parts additionnees) ; GET 7,5 s / PUT 7,7 s pour 1,8 Mo. Pendant la preparation un PUT a pris 28,7 s (attente des paquets).
Tests Django : 134 OK (9 nouveaux, CompletCommeOdooTest).
A noter pour TASK-34.8 : l'app 34.6 suppose prefill = 0 (ResteACompter.estCompteeDansOdoo : compte != 0) ; avec Compte = On Hand, le reste a compter d'un complet cree apres 34.7 est faux tant que 34.8 n'est pas faite.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
odoo-api construit l'inventaire complet partage comme Odoo : une ligne par quant deja apparu dans l'emplacement et ses sous-emplacements (regle deltatech, read_group), Compte = On Hand, comptages des tablettes qui remplacent puis s'additionnent, parts et envois par emplacement (sous-emplacements comptables, autres refuses en 422). Les ~220 lignes en stock sont posees a la creation, les ~6150 autres en arriere-plan sous verrou (aucun doublon). Verifie par 134 tests Django et une recette sur l'Odoo local : document identique a celui d'Odoo web (6378 lignes), POST 16 s, GET/PUT ~7,5 s pour 1,8 Mo.
<!-- SECTION:FINAL_SUMMARY:END -->
