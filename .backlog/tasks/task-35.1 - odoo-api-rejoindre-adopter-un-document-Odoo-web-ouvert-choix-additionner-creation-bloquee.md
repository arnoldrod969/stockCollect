---
id: TASK-35.1
title: >-
  odoo-api : rejoindre (adopter) un document Odoo web ouvert, choix additionner,
  creation bloquee
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 11:18'
updated_date: '2026-12-01 11:32'
labels:
  - odoo
  - api
dependencies: []
parent_task_id: TASK-35
ordinal: 49000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
GET /inventaires?emplacement= decrit chaque document ouvert (etat, auteur, date, mode, pre-remplissage, rejoignable + raison). POST /inventaires {emplacement_id, document_id} adopte un document en cours (state confirm, un seul emplacement = celui-ci) : Inventaire cree sur ce document, lignes non touchees depuis leur creation (write_date = create_date) enregistrees comme pre-remplies (LigneGeree prefill, valeur = Compte actuel), lignes deja saisies laissees hors API (conflit si une tablette les compte). Sans document_id, 409 si un document est ouvert dans Odoo sur l'emplacement (autres_documents dans la reponse). Choix de conflit additionner : valeur Odoo + total des tablettes, base gardee pour les envois suivants.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 GET /inventaires?emplacement= rend pour chaque autre document : etat, cree_par, cree_le, mode, preremplissage, rejoignable, raison
- [x] #2 POST /inventaires avec document_id adopte un document en cours sur cet emplacement ; lignes non touchees = pre-remplies, lignes saisies dans Odoo web = conflit si comptees par une tablette
- [x] #3 POST /inventaires sans document_id refuse (409) tant qu'un document est ouvert dans Odoo sur l'emplacement
- [x] #4 Choix de conflit additionner : Odoo recoit valeur Odoo + total des tablettes, et la base reste ajoutee aux envois suivants
- [x] #5 Tests Django ; recette contre l'Odoo local sur un document cree dans Odoo web
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Implemente (odoo-api f25c9a4, branche feat/rejoindre-inventaire-odoo). Ligne intacte = write_date == create_date ET Compte egal au pre-remplissage (stock ou 0) ; dans le doute la ligne reste a Odoo. Document rejoignable : En cours et sur ce seul emplacement (un filtre ne gene pas). Dans un document rejoint, une ligne d'Odoo web est toujours un conflit meme a valeur egale (deux rayons a 3 font 6). Additionner : 422 si la ligne n'existe plus. 147 tests Django verts. Recette Odoo local : documents 4811/4812 crees par le script sur WH/TRANSIT PDV PF (63), adoptes, envoi sans conflit sur ligne intacte (5 -> 1), conflit sur ligne saisie (3 vs 4), additionner 7 puis 9 au renvoi de 6 ; nom et note intacts ; les deux annules.
<!-- SECTION:NOTES:END -->
