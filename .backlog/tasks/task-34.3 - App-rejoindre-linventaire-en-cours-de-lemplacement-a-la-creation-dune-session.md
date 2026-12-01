---
id: TASK-34.3
title: >-
  App : rejoindre l'inventaire en cours de l'emplacement a la creation d'une
  session
status: Done
assignee:
  - '@claude'
created_date: '2026-12-01 03:19'
updated_date: '2026-12-01 04:37'
labels:
  - odoo
  - ui
dependencies:
  - TASK-34.2
parent_task_id: TASK-34
ordinal: 42000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Nouvelle session en mode Odoo : l'app demande a odoo-api s'il existe un inventaire StockCollect en cours sur l'emplacement ; si oui elle propose de le rejoindre (mode, ouvert par, depuis quand) au lieu d'en creer un autre ; sinon elle propose partiel ou complet comme aujourd'hui. Plusieurs tablettes ou comptes comptent ainsi dans le meme document Odoo.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Avec un inventaire en cours sur l'emplacement, la seule option est de le rejoindre ; son mode est repris, non choisi
- [x] #2 Sans inventaire en cours, partiel ou complet se choisissent comme avant et l'inventaire est cree
- [x] #3 Sans reseau a la creation : comportement explique a l'utilisateur et decide avec lui (creation locale rattachee au premier envoi, ou refus)
- [x] #4 Recette a deux appareils (telephone + emulateur) sur le meme emplacement : les deux comptages arrivent dans un seul document Odoo
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Client : GET /api/inventaires?emplacement= (inventaire en cours ou null, autres_documents), echange HTTP commun avec POST/PUT/GET ; decision pure ReponsesInventaires.emplacement (200 sans inventaire ou clos = libre).
2. Pur OuvertureInventaire (JVM) : decision sur la reponse de POST /inventaires (rattacher ; rejoint un autre que celui accepte = ne rien creer et le montrer ; refus explique), mode = celui du document, description (ouvert par, quand, qui y compte), autres documents signales sans bloquer, messages de refus (sans reseau : pas de creation, decision utilisateur).
3. SyncService.consulterEmplacement / ouvrirInventaire ; SessionRepository.creerSession recoit l'inventaire et son etat : la session nait rattachee. Abandon : tant qu'aucune ligne n'est partie (plus de condition sur le rattachement).
4. Nouvelle session (mode Odoo) : lecture a chaque retour au premier plan ; en cours -> seule carte « Rejoindre l'inventaire … en cours » (mode repris) ; libre -> partiel/complet ; recherche -> attente ; impossible -> message + Reessayer, bouton desactive. Un brouillon rattache a un autre document que celui en cours est relu (ferme s'il l'est dans Odoo) avant reprise.
5. Tests JVM ; recette telephone + emulateur sur le meme emplacement : les deux comptages dans un seul document.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Decision utilisateur (01/12) : sans reseau, la creation d'une session Odoo est refusee (pas de creation locale rattachee plus tard).

Validation : 454 tests JVM verts (OuvertureInventaireTest, ReponsesInventairesTest.emplacement, InventairePartageTest, LogiqueSaisieTest) ; 189 tests instrumentes verts sur l'emulateur MEmu.
Attention tests instrumentes : ils lisent les vraies preferences de l'app debug. Un premier lancement sur un emulateur connecte a Odoo (recette) a donne 7 echecs et cree un document vide (4797, annule) ; relance apres desinstallation de l'app (faite par le lancement) : 189/189 et aucun appel serveur. Toujours lancer sur un emulateur sans connexion Odoo.
Recette deux appareils (telephone SM-A075F + emulateur MEmu, meme compte, emplacement WH/MAGASIN CENTRAL PF) contre l'Odoo local : emulateur -> place libre (32 documents IT signales), inventaire partiel cree a la creation (« aucun comptage ») ; telephone -> seule carte « Rejoindre l'inventaire partiel en cours » (ouvert par, quand, qui y compte) ; document 4795 = 5 pour 00104 (3 emulateur + 2 telephone, deux parts). Sans reseau (adb reverse retire, app relancee pour vider les connexions gardees) : carte « Impossible de demarrer un inventaire » + Reessayer, bouton desactive ; reseau retabli -> Reessayer -> carte Rejoindre ; « Rejoindre » avec un brouillon deja rattache au meme document -> reprise, pas de doublon. Document annule -> nouvelle session sur l'emulateur : le brouillon rattache a 4795 relu et ferme, nouvel inventaire 4796 cree. Documents de test 4795, 4796, 4797 annules ensuite (aucun valide). Brouillon complet vide du telephone abandonne avec l'accord de l'utilisateur.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Une session d'inventaire Odoo nait rattachee au document de son emplacement : Nouvelle session lit GET /api/inventaires?emplacement= a chaque retour au premier plan et, s'il y a un inventaire en cours, ne propose que de le rejoindre dans son mode (ouvert par, quand, qui y compte) ; sinon partiel ou complet comme avant, l'inventaire etant cree au demarrage (POST, 201 ou 409 = rejoindre). Sans reseau la creation est refusee avec explication et Reessayer (decision utilisateur). Un inventaire ouvert entre-temps par quelqu'un d'autre n'est jamais rejoint en silence ; un brouillon rattache a un document ferme dans Odoo est relu et ferme avant reprise ; les autres documents Odoo de l'emplacement sont signales sans bloquer. Verifie par 454 tests JVM, 189 tests instrumentes et une recette a deux appareils (telephone + emulateur) dont les comptages arrivent dans un seul document Odoo (3 + 2 = 5), hors ligne compris.
<!-- SECTION:FINAL_SUMMARY:END -->
