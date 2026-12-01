---
id: TASK-34.8
title: >-
  App : liste complete des lignes de l'inventaire comme Odoo, filtre et saisie
  par ligne
status: To Do
assignee: []
created_date: '2026-12-01 09:15'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.7
parent_task_id: TASK-34
ordinal: 47000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Decision utilisateur (01/12) : dans un inventaire Odoo complet, l'app affiche toute la liste des lignes du document comme Odoo le fait (article, emplacement, lot, On Hand, Compte, Ecart), avec un champ filtre (nom, code, lot) et un appui sur une ligne pour saisir la quantite comptee. L'ancienne maniere (ne voir que les ~220 lignes en stock) reste disponible comme filtre 'En stock seulement', coche par defaut. Les lignes des sous-emplacements s'affichent avec leur emplacement et se comptent dans ce sous-emplacement. Compte est pre-rempli avec l'On Hand (TASK-34.7) : les textes qui disent qu'un article non compte passe a 0 doivent changer. Le libelle 'Compte 42 (vous 40)' n'etait pas clair pour l'utilisateur : le dire explicitement (vous / autres tablettes).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 Un inventaire complet offre la liste de toutes les lignes du document (lue dans la copie lignes_odoo, disponible hors ligne), avec article, emplacement, lot, On Hand, Compte et Ecart
- [ ] #2 Filtre texte sur nom, code et lot (sans accents ni casse) ; filtre 'En stock seulement' coche par defaut, le nombre de lignes cachees est indique
- [ ] #3 Un appui sur une ligne saisit la quantite comptee pour ce produit, ce lot et cet emplacement ; le comptage d'un sous-emplacement est envoye avec son emplacement
- [ ] #4 Le lot et l'emplacement du comptage sont visibles sur la ligne de saisie
- [ ] #5 Totaux explicites : 'Total 42 : vous 40, autres tablettes 2 · Ecart -3' ; les avertissements 'non compte = 0' remplaces par 'non compte = garde son stock' pour un complet cree apres TASK-34.7
- [ ] #6 Inventaire partiel et Nirgescom inchanges ; tests JVM ; recette emulateur
<!-- AC:END -->
