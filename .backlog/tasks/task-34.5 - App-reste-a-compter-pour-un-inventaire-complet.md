---
id: TASK-34.5
title: 'App : reste a compter pour un inventaire complet'
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 03:19'
updated_date: '2026-12-01 06:12'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.4
parent_task_id: TASK-34
ordinal: 44000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Dans un inventaire complet, tout article en stock non compte passe a 0 a la validation. L'app liste les articles attendus dans l'emplacement qui n'ont encore ete comptes par personne, avec la progression, pour qu'aucun ne soit oublie.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Un inventaire complet affiche la progression (comptes / attendus) et la liste des articles en stock non encore comptes
- [x] #2 Un article compte par une autre tablette du meme inventaire sort de la liste apres envoi ou rafraichissement
- [x] #3 La liste fonctionne sans reseau a partir du catalogue telecharge
- [x] #4 Tests JVM ; recette telephone
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Pur, domain/service/ResteACompter.kt (ResteACompterTest) : articles attendus et restants d'un inventaire COMPLET.
   - Source DOCUMENT quand la copie lignes_odoo de la session existe : lignes de l'emplacement de la session, attendue = pre-remplie ou stock theorique non nul ; comptee = total des tablettes connu, ou ligne saisie dans Odoo web (non pre-remplie, ou compte non nul), ou ligne locale de meme cle (meme non envoyee).
   - Source CATALOGUE sinon (hors ligne, avant toute lecture) : articles_odoo a stock non nul, si le catalogue est celui de l'emplacement de la session ; compte = une ligne locale du meme produit.
   - Sinon : rien, avec la consigne de rafraichir ou de telecharger le catalogue de l'emplacement.
2. ArticleOdooDao.enStock(), SessionRepository.articlesOdooEnStock().
3. SaisieViewModel : resteACompter (LiveData) recalcule a chaque changement des lignes, des lignes Odoo ou de la session.
4. Saisie : bandeau 'Reste a compter : N sur M' avec barre de progression (inventaire complet seulement) ; feuille listant les restants (code, nom, lot, stock), un appui compte l'article comme un resultat de recherche.
5. Tests JVM, recette telephone : inventaire complet sur MAGASIN CENTRAL PF, comptage par une 2e tablette (emulateur) qui sort de la liste apres rafraichissement, consultation hors ligne.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Recette 01/12 (telephone SM-A075F + emulateur MEmu, odoo-api local, doc 4799 COMPLET, MAGASIN CENTRAL PF) :
- creation sur le telephone, avant tout envoi : bandeau 'Reste 117 articles a compter · 0 sur 117' depuis le catalogue telecharge, feuille 'D'apres le catalogue telecharge...', filtre par code ; un appui sur 11716 le compte (116 restants).
- Envoyer : source document, '1 sur 219' (219 lignes pre-remplies a l'emplacement 8 = une par lot, verifie dans stock.inventory.line).
- emulateur connecte au meme compte, rejoint l'inventaire, compte 11717, envoie : '2 sur 219'. Telephone avant rafraichissement : 11717 encore listee ; apres Rafraichir : '2 sur 219', 11717 sortie de la liste, provenance 'D'apres le document Odoo lu le 01/12/2026 07:04'.
- hors ligne (adb reverse retire, app relancee) : bandeau et liste (avec lots) intacts.
- correction pendant la recette : un appui sur une ligne 'lot 058' proposait le dernier lot compte ; choisirArticle(article, lot) propose desormais le lot liste (verifie : feuille avec 058, ligne sortie de la liste, 3 sur 219).
- doc 4799 annule ensuite (jamais valide).
Tests : JVM tous verts (ResteACompterTest, 8 tests). Instrumentes : 193 lances, echecs seulement dans EcranRecettesTest (cent_caisses..., prealable, et annee_derniere..., passe a la relance) ; SaisieViewModelTest + EcranSaisieTest relances apres la correction du lot : 25/25.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Un inventaire Odoo complet affiche dans Saisie le reste a compter (bandeau avec progression, feuille filtrable des articles et lots non comptes, un appui compte l'article en proposant le lot liste). Source : la copie du document Odoo (comptages des autres tablettes et d'Odoo web compris) ou, avant toute lecture, le catalogue telecharge de l'emplacement ; tout fonctionne hors ligne. Verifie par ResteACompterTest et une recette a deux appareils (telephone + emulateur) sur le document 4799, en ligne puis hors ligne.
<!-- SECTION:FINAL_SUMMARY:END -->
