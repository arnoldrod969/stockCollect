# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

- **Magasiniers** (dépôts JD Cosmetics) : comptent le stock réel d'un dépôt en inventaire. Ils
  enchaînent des centaines de scans, souvent debout, une main occupée par l'article ou le
  scanner ; ils veulent un retour immédiat (bip, vibration, ligne mise en évidence) et corriger
  une quantité sans quitter le comptage.
- **Rayonnistes** : saisissent une pré-commande (`COMMANDE`) pour un client en rayon, avec le
  prix rayon figé ; la caissière la retrouve ensuite dans Nirgescom.
- **Responsable / IT** : règle la tablette (adresse de l'API, clé, dépôt, identifiant de
  tablette), importe le catalogue, suit l'envoi des sessions.

## Product Purpose

Collecter des quantités (inventaire) ou des commandes client (pré-commande) par scan de
code-barres, hors ligne, puis les transmettre à Nirgescom par le WiFi du dépôt (ou en CSV en
repli). Réussir, c'est : aucune ligne perdue, aucune session étiquetée sous le mauvais dépôt,
un comptage rapide, et un envoi qui aboutit sans aller-retour entre écrans.

## Positioning

Outil métier interne, conçu autour des règles de Nirgescom (UUID de session, `num_document`
figé, un code-barres = un article, envoi idempotent) et d'un usage sans réseau garanti.

## Operating Context

- Tablettes (8-10 pouces) et téléphones Android 8+ (minSdk 26), en entrepôt et en rayon.
- Scan par caméra (ML Kit) **et** par scanners matériels en mode clavier (douchettes, terminaux
  à gâchette) : le code arrive comme une frappe terminée par Entrée.
- Réseau : WiFi du dépôt, API Nirgescom sur IP privée, souvent indisponible ; la collecte et
  l'export CSV ne doivent jamais en dépendre.
- Données : catalogue (~11 000 articles), codes-barres secondaires, cache des dépôts, copie
  hors ligne du stock du dépôt réglé, consultation en ligne du stock des autres dépôts.

## Capabilities and Constraints

- Types créables : `INVENTAIRE`, `COMMANDE` uniquement ; `ENTREE`/`SORTIE` restent lisibles.
- Session : `BROUILLON → CLOTUREE → EXPORTEE`, irréversible ; l'envoi Nirgescom est un statut
  séparé.
- Tout le texte est en français ; aucune traduction.
- Apparence entièrement personnalisable par l'utilisateur : thème système/clair/sombre,
  couleur source, logo. Défaut : bleu JD `#185FA5`.
- Stack : Kotlin, Jetpack Compose (Material 3), Hilt, Room ; pas de Kotlin 2.

## Brand Commitments

- Nom : StockCollect, pour JD Cosmetics. Couleur par défaut : bleu JD `#185FA5`.
- Mode sombre requis. Rien d'autre d'imposé ; personnalisation laissée à l'utilisateur.

## Evidence on Hand

- Fichiers réels (non suivis, ne jamais les publier) : `catalogue17022025.csv`,
  `art_codebarre.csv`, `produits.csv`. Toute maquette ou capture partagée utilise des données
  fictives.
- Aucun logo fourni dans le dépôt.

## Product Principles

1. Le comptage d'abord : un scan doit compter sans geste supplémentaire.
2. Rien ne se perd en silence : toute ligne ignorée, écartée ou refusée est montrée.
3. Hors ligne par défaut ; le réseau ajoute, il ne conditionne pas.
4. Une action irréversible se voit avant d'être faite, une action réversible s'annule.
5. Lisible à bout de bras, en lumière d'entrepôt, sur tablette comme sur téléphone.

## Accessibility & Inclusion

Cibles tactiles ≥ 48 dp, contraste AA en clair et en sombre (y compris couleurs de statut
personnalisées), texte agrandi par le système respecté, mouvement réduit respecté.
