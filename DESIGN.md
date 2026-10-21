---
name: StockCollect
description: Outil de comptage et de pré-commande JD Cosmetics, Material 3 joué droit sous un bandeau de marque plein.
colors:
  bandeau-bleu-jd: "#1960A6"
  sur-bandeau: "#FFFFFF"
  conteneur-bleu-jd: "#D4E3FF"
  sur-conteneur-bleu-jd: "#001C39"
  bandeau-sombre: "#004883"
  sur-bandeau-sombre: "#D4E3FF"
  conteneur-secondaire: "#D4E3FF"
  surface-papier: "#F8F9FF"
  surface-conteneur-bas: "#F2F3FA"
  surface-conteneur-haut: "#E7E8EE"
  surface-conteneur-plus-haut: "#E1E2E9"
  encre: "#191C20"
  encre-secondaire: "#424751"
  contour: "#727782"
  contour-discret: "#C2C6D2"
  surface-sombre: "#111318"
  encre-sombre: "#E1E2E9"
  erreur: "#BA1A1A"
  conteneur-erreur: "#FFDAD6"
  statut-brouillon-ambre: "#FFDDB2"
  sur-statut-brouillon-ambre: "#533500"
  statut-cloturee-bleu: "#D5E3FF"
  sur-statut-cloturee-bleu: "#043C71"
  statut-exportee-ardoise: "#D6E5EE"
  sur-statut-exportee-ardoise: "#303D44"
  statut-abandonnee-gris: "#ECE0DA"
  sur-statut-abandonnee-gris: "#413A36"
  statut-envoyee-vert: "#B8F1AD"
  sur-statut-envoyee-vert: "#114514"
  statut-echec-rouge: "#FFDAD6"
  sur-statut-echec-rouge: "#771411"
typography:
  chiffre-cle:
    fontFamily: "Roboto, sans-serif"
    fontSize: "36sp"
    fontWeight: 600
    lineHeight: "44sp"
    fontFeature: "tnum"
  headline:
    fontFamily: "Roboto, sans-serif"
    fontSize: "24sp"
    fontWeight: 600
    lineHeight: "32sp"
  title:
    fontFamily: "Roboto, sans-serif"
    fontSize: "22sp"
    fontWeight: 600
    lineHeight: "28sp"
  title-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "18sp"
    fontWeight: 500
    lineHeight: "24sp"
    letterSpacing: "0.1sp"
  title-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "16sp"
    fontWeight: 500
    lineHeight: "22sp"
    letterSpacing: "0.1sp"
  body:
    fontFamily: "Roboto, sans-serif"
    fontSize: "17sp"
    fontWeight: 400
    lineHeight: "24sp"
    letterSpacing: "0.2sp"
  body-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "15sp"
    fontWeight: 400
    lineHeight: "21sp"
    letterSpacing: "0.2sp"
  body-small:
    fontFamily: "Roboto, sans-serif"
    fontSize: "13sp"
    fontWeight: 400
    lineHeight: "18sp"
    letterSpacing: "0.3sp"
  label:
    fontFamily: "Roboto, sans-serif"
    fontSize: "15sp"
    fontWeight: 500
    lineHeight: "20sp"
    letterSpacing: "0.1sp"
  label-medium:
    fontFamily: "Roboto, sans-serif"
    fontSize: "13sp"
    fontWeight: 500
    lineHeight: "18sp"
    letterSpacing: "0.4sp"
rounded:
  extra-small: "4dp"
  small: "8dp"
  medium: "12dp"
  large: "16dp"
  extra-large: "24dp"
  full: "9999dp"
spacing:
  xs: "4dp"
  sm: "8dp"
  md: "12dp"
  lg: "16dp"
  xl: "24dp"
