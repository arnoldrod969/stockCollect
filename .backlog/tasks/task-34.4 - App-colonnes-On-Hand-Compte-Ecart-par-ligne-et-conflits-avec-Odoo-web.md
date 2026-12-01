---
id: TASK-34.4
title: 'App : colonnes On Hand / Compte / Ecart par ligne et conflits avec Odoo web'
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 03:19'
updated_date: '2026-12-01 05:37'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.2
parent_task_id: TASK-34
ordinal: 43000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Chaque ligne d'une session Odoo montre, apres envoi, On Hand (stock theorique du document Odoo), Compte (total de toutes les personnes), Ecart, et la part de cette tablette. Une ligne en conflit (modifiee dans Odoo web) est signalee avec qui et quand ; l'utilisateur s'entend avec cette personne puis choisit explicitement de garder la valeur Odoo ou d'ecrire son comptage.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Apres un envoi, chaque ligne affiche On Hand, Compte, Ecart et la part de la tablette, identiques au document Odoo
- [x] #2 Avant tout envoi, la ligne dit que les valeurs Odoo ne sont pas encore connues (pas de chiffre invente)
- [x] #3 Une ligne en conflit est visible dans la liste avec la valeur Odoo, l'auteur et la date, et n'est jamais ecrasee sans choix explicite confirme
- [x] #4 Les valeurs restent visibles sans reseau (dernier envoi), avec leur date
- [x] #5 Tests JVM de la presentation ; recette telephone avec une modification faite dans Odoo web
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. lignes_odoo (base v9, migration 8->9, schema 9.json, MigrationTest) : copie des lignes du document, remplacee en bloc par session.
2. ReponsesInventaires/InventairesOdooClient : LigneDocument, ConflitLigne, Ok.lignes, POST /inventaires/<id>/conflits.
3. LignesOdoo (pur, LignesOdooTest) : versEntite, parCle, valeurs, messageConflit, libelles des choix, avis, provenance.
4. SyncService : garder les lignes a chaque envoi / rafraichir / choix, resoudreConflit (409 = deja regle, relecture), observerLignesOdoo.
5. Saisie : valeurs sous chaque ligne, bandeau des conflits, date des valeurs, DialogueConflitOdoo (rien preselectionne, Confirmer grise). Detail : valeurs en lecture seule.
6. Tests JVM + instrumentes (LignesOdooDaoTest), recette telephone avec une modification dans Odoo web, CLAUDE.md.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Recette telephone 01/12 (SM-A075F, odoo-api local, doc 4798, MAGASIN CENTRAL PF) :
- envoi de 11716=40 et 11717=3 : lignes 'En stock 45 · Compte 40 · Ecart -5 · Ma part 40' et 'En stock 217 · Compte 3 · Ecart -214 · Ma part 3', identiques a stock.inventory.line (theoretical_qty/product_qty) ; avant envoi l'en-tete dit 'Stock et ecarts Odoo connus apres le premier envoi'.
- 11716 passe a 42 dans Odoo web (navigateur, compte TEDAH Marius) ; Rafraichir -> bandeau '1 ligne en conflit', ligne 'Modifiee dans Odoo par TEDAH Marius le 01/12/2026 06:28 : 42. Les tablettes ont compte 40.' ; un nouvel Envoyer laisse 42 dans Odoo.
- Dialogue : Confirmer grise tant que rien n'est choisi. Garder Odoo -> conflit leve, Odoo reste 42 ; tablette 41 + Envoyer -> conflit 'comptage change apres choix', Odoo reste 42 ; Ecrire le comptage -> Odoo 41.
- Hors ligne (adb reverse retire, app relancee) : valeurs et date toujours affichees, Rafraichir -> 'Serveur injoignable'.
- Doc 4798 annule ensuite (jamais valide) : session fermee, Detail montre les valeurs en lecture seule.
Tests : JVM tous verts (dont LignesOdooTest, 10 tests). Instrumentes sur MEmu : 193 tests, 192 verts ; EcranRecettesTest.cent_caisses_se_cherchent_par_nom_ou_code echoue aussi sur le commit precedent fd0e778 (verifie dans un worktree) : prealable, sans lien avec cette tache. EcranSaisieTest.cloture_sessionVide... a echoue une fois puis passe a la relance (instable).
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Chaque ligne d'un inventaire Odoo partage montre On Hand, Compte, Ecart et la part de la tablette, lus dans le document Odoo (copie lignes_odoo, base v9, lisible hors ligne et datee). Une ligne modifiee dans Odoo web est signalee avec la valeur, l'auteur et la date ; seul un choix explicite confirme (garder Odoo / ecrire le comptage, POST /inventaires/<id>/conflits) la change. Verifie par LignesOdooTest, LignesOdooDaoTest, MigrationTest 8->9 et une recette telephone avec une modification faite dans Odoo web (doc 4798, les deux choix).
<!-- SECTION:FINAL_SUMMARY:END -->
