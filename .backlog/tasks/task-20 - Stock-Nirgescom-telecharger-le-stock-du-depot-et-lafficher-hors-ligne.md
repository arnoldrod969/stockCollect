---
id: TASK-20
title: 'Stock Nirgescom : telecharger le stock du depot et l''afficher hors ligne'
status: In Progress
assignee:
  - '@claude'
created_date: '2026-09-25 14:21'
updated_date: '2026-09-25 15:06'
labels:
  - feature
  - sync
dependencies: []
ordinal: 21000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
SPEC Nirgescom section 9 : GET /stock renvoie le stock reel par article et depot (vue consultation_stock), avec ETag et arrete_le (date de lecture). Choix de conception de la SPEC : telechargement puis consultation hors ligne, le WiFi ne portant pas dans toutes les allees. Quantites negatives affichees telles quelles.
Decisions utilisateur (25/09) : la tablette telecharge le stock de SON depot seulement (GET /stock?magasin=<code du depot regle>) ; le stock s'affiche a trois endroits : au scan et a la recherche d'article, sur un ecran Stock dedie accessible depuis l'accueil, et a cote de chaque ligne de la session en cours.
Toute evolution du schema Room suit la procedure de CLAUDE.md (migration, schema JSON commite, MigrationTest). Le code produit de la vue est a rapprocher de articles.code_produit sans supposer la casse (consultation_stock ecrit arcode en minuscules cote SQL ; valeurs a verifier).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [ ] #1 L'utilisateur peut mettre a jour le stock du depot regle depuis l'app ; un 304 est un succes sans reecriture ; l'ETag n'est enregistre qu'apres ecriture et n'est rejoue que si la copie locale n'est pas vide
- [x] #2 La copie locale garde la date arrete_le et chaque affichage du stock en indique l'age
- [x] #3 Le resultat de scan et la recherche d'article affichent le stock Nirgescom de l'article, ou indiquent qu'il est inconnu
- [x] #4 Un ecran Stock, accessible depuis l'accueil, liste les articles avec leur stock et se filtre par nom ou code
- [x] #5 Chaque ligne de la saisie en cours affiche le stock Nirgescom de l'article a cote de la quantite comptee
- [x] #6 Sans reseau ni stock telecharge, collecte, scan et export fonctionnent comme avant
- [x] #7 Codes HTTP traites comme les autres routes (ReponsesNirgescom), migration Room testee, tests JVM du decodage et des decisions
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
Socle fait (7b91875) : table stock (code_produit, quantite), StockDao.
1. NirgescomClient.recupererStock(magasin, etag) : GET /stock?magasin=, decodage en flux, ETag, arrete_le ; codes HTTP via ReponsesNirgescom.
2. Decisions pures (JVM) + StockNirgescomService : remplacement en bloc, ETag et arrete_le dans ParametresSync apres ecriture seulement.
3. Ecran Stock depuis l'accueil : bouton de mise a jour, age de la copie, liste filtrable par nom ou code.
4. Stock affiche au resultat de scan et dans la recherche d'article.
5. Stock a cote de chaque ligne de la saisie : fait a l'integration (fichiers partages avec TASK-19).
6. Tests JVM + instrumentes.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Implementation (agent, worktree) - pas encore integree, rien de commite.
- Client : NirgescomClient.recupererStock(magasinCode, etag) -> GET /api/stock?magasin=<code encode URL> (seul parametre, ReponsesNirgescom.cheminStock), X-Api-Key, If-None-Match, delai de lecture du catalogue (60 s), decodage en flux dans data/remote/DecodageStock.kt (articles[].code_produit / quantite, code_magasin ignore, arrete_le). Codes HTTP via ReponsesNirgescom.referentiel (304 = Inchange).
- Decisions pures : domain/service/StockNirgescom.kt (JVM : StockNirgescomTest). Service : StockNirgescomService (remplacerTout ; etagStock efface avant ecriture, puis etagStock / stockArreteLe / stockMagasinCode ecrits apres ecriture reussie ; ETag rejoue seulement si table non vide ET copie du depot regle).
- Reponse vide (200 sans ligne, cause SPEC 9 : depot inconnu du serveur) : rien n'est efface, ni ETag retenu ; message a l'operateur disant que la copie existante (date) est conservee. Lignes toutes incompletes : idem. Ligne sans code ou quantite null : ignoree et comptee, l'article reste 'inconnu' (jamais 0).
- 304 : aucune reecriture ; stockVerifieLe = heure tablette ; l'age affiche = max(arrete_le, verifieLe).
- Changement de depot : la copie retient son depot (stockMagasinCode). Depot regle different -> copie masquee (stock inconnu partout, ecran Stock l'explique), ETag non rejoue, remplacee au prochain telechargement ; pas effacee a la lecture.
- UI : ecran Stock (ui/stock, destination stockFragment + dummy, ligne Stock Nirgescom a l'accueil avec l'age), resultat de scan (tv_stock_nirgescom) et recherche du scan (ArticleRechercheAdapter : nouveau parametre libelleStock optionnel, SaisieFragment inchange).
- Reste a l'integration : AC5 (stock a cote de chaque ligne de saisie, LignesCollecteAdapter) et eventuellement la recherche de SaisieFragment (passer libelleStock).
- Tests : JVM StockNirgescomTest + ReponsesNirgescomTest (/stock) verts ; instrumentes DecodageStockTest et StockNirgescomServiceTest compiles, NON executes (pas d'emulateur).

Stock a cote de chaque ligne de saisie fait a l'integration (403d194) : SaisieViewModel.stockLignes, charge utile LignesCollecteAdapter.afficherStock (pas de rebind du champ quantite) ; recherche de la saisie aussi. Revue : course corrigee (resultat perime non publie).
Emulateur : accueil 'Arrete le 25/09 14:20' ; ecran Stock 12 / inconnu / -3, filtre 'savon' ; mise a jour contre une URL injoignable = message clair, copie conservee ; scan manuel 9501101370104 -> 'Stock Nirgescom : -3 (au 25/09 14:20)' ; recherche et lignes de saisie avec stock ou 'Stock inconnu'.
AC1 laisse ouvert : 200, 304 et ETag prouves par StockNirgescomServiceTest sur reponses simulees, pas encore contre l'API reelle. Verification 25/09 : testDebugUnitTest, lintDebug, assembleRelease OK ; connectedDebugAndroidTest 98/98 sur emulateur.
<!-- SECTION:NOTES:END -->