components:
  bandeau-entete:
    backgroundColor: "{colors.bandeau-bleu-jd}"
    textColor: "{colors.sur-bandeau}"
    typography: "{typography.title}"
    padding: "0 4dp 20dp 16dp"
    height: "64dp"
  bandeau-entete-sombre:
    backgroundColor: "{colors.bandeau-sombre}"
    textColor: "{colors.sur-bandeau-sombre}"
  button-primary:
    backgroundColor: "{colors.bandeau-bleu-jd}"
    textColor: "{colors.sur-bandeau}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    height: "48dp"
  button-tonal:
    backgroundColor: "{colors.conteneur-secondaire}"
    textColor: "{colors.sur-conteneur-bleu-jd}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    height: "48dp"
  button-outlined:
    backgroundColor: "transparent"
    textColor: "{colors.bandeau-bleu-jd}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    height: "48dp"
  button-text:
    backgroundColor: "transparent"
    textColor: "{colors.bandeau-bleu-jd}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
  pastille-brouillon:
    backgroundColor: "{colors.statut-brouillon-ambre}"
    textColor: "{colors.sur-statut-brouillon-ambre}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.small}"
    padding: "4dp 10dp"
  pastille-cloturee:
    backgroundColor: "{colors.statut-cloturee-bleu}"
    textColor: "{colors.sur-statut-cloturee-bleu}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.small}"
    padding: "4dp 10dp"
  pastille-exportee:
    backgroundColor: "{colors.statut-exportee-ardoise}"
    textColor: "{colors.sur-statut-exportee-ardoise}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.small}"
    padding: "4dp 10dp"
  pastille-abandonnee:
    backgroundColor: "{colors.statut-abandonnee-gris}"
    textColor: "{colors.sur-statut-abandonnee-gris}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.small}"
    padding: "4dp 10dp"
  pastille-envoyee:
    backgroundColor: "{colors.statut-envoyee-vert}"
    textColor: "{colors.sur-statut-envoyee-vert}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.small}"
    padding: "4dp 10dp"
  pastille-echec:
    backgroundColor: "{colors.statut-echec-rouge}"
    textColor: "{colors.sur-statut-echec-rouge}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.small}"
    padding: "4dp 10dp"
  pastille-neutre:
    backgroundColor: "{colors.surface-conteneur-plus-haut}"
    textColor: "{colors.encre}"
    typography: "{typography.label-medium}"
    rounded: "{rounded.small}"
    padding: "4dp 10dp"
  ligne-saisie:
    backgroundColor: "{colors.surface-papier}"
    textColor: "{colors.encre}"
    typography: "{typography.body}"
    padding: "8dp 16dp"
    height: "72dp"
  ligne-saisie-scannee:
    backgroundColor: "{colors.conteneur-bleu-jd}"
    textColor: "{colors.sur-conteneur-bleu-jd}"
  stepper-bouton:
    backgroundColor: "{colors.conteneur-secondaire}"
    textColor: "{colors.sur-conteneur-bleu-jd}"
    rounded: "{rounded.full}"
    size: "48dp"
  champ-recherche:
    backgroundColor: "{colors.surface-conteneur-haut}"
    textColor: "{colors.encre}"
    typography: "{typography.body}"
    rounded: "{rounded.full}"
  carte-action:
    backgroundColor: "{colors.conteneur-bleu-jd}"
    textColor: "{colors.sur-conteneur-bleu-jd}"
    rounded: "{rounded.medium}"
    padding: "16dp"
  carte-recapitulatif:
    backgroundColor: "{colors.surface-conteneur-bas}"
    textColor: "{colors.encre}"
    rounded: "{rounded.medium}"
    padding: "16dp"
---

# Design System: StockCollect

