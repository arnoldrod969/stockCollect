---
id: TASK-34.8
title: >-
  App : liste complete des lignes de l'inventaire comme Odoo, filtre et saisie
  par ligne
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 09:15'
updated_date: '2026-12-01 10:14'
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
- [x] #1 Un inventaire complet offre la liste de toutes les lignes du document (lue dans la copie lignes_odoo, disponible hors ligne), avec article, emplacement, lot, On Hand, Compte et Ecart
- [x] #2 Filtre texte sur nom, code et lot (sans accents ni casse) ; filtre 'En stock seulement' coche par defaut, le nombre de lignes cachees est indique
- [x] #3 Un appui sur une ligne saisit la quantite comptee pour ce produit, ce lot et cet emplacement ; le comptage d'un sous-emplacement est envoye avec son emplacement
- [x] #4 Le lot et l'emplacement du comptage sont visibles sur la ligne de saisie
- [x] #5 Totaux explicites : 'Total 42 : vous 40, autres tablettes 2 · Ecart -3' ; les avertissements 'non compte = 0' remplaces par 'non compte = garde son stock' pour un complet cree apres TASK-34.7
- [x] #6 Inventaire partiel et Nirgescom inchanges ; tests JVM ; recette emulateur
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Implementation : base v10 (lignes_collecte.emplacement_id, lignes_odoo.emplacement, MIGRATION_9_10 + MigrationTest 9->10 et 1->10), cle odoo:<id>|<lot>@<emp> pour un sous-emplacement seulement (cles existantes inchangees). Regles pures dans ListeInventaire.kt (ListeInventaireTest) ; ResteACompter couvre les sous-emplacements, attendue = theorique > 0, comptee si valeur pre-remplie changee (ni 0 ni On Hand). Feuille FeuilleListeInventaire (puces En stock seulement par defaut / A compter, Tout afficher, progression de preparation + Rafraichir) et DialogueQuantiteListe (pre-rempli : quantite de la tablette sinon On Hand, ecart en direct) -> SaisieViewModel.saisirQuantiteListe (fixe la quantite, cree la ligne, 0 compris). CorpsEnvoi et resoudreConflit envoient emplacement_id. Textes : Total N : vous X, autres tablettes Y ; Vous au lieu de Ma part ; cartes Nouvelle session : un article non compte garde son stock. Recette emulateur (doc 4809, annule ensuite) : 220 lignes a la creation avec Preparation 220 / 6378, puis 6378 lignes ; filtre 00018 -> 3 lignes dont lot 221 dans Retours Marche Central, 17 masquees ; saisie 4 dans le sous-emplacement -> Odoo : 4 sur la ligne Retours, les autres gardent leur On Hand ; tablette B simulee 2 + emulateur 3 sur 00004 -> Total 5 : vous 3, autres tablettes 2 · Ecart +5, Odoo 5. Tests JVM : 486, 0 echec.

Tests instrumentes sur l'emulateur : 195, 0 echec (dont migration9vers10 et migration1vers10). Un premier passage avait 7 echecs dus a l'etat de l'emulateur (app restee en mode Odoo apres la recette, adb reverse actif) : un test a cree le document Odoo 4810 (partiel vide), annule ensuite ; relance apres desinstallation et sans adb reverse : tout passe. A retenir : avant connectedDebugAndroidTest, retirer adb reverse tcp:8000 et partir d'une app sans donnees.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Liste complete de l'inventaire Odoo complet comme Odoo (6 378 lignes article/lot/emplacement, sous-emplacements compris), filtre texte et puces En stock seulement (par defaut, l'ancienne facon a ~220) / A compter, saisie de la quantite par ligne (sous-emplacement envoye avec emplacement_id), progression de la preparation du document, libelles explicites (Total N : vous X, autres tablettes Y ; un article non compte garde son stock). Base v10. Verifie : 486 tests JVM, 195 tests instrumentes, recette emulateur sur le document 4809 contre l'Odoo local (comptes verifies dans Odoo, document annule).
<!-- SECTION:FINAL_SUMMARY:END -->
