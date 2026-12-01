---
id: TASK-34.6
title: >-
  App : stock (On Hand) et ecart visibles pendant la saisie d'un inventaire
  complet
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 06:18'
updated_date: '2026-12-01 08:03'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.4
parent_task_id: TASK-34
ordinal: 45000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Demande utilisateur (01/12) : sur un inventaire complet, pendant qu'il saisit les quantites comptees, le magasinier doit voir pour chaque ligne la quantite en stock (On Hand) et la difference, sans attendre un envoi. Aujourd'hui (TASK-34.4) ces valeurs n'apparaissent qu'apres envoi ou rafraichissement, et l'ecart affiche est celui lu dans Odoo, pas celui de la quantite en cours de saisie.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Des la creation ou la reprise d'un inventaire complet, chaque ligne affiche le stock On Hand de l'article (et du lot quand il est connu) avant tout envoi
- [x] #2 L'ecart se met a jour a chaque changement de quantite sur la tablette : total compte (comptages des autres tablettes deja lus + quantite saisie ici) moins On Hand
- [x] #3 Quand l'On Hand n'est pas connu, la ligne le dit au lieu d'afficher un chiffre invente
- [x] #4 Fonctionne sans reseau une fois le stock lu ; une ligne en conflit avec Odoo web garde son signalement
- [x] #5 Tests JVM ; recette telephone
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Pur (LignesOdoo.enDirect + texte, JVM) pour un inventaire COMPLET : On Hand = theorique de la ligne du document (par lot) ; document lu sans ligne pour cet article/lot = 0 (le pre-remplissage couvre tout le stock de l'emplacement) ; sinon stock du catalogue telecharge de l'emplacement, pour un article sans lot ; sinon inconnu. Total = parts des autres tablettes deja lues (compte_tablettes - part) + quantite saisie ici ; ecart = total - On Hand. Ligne en conflit : valeurs lues dans Odoo + signalement, inchange.
2. SaisieViewModel : stock catalogue des articles de la session (articles_odoo par id, si catalogue de l'emplacement) ; lecture silencieuse du document Odoo a l'ouverture d'un inventaire complet (une fois par session, sans message, sans effet hors ligne) pour avoir l'On Hand par lot des la creation.
3. Saisie : ligne 'En stock 45 · Ecart -5' (ou 'Compte 42 (vous 40)' si d'autres tablettes ont compte), recalculee a chaque quantite ; en-tete datant le stock (document ou catalogue). Inventaire partiel inchange.
4. Tests JVM, recette telephone.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Recette 01/12 sur l'emulateur MEmu (le telephone etait utilise par l'utilisateur), odoo-api local, MAGASIN CENTRAL PF :
- le doc 4800 (inventaire complet ouvert a 07:14 depuis le compte TEDAH Marius, sans envoi) a ete annule sur decision de l'utilisateur ('c'est un test') ; doc 4801 cree pour la recette, puis annule (jamais valide).
- a la creation, lecture silencieuse du document : 'Reste 219', en-tete 'Stock Odoo lu le ...' sans aucun envoi.
- 11716 : 'En stock 45 · Ecart -44' a 1 ; frappe '4' -> 'Ecart -41', '40' -> 'Ecart -5' pendant la frappe, sans ecriture (en-tete toujours '1 unite') ; ecrit a la sortie du champ (40 unites) ; apres Envoyer, memes valeurs.
- 00001 lot 057 : 'En stock 1123 · Ecart -1122' (On Hand du lot, lu dans le document).
- hors ligne (adb reverse retire, app relancee) : frappe 1120 -> 'En stock 1123 · Ecart -3'.
- premiere tentative : l'ecart ne suivait pas la frappe (StepperQuantite n'ecrit qu'a la validation, voulu contre les rafales de douchette) -> ajout de onSaisie, valeur affichee transmise sans ecriture.
Tests : JVM tous verts (6 nouveaux dans LignesOdooTest) ; instrumentes 193/193 sur MEmu.

Code commite (a6d2bc2). AC #5 laisse ouvert : JVM fait, mais la recette a ete faite sur l'emulateur, pas sur le telephone (occupe par l'utilisateur). Tache gardee In Progress en attendant la recette telephone.

01/12 08:26 : l'utilisateur a compris que les valeurs n'apparaissaient qu'apres envoi. Son telephone avait encore la version 34.5 (connecte en WiFi, pas en adb). Nouvelle demo sur MEmu : doc 4804, 11716 tape 40 sans valider ni envoyer -> 'En stock 45 · Ecart -5', aucun PUT dans le log odoo-api. Doc 4804 annule. APK 34.6 envoye a l'utilisateur pour le telephone ; docs 4802/4803 non touches.

01/12 09:00, recette complementaire sur MEmu (l'utilisateur a demande de tester sur l'emulateur plutot que sur le telephone) : doc 4805 complet ; une 2e tablette simulee (PUT direct sur odoo-api, autre session_id) envoie 2 x 11716 ; apres Rafraichir, ajout de 11716 sur l'emulateur puis frappe de 40 sans envoi -> 'En stock 45 · Compte 42 (vous 40) · Ecart -3'. Article sans stock a l'emplacement (3001000004) -> 'En stock 0 · Ecart +1'. Doc 4805 annule.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Dans un inventaire Odoo complet, chaque ligne de Saisie affiche le stock (On Hand) et l'ecart avant tout envoi, recalcules pendant la frappe (StepperQuantite.onSaisie, sans ecrire la quantite avant validation). L'On Hand vient du document Odoo lu sans bruit a l'ouverture (par lot ; 0 si l'article n'y est pas), a defaut du catalogue de l'emplacement (sans lot), sinon 'Stock inconnu' ; les parts des autres tablettes deja lues entrent dans le total. Verifie : 6 tests JVM (LignesOdooTest), 193 tests instrumentes, recette MEmu (avant envoi, frappe, lot, hors ligne, 2e tablette simulee, article sans stock).
<!-- SECTION:FINAL_SUMMARY:END -->