<!-- Relevé après la construction (branche feat/v3-compose, TASK-25), à partir du code livré sous
app/src/main/java/com/jdcosmetics/stockcollect/ui/ et des captures de .impeccable/review/.
Les valeurs hexadécimales sont celles du préréglage par défaut « Bleu JD » (#185FA5), calculées
par SchemaCouleurs avec Material Color Utilities 1.12 : elles changent avec la couleur source
choisie par l'utilisateur, sauf la palette des statuts, fixe. -->

<!-- Points ouverts, non canonisés : la colonne de libellés du Détail est fixée à 164 dp
(LARGEUR_LIBELLE) et peut tronquer aux grandes tailles de police système ; l'aperçu caméra n'a pas
pu être vérifié sur émulateur (fond noir) ; la capture review/*-fin-session.png précède le correctif
du tampon « Clôturée » (montré vert, le code le rend bleu) ; le rapport d'import réussi utilise
secondaryContainer quand les autres confirmations utilisent le vert « envoyée ». -->

## Overview

**Creative North Star: « Le registre de quai »**

StockCollect est Material 3 joué droit, au niveau des bonnes apps Android, avec **un seul geste identitaire** : le bandeau d'en-tête plein, dans la couleur de marque choisie par l'utilisateur, qui monte jusque sous la barre d'état et porte le titre, une ligne de contexte (dépôt, statut, client) et le chiffre clé de l'écran en grand. Tout le reste est du Material 3 sans surcharge : surfaces tonales générées depuis la couleur source, Roboto, cartes et listes sobres, boutons à forme pleine arrondie.

La densité vise la lecture à bout de bras, debout, en lumière d'entrepôt, souvent une main occupée : échelle typographique un cran au-dessus de Material pour le corps et les libellés, cibles de 48 dp partout, chiffres tabulaires pour toute quantité ou tout prix. Le comptage domine : une ligne scannée remonte, se teinte et dit « +1 » au même instant que le bip et la vibration.

La couleur sert à dire un état, jamais à décorer. Les statuts ont une palette fixe, indépendante de la couleur de marque, pour qu'un brouillon reste ambre et un échec rouge sur toutes les tablettes. Le direction contract refuse l'écran gris à accent unique et le tableau de bord de tuiles ; le build les évite.

**Key Characteristics:**
- Un bandeau plein `primary` (clair) / `primaryContainer` (sombre), seule surface saturée de grande taille.
- Schéma de couleurs entièrement généré depuis une couleur source (défaut Bleu JD `#185FA5`), clair et sombre.
- Palette de statuts fixe, une teinte par sens, toujours accompagnée d'un libellé.
- Au plus un bouton plein par écran, pour l'acte suivant.
- Chiffres tabulaires, formatage français à l'écran, formatage CSV séparé.
- Mouvement en ressorts critiquement amortis, respect de « Supprimer les animations ».

## Colors

Un bleu de marque profond porté par le bandeau, des neutres légèrement teintés de cette même teinte, et une palette de statuts fixe qui ne dépend pas du choix de l'utilisateur.

### Primary
- **Bleu JD de bandeau** (`bandeau-bleu-jd`) : `primary` clair, ton 40 de la palette à la chroma de la source. Fond du bandeau d'en-tête et de la barre d'état, bouton plein unique, titres de section des formulaires (`TitreSection`, `titleSmall`), badge « +1 », curseur et anneau de focus du stepper.
- **Bleu JD de bandeau, sombre** (`bandeau-sombre`) : `primaryContainer` sombre. En sombre, le bandeau prend le conteneur, pas `primary` (ton 80) qui éblouirait étalé sur tout le haut de l'écran dans un entrepôt peu éclairé.
- **Ciel de conteneur** (`conteneur-bleu-jd`) : `primaryContainer` clair. Ce qui attend une action : carte « session en cours » de l'Accueil, carte Nirgescom de la Fin de session, ligne de Saisie qui vient d'être scannée, ligne « Mon dépôt » de la consultation en ligne.

### Secondary
- **Ciel secondaire** (`conteneur-secondaire`) : `secondaryContainer`. Boutons tonals, boutons « − » / « + » du stepper, carte de type choisie à la Nouvelle session (avec contour `primary` 2 dp), ligne sélectionnée du volet liste des Sessions.

### Neutral
- **Papier bleuté** (`surface-papier`) : `surface`, le fond de tous les écrans et des lignes de liste.
- **Conteneur bas** (`surface-conteneur-bas`) : cartes de récapitulatif et de repli (Fin de session, Nouvelle session).
- **Conteneur haut** (`surface-conteneur-haut`) : champ de recherche.
- **Conteneur le plus haut** (`surface-conteneur-plus-haut`) : pastille neutre (« Pas encore envoyée »), fond de l'aperçu caméra.
- **Encre** (`encre`) et **encre secondaire** (`encre-secondaire`) : texte courant ; lignes secondaires (code, stock, prix).
- **Contours** (`contour`, `contour-discret`) : boutons et cartes outlined, séparateurs `HorizontalDivider`.
- **Sombre** (`surface-sombre`, `encre-sombre`) : fond et texte du thème sombre, requis par la marque.

### Statuts (palette fixe)
Teintes HCT fixes (`SchemaCouleurs.paletteStatut`), tons 90/25 en clair et 30/90 en sombre, contraste ≥ 4,5:1 vérifié par `SchemaCouleursTest` :
- **Ambre brouillon** (`statut-brouillon-ambre`, teinte 75) : session Brouillon, et les encadrés de prudence (clôture irréversible, copie de stock masquée).
- **Bleu clôturée** (`statut-cloturee-bleu`, teinte 260) : session Clôturée, y compris le tampon « Clôturée » de la Fin de session.
- **Ardoise exportée** (`statut-exportee-ardoise`, teinte 230, chroma 12) : session Exportée en CSV, un repli discret, pas une arrivée.
- **Gris abandonnée** (`statut-abandonnee-gris`, teinte 60, chroma 4) : brouillon Abandonné, gardé pour trace, sans action possible. Neutre à peine chaud : ni l'ambre du brouillon, ni l'ardoise de l'export.
- **Vert envoyée** (`statut-envoyee-vert`, teinte 145) : « Envoyée à Nirgescom », le seul état vert ; aussi les confirmations de réussite (connexion réglée, scanner prêt).
- **Rouge échec** (`statut-echec-rouge`, teinte 25) : « Envoi échoué », toujours suivi d'une ligne de message rouge (`colorScheme.error`).
- Neutre : « Pas encore envoyée », sur `surface-conteneur-plus-haut`.

### Named Rules
**The One Meaning, One Tint Rule.** Chaque statut a sa teinte, et une teinte n'a qu'un sens : le vert ne signifie qu'« arrivé dans Nirgescom » (ou une réussite), le rouge que l'erreur, l'ambre que « en cours / attention ». Jamais une teinte de statut en décoration.

**The No Tertiary Rule.** `tertiary` et `tertiaryContainer` ne sont utilisés nulle part : générés à +60° de la source, ils virent au rose depuis le bleu JD et n'ont aucun sens dans l'app.

**The Generated Scheme Rule.** Aucun écran ne code une couleur en dur : tout rôle vient de `MaterialTheme.colorScheme` (généré par `SchemaCouleurs` depuis la couleur source) ou de `StockCollectTheme.couleursStatut`. Seul `SchemaCouleurs.kt` touche aux utilitaires `@RestrictTo` de Material.

## Typography

**Display Font:** police sans-serif du système (Roboto sur les tablettes du dépôt)
**Body Font:** la même
**Label/Mono Font:** la même, avec chiffres tabulaires (`fontFeatureSettings = "tnum"`) pour les nombres

**Character:** une seule famille, aucun fichier embarqué ; la hiérarchie vient de la taille et de la graisse (SemiBold pour titres et chiffres, Medium pour libellés). L'échelle suit Material 3, un cran plus grande pour le corps et les libellés.

### Hierarchy
- **Chiffre clé** (SemiBold, 36/44 sp, `displaySmall` + `tnum`) : le chiffre du bandeau (« 8 articles », « 2 sessions à envoyer ») ; son unité en `titleMedium` à 86 % d'opacité, alignée sur la ligne de base. Aussi la quantité du stepper « Grande » (feuille de pré-commande).
- **Headline** (SemiBold, 24-32 sp) : titres de dialogue et d'états vides.
- **Title** (SemiBold, 22/28 sp) : titre du bandeau ; quantité dans le stepper de ligne (`titleLarge` + `tnum`).
- **Title medium / small** (Medium, 18/24 et 16/22 sp) : titres de cartes ; `titleSmall` en `primary` pour les titres de section des formulaires de réglage.
- **Body** (Regular, 17/24 sp) : nom d'article en Medium dans les lignes ; `bodyMedium` 15/21 pour la ligne de contexte du bandeau ; `bodySmall` 13/18 + `tnum` pour « code · Stock N » et les prix.
- **Label** (Medium, 15/20 sp) : boutons ; `labelMedium` 13/18 pour les pastilles.

### Named Rules
**The Tabular Figures Rule.** Toute quantité, tout prix, tout compteur affiché porte `tnum`, pour que les colonnes ne dansent pas pendant le comptage.

**The Two Formatters Rule.** L'écran formate en français (`FormatUtils.formatQuantiteAffichage` : « 15 », « 1,25 » ; `formatPrix` : « 1 500 FCFA ») ; le CSV et l'API gardent `formatQuantite` (« 12.0 », « 1.25 »). Les deux ne se mélangent jamais.

## Layout

Deux classes de largeur, coupées à 600 dp (`LARGEUR_RAIL_DP`) :
- **Téléphone** (< 600 dp) : `NavigationBar` en bas (Accueil, Sessions, Stock, Réglages), seulement sur ces quatre destinations ; un écran à une colonne.
- **Tablette** (≥ 600 dp) : `NavigationRail` à gauche ; la bande au-dessus du rail prend la couleur du bandeau (la barre d'état ne coupe jamais le bandeau). Deux volets : Sessions liste | détail, Saisie liste | caméra + recherche, Accueil en deux colonnes de cartes (contenu plafonné à 1040 dp).
- Formulaires et réglages centrés à 720 dp de large au plus (`LARGEUR_CONTENU`), colonne d'Accueil à 640 dp, états vides à 480 dp.

Rythme : marge d'écran de 16 dp, espacements 4 / 8 / 12 / 16 / 24 dp. Lignes de liste ≥ 72 dp en Saisie, rangées de bandeau ≥ 64 dp. Toutes les cibles tactiles ≥ 48 dp.

Le bandeau consomme les encarts du haut (edge-to-edge) ; chaque écran a son propre `Scaffold`, le chiffre clé se replie quand la liste défile (`rememberRepliBandeau`) et revient en haut de liste.

## Elevation & Depth

Système plat à couches tonales : la profondeur vient de la famille `surfaceContainer*` (bas pour les cartes de récapitulatif, haut pour le champ de recherche, le plus haut pour le neutre) et de `primaryContainer` pour ce qui attend une action. Aucune ombre décorative ; seuls les composants Material qui en portent par nature (feuilles modales, dialogues, Snackbar, la barre d'action de l'Import en `tonalElevation` 6 dp) en ont.

### Named Rules
**The Tonal Not Shadow Rule.** Pour détacher une carte, changer de conteneur tonal, jamais ajouter une ombre.

## Shapes

Arrondis Material modérés (`FormesStockCollect`) : 4 dp sur les tout petits éléments, 8 dp sur les pastilles, le badge « +1 » et le cadre du champ de quantité, 12 dp sur les cartes, 16 dp et 24 dp sur les feuilles et dialogues. Boutons, boutons-icônes du stepper et champ de recherche sont en forme pleine (pilule / cercle). Le logo vit sur une tuile arrondie à 22 %.

## Components

### Buttons
- **Shape :** pilule (`rounded.full`), hauteur ≥ 48 dp, 56 dp pour l'action de la feuille de pré-commande.
- **Plein (`Button`) :** l'acte suivant de l'écran, un seul : « Reprendre le comptage », « Envoyer à Nirgescom », « Clôturer », « Ajouter à la commande ».
- **Tonal (`FilledTonalButton`) :** secondaire ou répétition : « Tout envoyer », « Renvoyer ».
- **Outlined (`OutlinedButton`) :** l'alternative : « Exporter en CSV », « Nouvelle session ».
- **Text (`TextButton`) :** retour et actions de dialogue : « Retour à l'accueil », « Annuler ».

### Pastilles (chips de statut)
- **Style :** `Pastille`, conteneur tonal du statut, texte `surConteneur`, `labelMedium`, coins 8 dp, marges 4/10 dp, icône 16 dp facultative (tampon « Clôturée » avec coche).
- **Variantes :** `PastilleStatut` (Brouillon / Clôturée / Exportée / Abandonnée), `PastilleEnvoi` (Envoyée / Envoi échoué / Pas encore envoyée). Le libellé porte toujours l'information.
- **Filtres :** les puces de filtre des Sessions sont des `FilterChip` Material standard.

### Cards / Containers
- **Corner Style :** 12 dp.
- **Background :** `primaryContainer` pour la carte qui attend une action, `surfaceContainerLow` pour un récapitulatif ou un repli, `OutlinedCard` pour les listes courtes (À envoyer, stock local).
- **Encadrés de prudence :** fond ambre brouillon (clôture irréversible, copie de stock masquée) ; erreurs en `errorContainer` (`MessageErreur`).
- **Internal Padding :** 16 dp.

### Inputs / Fields
- **Recherche (`ChampRecherche`) :** champ plein en pilule, `surfaceContainerHigh`, icône loupe.
- **Formulaires :** `OutlinedTextField` Material.
- **Quantité (`StepperQuantite`) :** « − » / « + » en `FilledTonalIconButton` de 48 dp (56 dp en Grande), champ central `titleLarge` tabulaire, cadre 2 dp `primary` au focus. Ne perd jamais une valeur en cours de frappe ; une rafale de douchette tapée dans le champ est annulée en bloc.

### Navigation
- `NavigationBar` (téléphone) / `NavigationRail` (tablette), icônes Material, quatre destinations. Transitions : fade-through entre onglets (90 ms sortie, 210 ms entrée), axe partagé X en profondeur sur ressort, retour prédictif ; fondu court (120 ms) quand les animations sont supprimées.

### Bandeau d'en-tête (signature)
`BandeauEntete` : pleine largeur, `primary` / `onPrimary` en clair, `primaryContainer` / `onPrimaryContainer` en sombre, sous la barre d'état. Rangée ≥ 64 dp : retour (ou logo 40 dp sur l'Accueil), titre `titleLarge`, ligne de contexte `bodyMedium` à 86 % d'opacité (numéros longs abrégés « CMD-…-0001 », client et numéro sur deux lignes en pré-commande), actions en `IconButton` 48 dp. Dessous, un ou deux `ChiffreCle` (grand nombre + petite unité), repliables au défilement par un ressort.

### Ligne de saisie (signature)
`LigneSaisie` : nom (`bodyLarge` Medium, 2 lignes max), puis « code · Stock N » (`bodySmall` tabulaire), puis en pré-commande « prix l'unité · total ». À droite, stepper de ligne, à 16 dp du bord. La date du stock n'apparaît qu'une fois, au-dessus de la liste. Après un scan : la ligne remonte, prend `primaryContainer` (ressort), affiche un badge « +1 » `primary` pendant 1,2 s, ses boutons « − » / « + » passent en `surface` pour rester visibles ; bip et vibration dans la même image (`rememberRetourScan`) ; Snackbar « +1 / Annuler ». Retirer une ligne de brouillon : au dernier pas (quantité ≤ 1), le « − » devient une corbeille `errorContainer` « Retirer <produit> » ; appui long sur la ligne → menu « Retirer de la session » ; balayer. Les trois suivis de la Snackbar « Annuler », sans dialogue. Taper 0 garde la ligne à 0 (article compté absent).

### Logo
`LogoApp` : tuile blanche (couleur du texte du bandeau) arrondie à 22 %, marque teintée de la couleur du bandeau, suit tous les préréglages ; un logo importé se pose sur la même tuile. L'icône du lanceur garde le bleu JD fixe.

### Personnalisation (Apparence)
Mode Système / Clair / Sombre (`SegmentedButton`), couleur source parmi `PALETTE_PREDEFINIE` (Bleu JD `#185FA5`, Émeraude, Bordeaux, Améthyste, Cuivre, Ardoise) ou en hexadécimal, logo importé. Le schéma entier se régénère ; la palette des statuts ne bouge pas.

## Do's and Don'ts

### Do:
- **Do** poser chaque écran sous un `BandeauEntete` avec un titre, une ligne de contexte et, s'il existe, le chiffre clé de l'écran en `ChiffreCle`.
- **Do** lire les couleurs dans `MaterialTheme.colorScheme` et `StockCollectTheme.couleursStatut`, pour suivre la couleur source et le mode sombre.
- **Do** réserver le bouton plein à l'acte suivant de l'écran, un seul par écran ; tonal pour répéter, outlined pour l'alternative, text pour revenir.
- **Do** accompagner toute couleur de statut de son libellé.
- **Do** formater les nombres affichés avec `formatQuantiteAffichage` / `formatPrix` et `tnum`.
- **Do** animer avec `MouvementStockCollect.ressort()` et prévoir la coupe nette ou le fondu de 120 ms sous `LocalAnimationsReduites`.
- **Do** garder des cibles ≥ 48 dp et passer au rail et aux deux volets à partir de 600 dp.

### Don't:
- **Don't** utiliser `tertiary` / `tertiaryContainer` (rose depuis le bleu JD).
- **Don't** réutiliser une teinte de statut pour un autre sens : le vert n'est qu'« envoyée » ou réussite, le rouge que l'erreur.
- **Don't** mettre plus d'un bouton plein dans un écran.
- **Don't** ajouter une ombre pour détacher une surface ; changer de conteneur tonal.
- **Don't** afficher une quantité formatée pour le CSV (« 12.0 ») à l'écran, ni l'inverse.
- **Don't** introduire un emoji ou un glyphe Unicode comme icône : copier le tracé Material manquant dans `IconesStockCollect.kt`.
- **Don't** étaler `primary` sombre (ton 80) sur le bandeau en mode sombre.
