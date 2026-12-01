---
id: TASK-35.2
title: 'App : rejoindre un inventaire ouvert dans Odoo web'
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 11:18'
updated_date: '2026-12-01 11:52'
labels:
  - odoo
  - ui
dependencies:
  - TASK-35.1
parent_task_id: TASK-35
ordinal: 50000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Nouvelle session en mode Odoo : chaque document ouvert dans Odoo sur l'emplacement devient une carte Rejoindre (nom, auteur, date, mode, pre-remplissage) ; non rejoignable : raison affichee ; plus de cartes partiel/complet tant qu'il y en a un. La session nait rattachee au document choisi, dans son mode. Pre-remplissage a zero : les textes disent qu'un article non compte passe a 0. Dialogue de conflit : troisieme choix Additionner.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Les documents ouverts dans Odoo sont proposes a rejoindre ; sans inventaire a rejoindre ni document ouvert, partiel/complet comme avant
- [x] #2 Rejoindre cree une session rattachee au document, dans son mode ; le pre-remplissage est garde et les textes en tiennent compte
- [x] #3 Le dialogue de conflit propose Additionner (valeur Odoo + tablettes) quand Odoo porte une valeur
- [x] #4 Tests JVM ; recette emulateur sur un document cree dans Odoo web
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Validation : testDebugUnitTest 493 tests, 0 echec ; connectedDebugAndroidTest 197/0 sur l'emulateur (migrations 10->11 et 1->11). Recette emulateur contre odoo-api local et l'Odoo de test : document 4813 cree comme dans Odoo web (WH/TRANSIT PDV PF, pre-rempli au stock, lot 277 saisi a 3 dans Odoo). Nouvelle session : une seule carte Rejoindre, pas de partiel/complet. Session rattachee au 4813 en complet ; liste dit « garde son stock ». Envoi : lot 029 -> 1 sans conflit ; lot 277 (tablette 4) -> conflit ; Additionner -> 7 dans Odoo, total en direct « vous 4, Odoo web 3 ». Lignes non comptees inchangees, nom et etat du document intacts ; 4813 annule ensuite. Remarques non traitees : l'heure « lu le » affichee decalee sur l'emulateur (fuseau de l'emulateur, deja avant) ; DialogueQuantiteListe pre-remplit l'On Hand et non la valeur saisie dans Odoo web pour une ligne tapee dans Odoo.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
L'app rejoint un document d'inventaire ouvert dans Odoo web : cartes Rejoindre en Nouvelle session (creation bloquee tant qu'un document est ouvert), session rattachee dans le mode du document avec son pre-remplissage fige (base v11), choix Additionner dans le dialogue de conflit. Verifie par 493 tests JVM, 197 tests instrumentes et une recette emulateur de bout en bout sur l'Odoo de test (commit c4ceacf).
<!-- SECTION:FINAL_SUMMARY:END -->
