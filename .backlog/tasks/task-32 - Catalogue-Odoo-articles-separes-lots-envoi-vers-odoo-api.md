---
id: TASK-32
title: 'Catalogue Odoo : articles separes, lots, envoi vers odoo-api'
status: Done
assignee:
  - '@claude'
created_date: '2026-11-16 03:39'
updated_date: '2026-11-16 04:25'
labels:
  - data
  - ui
  - sync
dependencies: []
ordinal: 33000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Permettre a StockCollect d'inventorier sur le catalogue Odoo servi par odoo-api (../odoo-api, GET /catalog), sans melanger ce catalogue avec celui de Nirgescom. Decision utilisateur (16/11) : les articles Odoo vivent dans leur propre table, separes des articles Nirgescom, car les deux systemes ont des articles proches mais aux designations differentes ; la correspondance viendra plus tard d'un champ Odoo portant le code Nirgescom (x_nirgescom_code). Dans Odoo, plus de 500 default_code sont portes par deux produits stockables : un article Odoo s'identifie par id_produit_odoo, jamais par son code. 269 produits sont suivis par lot : odoo-api refuse une ligne sans lot pour eux. odoo-api accepte dans chaque ligne id_produit_odoo et lot, facultatifs ; nirgescom-api ignore les champs inconnus du corps.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Les articles Odoo (GET /catalog d'odoo-api) sont stockes dans une table distincte des articles Nirgescom, avec leurs lots en stock ; un import Odoo ne modifie jamais articles, art_codebarre ni stock
- [x] #2 Deux articles Odoo de meme code mais d'id differents coexistent et sont proposes tous les deux a la recherche ; le magasinier choisit sur le nom
- [x] #3 Une session est rattachee au catalogue du serveur connecte (Nirgescom ou Odoo), fige a la creation ; ses lignes ne viennent que de ce catalogue
- [x] #4 Recherche par code : correspondances exactes en tete, affichage « [code] nom » pour les articles Odoo
- [x] #5 Un article Odoo suivi par lot demande le lot (lots en stock proposes, saisie libre possible) ; une ligne est unique par (session, article, lot)
- [x] #6 L'envoi d'une session Odoo porte id_produit_odoo et lot ; le corps d'une session Nirgescom est inchange octet pour octet
- [x] #7 Migration v4 -> v5 testee (MigrationTest) avec des sessions non envoyees conservees intactes
- [x] #8 Recette reelle : session Odoo comptee sur l'appareil et envoyee a odoo-api, document d'inventaire Odoo verifie
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Donnees v5 : table articles_odoo (PK id_produit_odoo, code non unique, code-barres, nom, unite, suivi_lot, prix) + lots_odoo (lots en stock) ; sessions.catalogue (NIRGESCOM par defaut, fige a la creation) ; lignes_collecte reconstruite sans la FK vers articles (jamais sollicitee : aucun article n'est supprime), + id_produit_odoo et lot. MIGRATION_4_5, schema 5 exporte, cas MigrationTest avec sessions non envoyees.
2. Systeme du serveur : GET /health d'odoo-api porte la cle « odoo » -> ResultatSante.Ok(systeme) ; memorise dans ParametresSync au test de connexion et a l'import du catalogue.
3. Import Odoo : GET /catalog decode id_produit_odoo, suivi_lot, lots, unite ; ImportOdooService remplace articles_odoo + lots_odoo en une transaction (ETag, reponse vide refusee) ; l'ecran Import choisit Nirgescom ou Odoo selon le serveur. Rien n'ecrit dans articles / art_codebarre / stock.
4. Saisie : type commun ArticleSaisie (cle unique : code Nirgescom ou odoo:id) ; scan et recherche dans le catalogue de la session ; recherche Odoo exacts -> prefixe -> contient, affichage [code] nom ; feuille de lot pour un article suivi (lots proposes, saisie libre, quantite) ; une ligne par (session, article, lot) ; lot affiche sur la ligne ; pas d'info de stock Nirgescom sur une session Odoo.
5. Nouvelle session : catalogue = systeme du serveur ; pre-commande indisponible sur Odoo (odoo-api la refuse).
6. Envoi : CorpsEnvoi ajoute id_produit_odoo / lot seulement s'ils existent ; SyncService verifie via /health que le serveur est celui du catalogue de la session ; export CSV prend le code-barres d'une ligne Odoo dans articles_odoo.
7. Tests JVM + instrumentes, CLAUDE.md, recette sur le telephone contre odoo-api (Odoo local, WH/MAGASIN CENTRAL PF).
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
odoo-api : code_produit devient facultatif quand id_produit_odoo est envoye (produits Odoo sans default_code) ; 64 tests OK.

Tests : JVM 382 OK (dont CatalogueOdooTest JVM : preparer, systemeDepuisSante, cle, libelle, corps id/lot, validation sans code). Instrumentes sur le telephone SM-A075F (Android 17) : MigrationTest 8/8 (dont 4->5 et 1->5), CatalogueOdooTest 5/5. Les 60 tests UI Compose echouent sur ce telephone avant tout code de l'app : Espresso appelle InputManager.getInstance, absent d'Android 17 (environnement, pas une regression) ; a rejouer sur l'emulateur.

Recette 16/11 sur le telephone contre odoo-api local (adb reverse 8000) : test de connexion -> Odoo 16.0 ; import 6325 articles + 215 lots ; inventaire WH/MAGASIN CENTRAL PF : [00005] CARTON SAVON x2 et [00005] Renumeration de base x1 (deux lignes), [01189] GEL DOUCHE lot 001 x3 (feuille de lot), [000012] trouve par code-barres x1 ; envoi 201 ; document Odoo 4782 en cours, 4 lignes justes (bons product_id, lot 001), garde pour verification. Pre-commande bloquee avec le message. Libelles Envoyee a Odoo / Envoyer a Odoo, accueil 6 325 articles.

Restes : le scan douchette n'a pas pu etre simule par adb (couvert par CatalogueOdooTest.scan_*) ; avertissement Android 16 Ko sur les .so ML Kit (libbarhopper_v3, libimage_processing_util_jni) a traiter a part ; titres Reglages encore « Connexion a Nirgescom ».
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Catalogue Odoo separe (articles_odoo + lots_odoo, base v5), session rattachee au catalogue du serveur, saisie par id Odoo avec lot, envoi id_produit_odoo/lot vers odoo-api, corps Nirgescom inchange. Verifie par 382 tests JVM, MigrationTest et CatalogueOdooTest sur le telephone, et une recette reelle : document Odoo 4782 cree avec 4 lignes justes.
<!-- SECTION:FINAL_SUMMARY:END -->
