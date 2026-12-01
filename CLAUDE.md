# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Sync WiFi (V2)

Contrat avec l'API Nirgescom : **`../nirgescom-api/docs/SPEC.md`** — c'est la seule source qui fait
foi, dans le dépôt de l'API. Ne pas en recopier une version ici : la copie précédente
(`docs/SPEC-API.md`) avait divergé sur la table de staging, l'URL de base et la moitié des routes.

Sections qui concernent l'app : §4 (endpoints), §5 (cycle de vie d'une session), §8 (pré-commande),
§9 (consultation dépôts et stock).

**L'app n'est plus hors ligne** : `INTERNET` est déclarée, avec un `network_security_config` qui
autorise le trafic en clair — l'API n'a pas de TLS sur le LAN et son adresse est une IP privée
saisie à l'exécution, qu'Android ne sait pas exprimer autrement qu'en autorisant tout.

Huit routes sont branchées, toutes depuis `data/remote/NirgescomClient.kt` en `HttpURLConnection`
(pas d'OkHttp ni de Retrofit : le volume ne le justifie pas) : `GET /health` (test de connexion,
non authentifié), `GET /magasins` (liste des dépôts, avec `ETag` / `If-None-Match`),
`POST /documents` (envoi d'une session, via `domain/service/SyncService.kt`),
`GET /documents/{session_id}` (état côté Nirgescom), et `GET /catalog` / `GET /codes-barres`
(mise à jour du catalogue et des codes-barres secondaires depuis l'écran d'import, via
`domain/service/ImportNirgescomService.kt`, avec `ETag`), et `GET /stock?magasin=<code du dépôt
réglé>` (stock réel du dépôt, téléchargé puis consulté hors ligne, via
`domain/service/StockNirgescomService.kt`, avec `ETag`). `GET /stock` sert aussi à la
**consultation en ligne, sans rien garder** (TASK-23, `domain/service/StockEnLigneService.kt`,
décisions pures dans `StockEnLigne.kt`) : le stock de **n'importe quel** dépôt
(`?magasin=<code>`, la clé ne restreint pas `/stock`) ou un article dans tous les dépôts
(`?code_produit=<code>`), sans `ETag`, sans écrire ni dans Room ni dans les préférences ; elle
n'exige que l'adresse et la clé, pas de dépôt réglé. `/stock` reçoit `magasin` **ou**
`code_produit` (encodés par `ReponsesNirgescom.cheminStock` / `cheminStockArticle`), jamais les
deux, **jamais aucun** — sans filtre la route renverrait tout le stock de tous les dépôts
(~42 000 lignes). **`GET /recettes?du=&au=[&caisse=]`** (TASK-26, SPEC §4.7,
`domain/service/RecettesEnLigneService.kt`, décisions pures dans `RecettesEnLigne.kt`, écran
`ui/recettes/`) : recette de chaque caisse jour par jour, en ligne, rien gardé, sans `ETag`,
adresse et clé suffisent ; toute clé voit toutes les caisses. Toujours une période (7 jours par
défaut, 92 au plus, contrôlée avant l'appel) : sans `du`/`au` la route renverrait tout l'historique.
Le filtre par caisse se fait sur la tablette (la liste des caisses proposées vient de la période),
les totaux sont refaits sur les lignes affichées (les `totaux` du serveur sont ignorés), un montant
`null` vaut 0 et aucune ligne n'est écartée. Filtres (TASK-27, logique pure dans
`domain/service/FiltresRecettes.kt`) : sélecteur « ‹ 15 – 21 oct. › » dont les flèches décalent
d'une `UnitePeriode` (jours, semaine lundi–dimanche, mois civil) sans jamais produire de jour futur
(en avançant on s'arrête à aujourd'hui) ; son volet offre 9 raccourcis (dont « Cette année » et
« Année dernière ») et deux dates « Du » / « Au » (`validerDates`). **Aucune durée maximale imposée
par défaut** (TASK-28) : `DureeMaxRecettes` (sans limite, 1 / 3 / 6 mois, 1 an = 31 / 92 / 184 / 366
jours, au plus long de ce que le libellé couvre) se règle dans Réglages › Recettes
(`PreferencesRecettes`, clé `duree_max`). Une période plus longue est refusée avant toute requête
(`horsLimite`), et un raccourci qui la dépasse reste affiché mais désactivé, avec la limite en
sous-titre (`refusRaccourci`). La caisse se choisit dans une liste déroulante avec recherche par nom ou code
(sans accents ni casse) : « Toutes les caisses », 3 caisses récentes (`data/prefs/PreferencesRecettes`,
fichier `preferences_recettes`, confort propre à la tablette, liste vide s'il manque), puis les
caisses de la période par montant. Les libellés de caisse se trient en ordre naturel
(`RecettesEnLigne.ORDRE_NATUREL` : « 2 » avant « 10 »). Aucune caisse n'est rattachée à un dépôt :
la vue ne porte pas `siCode`, ne pas proposer de regroupement par magasin. Le reste du fonctionnement — collecte,
import CSV, export CSV — n'a besoin d'aucun réseau et doit le rester : les imports par fichier
restent à côté des mises à jour par l'API, jamais remplacés.

Points de contact avec le modèle actuel, à connaître avant de toucher aux sessions :

- `session_id` est un **UUID v4** côté API ; `SessionEntity.idSession` est un `Long` local. Les deux
  coexistent. L'UUID est posé **à la création de la session**, pas au premier envoi : l'API calcule
  `hash_ligne` à partir de lui et un renvoi après coupure doit produire exactement les mêmes hash.
  Les sessions d'avant la migration 1→2 en reçoivent un au premier envoi, via un `UPDATE` gardé par
  `WHERE uuid_session IS NULL` — une fois écrit, il ne bouge plus.
- Un `201` est **toujours** un succès, y compris quand `lignes_ignorees` vaut le total : c'est un
  renvoi après coupure, les doublons sont ignorés et non rejetés. En faire une erreur ferait
  réessayer indéfiniment une session pourtant arrivée.
- `magasin` doit valoir **exactement** le libellé porté par la clé d'API (comparaison stricte côté
  serveur, sinon `403`). **Dépôt et magasin sont une seule et même notion** : le magasin n'est plus
  saisi mais choisi dans la liste que `GET /magasins` fournit, mise en cache dans la table
  `magasins` (base v3). L'écran Nouvelle Session n'a plus de champ Dépôt ; la session hérite du
  magasin réglé et en garde un **instantané** dans `sessions.lieu`, comme `nom_produit_snap`.
  Relire le réglage à l'envoi étiquetterait silencieusement la collecte sous le mauvais dépôt si la
  tablette a été reconfigurée entre-temps ; l'instantané fait au contraire échouer l'envoi en `403`.
  Les sessions antérieures gardent leur ancien texte libre et restent lisibles.
- Les codes magasin sont les `siCode` Nirgescom — surtout numériques (`22020104`), pas tous
  (`220301A1`) — et les libellés du type `DEPOT SUPER MARCHE PREVA`. L'app les traite comme des
  textes opaques : ne rien supposer de leur longueur ni de leur alphabet.
- Ce que veut dire chaque code HTTP est décidé dans `data/remote/ReponsesNirgescom.kt`, fonctions
  pures testées en JVM (`ReponsesNirgescomTest`) ; `NirgescomClient` ne fait que les E/S et le
  décodage `org.json`, qui n'est qu'un bouchon dans les tests unitaires. **`500` n'est pas
  réessayable** : c'est une configuration serveur (clé sans `code_magasin` valide, vue absente,
  `GRANT` incomplet), le message renvoie vers l'IT et non vers le WiFi ; seul `503` (base
  injoignable) se réessaie. Le `403` « `session_id` appartenant déjà à un autre magasin » et le
  `403` « `num_document` … ne correspond pas a cette cle » se reconnaissent au texte de `detail`
  et se distinguent du `403` magasin (`ResultatEnvoi.SessionAutreMagasin` / `NumDocumentRefuse`).
- `POST /documents` refuse en `422` plutôt que de nettoyer (le hash changerait). `SyncService`
  rejoue ces contrôles **avant** l'envoi (`ValidationEnvoi`) pour nommer l'article fautif, sans
  jamais retoucher une valeur. Les routes `GET` répondent `422` à tout paramètre de requête
  inconnu : l'app n'envoie que `magasin` ou `code_produit` (un seul des deux) à `/stock`,
  `du`, `au` et éventuellement `caisse` à `/recettes` (`cheminRecettes`), rien ailleurs.
- **Limite connue du compteur de `num_document`** : il ne vit que dans la base locale (`SessionDao.plusGrandCompteurNumDocument`) et l'API n'a pas d'index unique sur `num_document`. Une base effacée en cours de journée (désinstallation, rétrogradation forcée) ou un même identifiant de tablette réglé sur deux appareils fait repartir la séquence à `0001` : deux pré-commandes du jour peuvent alors porter le même numéro, sans que rien ne le signale. Un identifiant de tablette par appareil, et pas de réinstallation en pleine journée de commandes.
- Un prix de pré-commande que l'API refuserait (plus de 2 décimales, au-delà de 999999.99) est arrêté **à l'ajout de l'article** (`SaisieViewModel.ajoutRefuse`), et `cloturer()` rejoue `ValidationEnvoi` pour une `COMMANDE` : une pré-commande non envoyable reste en brouillon, corrigeable, au lieu d'être bloquée après une clôture irréversible.
- Le contrat n'accepte que `INVENTAIRE` et `COMMANDE` (`ValidationEnvoi.TYPES_ENVOYABLES`), et
  les deux sont créables et envoyables. **Pré-commande (`COMMANDE`, TASK-19, SPEC §2.1 et §8)** :
  - `num_document` = `CMD-<magasinCode>-<identifiantTablette>-<yyyyMMdd>-<nnnn>`, en majuscules,
    chiffres latins (`Locale.US`), posé **à la création** par `SessionRepository.creerCommande` et
    figé ensuite, comme l'UUID. Le compteur est le plus grand du jour pour ce préfixe + 1
    (`SessionDao.plusGrandCompteurNumDocument`, sous un `Mutex`), donc remis à 1 chaque jour ; au
    delà de 9999, la création est refusée. Format et réglages sont des fonctions pures de
    `domain/service/NumeroDocument.kt` (motif exact de `validation/document.py` de l'API).
  - La création exige le nom du client (règles de `ValidationEnvoi.problemeNomClient` : non vide,
    ≤ 150, ni contrôle ni emoji), un dépôt réglé et un identifiant de tablette réglé, en
    `[A-Z0-9]` : l'API compare le préfixe à la clé (`403`). Un numéro faux étant figé, on refuse à
    la création plutôt qu'à l'envoi.
  - Une pré-commande en brouillon **ne se reprend pas en silence** quand on en démarre une autre
    (`SaisieUiState.BrouillonCommandeEnCours`) : elle appartient à son client.
  - `CorpsEnvoi` (pur, JVM-testé) construit le corps ; en `INVENTAIRE`, `num_document`,
    `nom_client` et `prix_vente` valent `null` exactement comme avant, le prix d'une ligne n'y est
    jamais lu. En `COMMANDE`, `ValidationEnvoi` rejoue avant envoi les `422` propres au type
    (client, format du numéro, prix absent, négatif, > 999999.99 ou à plus de 2 décimales).
- Le statut de synchro vit dans une colonne **séparée** de `statut` : une session peut être
  exportée en CSV *et* synchronisée, l'export restant un repli.
- Ne pas envoyer `hash_ligne` : l'API le calcule et fait foi.

## Project

StockCollect — Android app for JD Cosmetics warehouse staff. Import a product catalogue from CSV, scan barcodes to collect stock counts, export the result as CSV. Single Gradle module `:app`. Everything lives in a local Room database and the whole collection flow — import, scan, count, CSV export — works **with no network at all**; the WiFi sync to Nirgescom (see above) is an addition on top, never a prerequisite.

## Commands

```bash
./gradlew :app:assembleDebug        # build (debug appId is com.jdcosmetics.stockcollect.debug)
./gradlew installDebug              # install on a connected device
./gradlew :app:testDebugUnitTest    # JVM unit tests (app/src/test)
./gradlew :app:lintDebug            # stock AGP lint — no ktlint/detekt/spotless configured
./gradlew :app:assembleRelease      # R8 + shrinkResources, keep rules in app/proguard-rules.pro
./gradlew :app:connectedDebugAndroidTest   # instrumented tests (Room in memory, migrations)
```

Run a single test:

```bash
./gradlew :app:testDebugUnitTest --tests "*CsvParserTest*"
```

Instrumented tests need a device: use the emulator (`ANDROID_SERIAL=127.0.0.1:21503`), never a
physical phone — the run uninstalls the app and wipes its data. Anything that needs Room
(imports, repository, migrations) lives in `app/src/androidTest`; pure logic (parsing, HTTP
status mapping, formatting, validation) in `app/src/test`.

`app/proguard-rules.pro` is real content, not a placeholder: R8 removes what nothing references
statically (classes read by reflection: Room `_Impl`, Hilt entry points). A new class
instantiated by reflection needs a keep rule there — `assembleRelease` passing proves nothing,
only running the release build does. The release build is unsigned and shares the production
`applicationId`, which the emulator already holds (V1): to run it, add **temporarily, never
committed** `applicationIdSuffix = ".r8test"` + `signingConfig = signingConfigs.getByName("debug")`
to `release`, install, walk every tab, then `adb uninstall` it and revert the file.

## Stack

AGP 8.3.2, Kotlin 1.9.23, Gradle 8.4, compileSdk/targetSdk 34, minSdk 26, JVM target 17. Versions are centralised in `gradle/libs.versions.toml`.

- **kapt, not KSP** — both Room and Hilt use kapt. Don't introduce KSP for one and leave the other.
- **Compose UI only (TASK-25)** — no fragments, XML layouts, ViewBinding, Safe Args or adapters any more; `res/` holds only the launcher icon, the window theme (`Theme.StockCollect`, whose parent comes from the `material` dependency, kept for that), `app_name` and `res/xml/network_security_config.xml`. Compose compiler extension `1.5.11` (tied to Kotlin 1.9.23), BOM `2024.09.03` (the last line that builds with compileSdk 34: Compose 1.7.3, material3 1.3.0), `material-icons-core` only (no extended: copy a missing Material path into `ui/composants/IconesStockCollect.kt`, never an emoji or Unicode glyph). Theme in `ui/theme/` (`StockCollectTheme`, generated from `data/prefs/PreferencesApparence`). `ui/theme/SchemaCouleurs.kt` is the only file allowed to touch the `@RestrictTo` Material color utilities. Avoid `@ExperimentalMaterial3Api` in shared signatures: it propagates opt-in to every caller (hence `RepliBandeau` instead of `TopAppBarScrollBehavior`).
- **Never `return@Column` / `return@Box` (an early return out of an inline composable lambda).** With compiler 1.5.11 it unbalances Compose groups and crashes at first render (`IntStack.peek2`, index -2) — it shipped once in the empty Sessions list. Use `if / else` or extract a composable.

## Architecture

Single-Activity, **all Compose** (TASK-25): `ui/MainActivity.kt` is a `ComponentActivity` (`@AndroidEntryPoint`, `enableEdgeToEdge()`, `setContent { StockCollectTheme { AppStockCollect() } }`).

- **Routes** — `ui/navigation/Routes.kt` holds every route pattern and argument name as constants plus builder functions (`Routes.saisie(id)`, `Routes.article(codeBarre = …)`, percent-encoded). Never build a route string by hand. Top-level: `ACCUEIL`, `SESSIONS`, `STOCK`, `REGLAGES`; drill-down: `ARTICLE`, `RECETTES`, `NOUVELLE_SESSION` / `SAISIE` / `FIN_SESSION` (nested graph `GRAPHE_SESSION`), `DETAIL`, `IMPORT`, `CONNEXION`, `APPARENCE`. Helpers (`naviguerVersPrincipale`, `revenirAccueil`, `retourDepuis(entree)` against double pops, `entree.idSession`, `entreeGrapheSession`, `naviguerVersSessionsAEnvoyer()`) in `ui/navigation/ExtensionsNavigation.kt`. The Sessions tab opens pre-filtered on « À envoyer » through the `SavedStateHandle` key `Routes.CLE_SESSIONS_A_ENVOYER` (read then reset by `GrapheSessions`), so `SESSIONS` stays the plain bar route.
- **`AppStockCollect`** (`ui/navigation/AppStockCollect.kt`) is the Scaffold-free root: `NavHost` + `NavigationBar` under 600 dp / `NavigationRail` above, shown only on the four top-level destinations; fade-through between tabs, shared-axis X in depth (`TransitionsNavigation.kt`), predictive back; status-bar icons follow the header band's tint. It consumes the insets the bar/rail uses, so each screen's own `Scaffold` gets correct padding.
- **The `NavHost` calls exactly four graph builders, one file each, owned by one screen lot each** — a lot edits only its own graph file and screen files: `ui/accueil/GrapheAccueil.kt` (`grapheAccueil`: ACCUEIL, ARTICLE, RECETTES — screen in `ui/recettes/`, entry « Recettes des caisses » on Accueil only when address and key are set), `ui/session/GrapheSession.kt` (`grapheSession`: nested graph, `SaisieViewModel` shared through `hiltViewModel(entreeGrapheSession(nav, entree))` — replaces `activityViewModels()`), `ui/historique/GrapheSessions.kt` (`grapheSessions`: SESSIONS, DETAIL in `ui/detail/`), `ui/parametres/GrapheReglagesEtStock.kt` (`grapheReglagesEtStock`: STOCK in `ui/stock/`, REGLAGES, IMPORT in `ui/import_catalogue/`, CONNEXION, APPARENCE). One screen per file, `EcranXxx` (`EcranAccueil`, `EcranSaisie`…); pure presentation rules sit next to the screen in a JVM-tested file (`PresentationSessions`, `PresentationDetail`, `LogiqueSaisie`, `AffichageStock`, `RapportImport`, `ResumeAccueil`, `ValidationConnexion`, `RecettesEnLigne`, `FiltresRecettes`).
- **Shared components** in `ui/composants/` (with light + dark `@ApercusClairSombre` previews): `BandeauEntete` (the one identity gesture: full-bleed `primary` header band under the status bar — `primaryContainer` in dark — with title, context line (`sousTitreLignes` to keep it on one line), optional logo, actions and a big `ChiffreCle`; collapses with `rememberRepliBandeau()`), `PastilleStatut` / `PastilleEnvoi` / `Pastille(icone)` (status hues in `ui/theme/SchemaCouleurs.kt`: brouillon amber, clôturée blue, **envoyée green**, exportée slate, erreur red; amber is also the caution tint — never `tertiaryContainer`, which turns pink from the JD blue), `StepperQuantite` (never loses a value being typed; accepts `,` and `.`; `couleurBoutons` for a highlighted row, `TailleStepper.champMax`; pure logic in `util/SaisieQuantite.kt`), `ChampRecherche`, `EtatVide`, `MessageErreur`, `ApercuCamera` (CameraX + `AnalyseurCodeBarres`, permission flow, torch, `AntiRebondScan` on identical codes), `RetourScan` (`rememberRetourScan()`: beep + vibration in the same call, distinct pattern for unknown codes), `IndicateurScanner`, `LogoApp` (default mark tinted with the band colour on a light tile, so it follows a custom colour; only the launcher icon keeps the fixed JD blue), motion in `Mouvement.kt` (`MouvementStockCollect.ressort()` critically damped by default, `LocalAnimationsReduites` for the system "remove animations" setting).
- **Hardware scanners** are wired: `MainActivity.dispatchKeyEvent` feeds `ScannerMateriel.intercepter`; a screen receives codes with `CollecterScansMateriels(onIllisible = …) { code -> … }` (only while its destination is `RESUMED`). `DetecteurScanClavier`: ≤ 50 ms between characters, the terminator (Enter/Tab) gets its own 250 ms allowance, and **Enter/Tab of a pending burst (within 1 s) is always consumed** — as `Code` or as `Illisible` (« Code-barres mal lu ») — never passed through: typed keys leave touch mode, and a stray Enter used to activate the focused back arrow and leave Saisie. Saisie and its sheets also park focus on an invisible `focusTarget` (`CibleFocusRacine` / `CibleFocusFeuille`). Composables without a ViewModel reach singletons through Hilt entry points: `rememberScannerMateriel()` (`PointEntreeScanner`), and the theme reads `PreferencesApparence` via `PointEntreeApparence`; a ViewModel just injects them.
- Hilt throughout: `@HiltAndroidApp StockCollectApp`, `@AndroidEntryPoint` activity, `@HiltViewModel` ViewModels (`hiltViewModel()` in Compose). Modules are `di/DatabaseModule.kt` (database + its DAOs) and `di/ServiceModule.kt`.
- **There is no uniform repository layer.** `SessionRepository` exists and is used only by `SaisieViewModel`; every other ViewModel injects DAOs directly. Follow whatever the file you're editing already does rather than introducing repositories wholesale.
- **Room `Flow` never reaches the UI.** ViewModels collect Flows inside `viewModelScope` and republish as `LiveData`: `private val _x = MutableLiveData<T>()` + `val x: LiveData<T> = _x`. Screens read them with `observeAsState`. Sealed UI-state classes (`SaisieUiState`, `ExportUiState`, `ImportUiState`) are declared at file top level, above the ViewModel, in the ViewModel's own file.
- One-shot results are plain state plus an explicit `resetState()` / `retourTraite()` the screen calls once it has shown them (Snackbar, dialog).
- `SaisieViewModel` is shared by the session graph entry across Nouvelle session → Saisie (Fin de session has its own `FinSessionViewModel`). Everything else is `hiltViewModel()` per destination; in the tablet two-pane Sessions screen each detail pane gets ViewModels keyed by session id.
- **Saisie (TASK-25)**: one screen; camera strip (collapsed state in the screen-local prefs `preferences_saisie`), hardware scanner always listening, inline search. `INVENTAIRE`: every scan = **+1 in place** through `SessionRepository.ajouterLigneTracee` (line rises, primary-container highlight + « +1 », beep and vibration in the same frame, Snackbar « Annuler » undoing exactly that +1 via `annulerAjout`). `COMMANDE`: a scan opens the quantity sheet (frozen shelf price, `ajoutRefuse`); `ajouterALaCommande(enAttente, quantite)` takes the article as a parameter so a sheet closing at the same moment cannot drop it. Scans are handled one at a time and ignored while a sheet is open or once the session is no longer a draft. Removing a line (TASK-29) — swipe, the trash icon that replaces « − » when the quantity is down to its last step, or long-press › « Retirer de la session » (also an accessibility action) — restores the line exactly from the Snackbar (`restaurerLigne`, which re-adds the quantity if the article was rescanned meanwhile). Typing `0` in the field keeps a counted 0 (a real inventory result), it never deletes. Each feedback Snackbar **cancels the previous one's job** (`montrerSnackbar`): queued « +1 / Annuler » would otherwise make the « Annuler » shown after a removal undo an older +1. Clôture shows a full recap sheet, then Fin de session offers « Envoyer à Nirgescom » (the only filled button), the CSV export and « Retour à l'accueil » (text button).
- **CSV export** happens in place (Détail, Fin de session) with `ActivityResultContracts.CreateDocument("text/csv")` + `DateUtils.toFileName()` and `ExportViewModel.exporterSession(idSession, uri)`; the old intermediate Export screen is gone.
- **« À envoyer »** (Accueil, Sessions filter: `PresentationSessions.estAEnvoyer`): `CLOTUREE` or `EXPORTEE` only (never a draft or an abandoned one), not yet received by Nirgescom, type `INVENTAIRE`/`COMMANDE`, dépôt set — old Entrée/Sortie sessions and pre-dépôt sessions would otherwise stay « to send » forever.
- `ImportUiState.Error` carries `erreurs` and `ecartes`, so a refused import still lists every rejected line and every set-aside barcode (`CONSEIL_ECARTES`); `Message.refus` shows a refusal as an error rather than « déjà à jour ».

## Domain model

Spread across five entities, a repository and a service — worth reading this before touching data code.

- **`articles`** — the catalogue. PK `code_produit`, optional unique `code_barre_principal`, plus `nom_produit`, `quantite_ref`, `prix`. Loaded from the catalogue CSV or from `GET /catalog`.
- **`art_codebarre`** — secondary barcodes. PK `code_barre` → `code_produit`, for products with several packagings or lots.
- **Two-step barcode resolution** (`domain/service/BarcodeScanService.resoudre()`): look up `articles.code_barre_principal`; if that misses, look up `art_codebarre` and re-resolve by `code_produit` (`viaTableCB = true` so the UI can say so); otherwise `NonTrouve`. There is **no create-article-on-the-fly path** — an unknown barcode is a dead end by design.
- **Business rule — an article may carry several barcodes, but a barcode belongs to exactly one article.** The schema already enforces it *within* each table (unique index on `articles.code_barre_principal`, `code_barre` as PK of `art_codebarre`), but **nothing enforces it across the two** — so `importCorrespondance` checks it explicitly via `ArticleDao.getCodesBarresPrincipaux()`. Without that check a stray mapping would be dead code: `resoudre()` queries `articles` first and would never reach it.
  - The real catalogue violates the rule on 9 barcodes, which is why the catalogue import runs in **two phases**: `analyserCatalogue` reads and validates without writing, then the user arbitrates (import the losers without a barcode / skip them / cancel), and `appliquerCatalogue` writes inside a single transaction. Nothing touches the database before the choice is made.
  - Before writing, `ArticleDao.libererCodesBarres` detaches every incoming barcode from its current holder. Reassigning a barcode from one article to another would otherwise violate the unique index depending on `UPDATE` ordering.
  - **Priority rule across the two tables: the catalogue wins over `art_codebarre`.** When a re-imported catalogue gives as principal barcode a code that `art_codebarre` maps to *another* article, `analyserCatalogue` lists it (`AnalyseCatalogue.correspondancesRetirees`) and `appliquerCatalogue` deletes that mapping in the same transaction. No choice is offered — the user is only told which barcode left which article (arbitration dialog, else the import report). The reverse direction stays a rejected line in `importCorrespondance`.
  - Import lines whose code or name holds a control character (tab…) or a non-BMP emoji are **line errors** (counted in the 10 % threshold), judged by the very rules of the send, `ValidationEnvoi.problemeTexte` — never silently cleaned.
  - Both imports also accept already-decoded rows (`analyserCatalogue(List<LigneCatalogue>)`, `importCorrespondance(List<Pair<codeBarre, codeProduit>>)`), which is how the **API import** (`GET /catalog`, `GET /codes-barres`, TASK-16) goes through the very same checks, 10 % threshold and conflict arbitration — `ImportNirgescomService` adds no import rule of its own. Decisions are pure functions in `domain/service/ImportNirgescom.kt` (JVM-tested); the 200 bodies are decoded by streaming (`android.util.JsonReader`), not loaded as a `String` + `JSONObject`.
    - Field mapping: `code_produit`, `code_barre` → `code_barre_principal`, `nom_produit`, `prix_detail` (shelf price) → `prix`; the other price levels are ignored. **The API has no `quantite_ref`**: an existing article keeps its value (`appliquerCatalogue(conserverQuantitesRef = true)`), a new one gets `0.0`.
    - An empty `GET /catalog` is refused (most likely a dépôt code the server doesn't know). An **empty `GET /codes-barres` replaces nothing** — the server view is empty today while tablets carry ~266 secondary barcodes from the CSV — and the user is told so.
    - `ETag`s (`ParametresSync.etagCatalogue` / `etagCodesBarres`) are stored only **after** a successful write, replayed only when the local table is non-empty, and cleared whenever the local copy changes another way: a CSV catalogue import clears both, any catalogue write clears the barcodes one, a CSV barcode import clears the barcodes one. A `304` must mean "the tablet already holds exactly this version".
  - The app **never merges two article records** on its own: it reports, correction belongs in Nirgescom.
- **`sessions`** — one collection run of a `TypeOperation`. **Only `INVENTAIRE` and `COMMANDE` (pré-commande) can be created** — the Nouvelle Session screen offers those two cards, the only types the Nirgescom API contract accepts; anything else is rejected with a 422. A `COMMANDE` also carries `nom_client` and `num_document`, both set at creation and frozen (see the Sync section). `TypeOperation.ENTREE` / `SORTIE` are deliberately **kept as constants with their labels**: sessions of those types may already exist on deployed tablets and must stay readable and exportable in the Historique — the filter chips there still cover them. Don't reintroduce them as creatable types. Moves one-way `BROUILLON → CLOTUREE → EXPORTEE`, or `BROUILLON → ABANDONNEE` (TASK-31, Saisie ⋮ › « Abandonner le brouillon »). The transitions in `SessionDao` are guarded UPDATEs returning rows-affected: `cloturer` and `abandonner` only match `BROUILLON`, `marquerExportee` only matches `CLOTUREE`. **Irreversible on purpose** — there is no path back to BROUILLON.
  - An abandoned draft is **kept as a trace**, lines included (`date_heure_cloture` holds the abandon date, shown « Abandonnée le »): never resumed, exported nor sent, and its `num_document` is never reused (the daily counter still sees it). Neutral grey pill (`couleursStatut.abandonnee`), « Abandonnées » chip in Sessions, read-only Détail. `statut` is TEXT, so no migration was needed.
- **`lignes_collecte`** — one product + quantity inside a session. `code_barre_scanne` is null when the line was added by text search. `nom_produit_snap` is a deliberate snapshot of the product name so past sessions survive a catalogue re-import — don't "normalise" it away. `prix_vente_snap` is the same idea for the shelf price (`articles.prix`): set on the first add of an article to a `COMMANDE`, kept unchanged when a rescan sums quantities, never rounded (an unsendable price is reported by `ValidationEnvoi`), and always `null` on any other type. Saisie, Récapitulatif and Détail show it per line with an indicative total (`totalIndicatif`, `FormatUtils.formatPrix`); the CSV export ignores it — its format is the same for every type. `SessionRepository.ajouterLigne` enforces one line per `(session, code_produit)` by **summing** quantities on rescan rather than inserting a duplicate.
- `sessions.nb_lignes` is a denormalised counter, refreshed only on insert and delete (correct, since merging doesn't change the count).
- **`exports`** — append-only audit trail: filename, timestamp, line count, SAF URI.
- **`magasins`** — local cache of `GET /magasins`, the only source of choosable dépôts. `nom_magasin` is **nullable** (the API really returns nulls); such a dépôt is listed but refused, since the libellé is what `POST /documents` sends. Replaced wholesale on each fetch (`MagasinDao.remplacerTout`) so a dépôt withdrawn server-side stops being offered; an empty response is rejected rather than written, to avoid emptying a working cache. The `ETag` lives in `ParametresSync`, and a `304` is a success, not an error.
- **`stock`** (base v4) — local copy of `GET /stock?magasin=` for the **configured dépôt only** (user decision): `code_produit` PK, `quantite` (may be negative, shown as is). No FK to `articles`; joined by exact `code_produit` at display time (`StockDao.observerArticlesAvecStock`). An article without a stock row is **unknown**, never 0 — `StockNirgescomService.infos()` omits it from its map, callers must map the absence to `InfoStock.Inconnu`. Decisions are pure functions in `domain/service/StockNirgescom.kt` (JVM-tested); the 200 body is streamed (`DecodageStock`).
  - The **online** consultation of any dépôt / of one article in all dépôts (`StockEnLigneService`, TASK-23) never touches this table: it is fetched on demand and discarded. It must not reuse `StockNirgescom.lignesStock` (which dedupes by `code_produit`); it hides zeros by default (counted, toggle-able), shows a null quantity as « inconnu », and names products from `nom_produit` then the local catalogue, dépôts from the `magasins` cache then the raw code.
  - Replaced wholesale (`StockDao.remplacerTout`). `ParametresSync.etagStock`, `stockArreteLe` (server read date, the displayed age) and `stockMagasinCode` are written only **after** a successful write; the ETag is cleared before writing and replayed only when the table is non-empty **and** comes from the configured dépôt.
  - An empty 200 (SPEC §9: unknown `code_magasin`) **replaces nothing** and the user is told which copy is kept. Lines with no code or a null quantity are skipped and counted.
  - `304` rewrites nothing but records `stockVerifieLe` (tablet clock); the displayed age is the later of the two dates.
  - If the configured dépôt changes, the copy is **hidden** (stock unknown everywhere, the Stock screen says why), not deleted, until the next download replaces it.
  - Shown on the article sheet, in the Saisie search results, on the Stock screen (tab « Mon dépôt »; a row of « Mon dépôt » or « Autre dépôt » opens the article sheet, `Routes.article(codeProduit = …)`, which also lists the stock in every dépôt — a code absent from the local catalogue still gets a sheet, named from `nom_produit`) and next to each line of the session being counted (short « Stock N », `StockNirgescom.libelleCourt`; the copy date is shown once above the list, `SaisieViewModel.dateStockLignes`). A stock refresh must never wipe a quantity being typed: `StepperQuantite` keeps its own text state (`util/SaisieQuantite.kt`, `quantiteAEcrire`). `SaisieViewModel` rereads stock only when the set of articles changes, and on `ON_RESUME` (`LifecycleEventEffect`). Nothing blocks without network or stock.
  - The Stock screen has three tabs: « Mon dépôt » (this table, `StockViewModel`), « Autre dépôt » and « Un article » (online, `StockEnLigneViewModel`, never called without a code). In the stock pickers a dépôt without `nom_magasin` stays consultable by its code; in Connexion it is listed but refused.
- **Odoo catalogue** (base v5, TASK-32) — when the configured server is **odoo-api** (its `/api/health` carries the key `odoo`; `ReponsesNirgescom.systemeDepuisSante`, remembered per URL by `ParametresSync.memoriserSysteme` / `systemeServeur`), sessions are counted against the Odoo catalogue, **kept apart from `articles` by user decision**: the two systems hold close articles under different names, and the mapping will come later from an Odoo field carrying the Nirgescom code.
  - **`articles_odoo`** — PK `id_produit_odoo`, **not the code**: this Odoo has 500+ `default_code` values carried by two stockable products, and some products have no code at all (`code_produit = ''`). **`lots_odoo`** — `(id_produit_odoo, nom_lot)`, lots in stock in the dépôt, offered (a lot not listed can still be typed). Both replaced wholesale by `ImportOdooService` (`GET /catalog`, own ETag `etagCatalogueOdoo`, empty response refused). An Odoo import never touches `articles`, `art_codebarre` nor `stock`.
  - **`sessions.catalogue`** (`Catalogue.NIRGESCOM` | `ODOO`) is taken from `systemeServeur` at creation and frozen like `lieu`. `SyncService` asks `/api/health` before each send and refuses (`Impossible`) a session whose catalogue isn't the server's. `COMMANDE` is Nirgescom only (`REFUS_COMMANDE_ODOO`).
  - Saisie works on `domain/ArticleSaisie` (either catalogue). Odoo search (`ArticleOdooDao.rechercher`): exact code or barcode first, then code prefix, then the rest, shown « [code] nom » as Odoo does — the code is what the magasinier types. A scan resolves the Odoo barcode, else a code carried by **one** product only (`resoudreCodeOdoo`); an ambiguous code goes through search. A lot-tracked article opens `FeuilleLot` (lot chips + free text, last lot preselected).
  - **Identity of a line is `LigneCollecteEntity.cle`**: `code_produit` for Nirgescom (unchanged), `odoo:<id>|<lot>` for Odoo — one line per (article, lot). Use it for LazyColumn keys, recents, `AnnulationAjout`, test tags; never key Odoo lines by code. `lignes_collecte` therefore has **no FK to `articles`** since v5.
  - The send body adds `id_produit_odoo` and `lot` **only on Odoo lines** (`CorpsEnvoi`): a Nirgescom body stays byte for byte what it was. The CSV export takes an Odoo line's barcode from `articles_odoo`, never from a Nirgescom article of the same code.
- **Odoo account login** (base v6, TASK-33.2) — in Odoo mode the magasinier logs in with **their own Odoo account**; odoo-api creates the documents with its technical account and writes the magasinier's name on them.
  - **Gate**: `PorteConnexionOdoo` is drawn **over** the `NavHost` in `AppStockCollect` while `ParametresSync.etapeConnexion` isn't `PRETE` (`ConnexionOdoo.etape`, pure, `ConnexionOdooTest`): `CONNEXION` (no URL yet, no token, token expired) → `EMPLACEMENT` (warehouse + `stock.location`, then the catalogue of that location is downloaded) → `PRETE`. The navigation stays composed underneath so an interrupted saisie resumes as it was; it gets no touch, no keyboard focus, no TalkBack and **no hardware scan** (`LocalScansMaterielsActifs`) while covered. A tablet already set up for Nirgescom (URL known, system ≠ ODOO) is `PRETE` and never sees the gate; a fresh install only offers Odoo for now.
  - **The password is never stored** — it lives in the login screen's `remember` (not `rememberSaveable`) and only crosses `ConnexionOdooService.connecter`. Prefs keep the token (`odoo_jeton`, expiry), the account (login, name) and the chosen warehouse/location. `NirgescomClient.authentifier()` sends `Authorization: Bearer <jeton>` when `jetonActif`, else the API key as before.
  - A `401` with a token calls `oublierJeton(expiree = true)`: the gate comes back with « Votre connexion a expiré » and **nothing on the tablet is touched** — sessions wait and are resent after login. Logout (Réglages → Compte Odoo, confirmed) does the same without the notice. Logging in with **another** login clears the location (it may not have the same warehouses).
  - In Odoo mode `magasinLibelle` / `magasinCode` return the chosen location / warehouse (the Nirgescom keys are untouched), `utilisateurEnvoi` is the Odoo name, and **`sessions.emplacement_id`** (v6, nullable) freezes the location at creation like `lieu`; `CorpsEnvoi` adds `emplacement_id` only when set. An Odoo session from before account login has none: `SyncService` refuses it (CSV export) rather than guess.
- **Odoo mode hides Nirgescom** (TASK-33.3) — `ParametresSync.modeOdooFlux` (observable, republished with the login step) drives it; nothing Nirgescom is deleted, only hidden. In Odoo mode: no Stock tab (`destinationsPrincipales(modeOdoo)`), no Recettes, no « Consulter un article », no pré-commande card (its Sessions chip shows only if one exists, `typesFiltrables(modeOdoo)`), no CSV import (Import = the Odoo card only), and every send / state / import message names the **session's** system (`Catalogue.label(session.catalogue)`), never a hardcoded « Nirgescom ». Nirgescom mode keeps every default (`modeOdoo = false`).
- **Partial / complete inventory** (base v7, TASK-33.4) — an Odoo `INVENTAIRE` carries **`sessions.mode_inventaire`** (`ModeInventaire.PARTIEL` | `COMPLET`, `modeSession()`; null for Nirgescom and pré-commandes), chosen on two cards, frozen at creation, sent as `mode` only when set (`CorpsEnvoi`). PARTIEL: only counted articles enter the Odoo document; COMPLET: odoo-api pre-fills the location's stock at 0, so anything uncounted goes to 0 at validation — the cards and the clôture sheet (`avertissementInventaireComplet`) say so. A draft in the other mode is never resumed silently (`SaisieUiState.BrouillonAutreMode`). Titles use `libelleSession(session)` (« Inventaire complet »).
  - **`articles_odoo.stock`** (v7, nullable = unknown, never 0) comes from `GET /catalog?emplacement=`, with `lu_le` and the location name kept in `ParametresSync.catalogueOdooLuLe` / `catalogueOdooEmplacement` after the write. Saisie search has an « En stock ici » chip (on by default, remembered in `data/prefs/PreferencesSaisie`, file `preferences_saisie`) that hides zero-stock results and counts them with « Tout afficher »; **a scan is never filtered**, and a zero-stock article stays countable. The lot sheet and the Catalogue Odoo card show where and when the lots were read (`provenanceLots`, `RapportImport.provenanceCatalogueOdoo`).
- **Shared Odoo inventory** (base v8, TASK-34.2, odoo-api `/api/inventaires`, TASK-34.1) — user decision: an Odoo inventory's status **is the Odoo document's**. Rules are pure in `domain/service/InventairePartage.kt` (`InventairePartageTest`); `InventairePartage.concerne(session)` = Odoo + `INVENTAIRE` + `emplacement_id` + (`BROUILLON` or already attached). Older Odoo sessions already clôturées and never attached keep the old path (clôture → `POST /documents`).
  - **No clôture**: Saisie shows « Envoyer » (repeatable) instead of « Clôturer », and ⋮ › « Rafraîchir l'état Odoo ». Each send `PUT`s **all** the session's totals, which **replace** its part in the document (`InventairesOdooClient`, decisions in `data/remote/ReponsesInventaires.kt`). A session **is born attached** (TASK-34.3): `sessions.inventaire_odoo_id` and the mode come from `POST /inventaires` at creation (`SyncService.ouvrirInventaire`, `SessionRepository.creerSession(inventaireOdooId, etatOdoo)`); only a pre-34.3 unattached draft still attaches at its first send (`rattacherInventaireOdoo`, guarded; the mode becomes the document's).
  - **`sessions.etat_odoo`** (`EtatOdoo.EN_COURS` | `VALIDE` | `ANNULE`) and `etat_odoo_lu_le` are re-read on every send and on Rafraîchir. A closed document closes the session (`fermerDepuisOdoo`: `CLOTUREE`, guarded on `BROUILLON`): read-only, Saisie goes to Détail after saying how many counts were **not transmitted**, Détail shows `ActionEnvoi.InventaireFerme` and keeps the CSV export.
  - **`lignes_collecte.quantite_envoyee`** (null = never sent) is what odoo-api received at the last successful send (lines it couldn't resolve are not marked, `lignesRecues`). A sent line **can't be removed** (user decision: keep the trace) — no swipe, trash or long-press (`LigneSaisieEnvoyee`), `SessionRepository.supprimerLigne` returns `false` through `supprimerSiJamaisEnvoyee` — but its quantity goes down to 0. **Quantities are always written with `LigneCollecteDao.changerQuantite`**, never `@Update` of a copy: a copy read before a send would erase `quantite_envoyee`. Abandon only before any send (`abandonnable`).
  - **Nouvelle session in Odoo mode** (TASK-34.3) reads `GET /inventaires?emplacement=` on every resume (`SaisieViewModel.consulterEmplacement` → `EtatOuverture`; decisions pure in `domain/service/OuvertureInventaire.kt`, `ReponsesInventaires.emplacement`): an inventory in progress → **the only card is « Rejoindre l'inventaire … en cours »**, its mode taken, never chosen; none → partiel / complet as before; other Odoo documents open on the location (IT's) are named, never blocking. **No network → no creation** (user decision): error card + « Réessayer », button disabled; a draft already on the tablet resumes from Accueil offline. If `POST` hands back another inventory than the one accepted (opened meanwhile, maybe in the other mode), nothing is created and the new one is shown (`Decision.Changement`). A draft attached to another document than the one in progress is re-read first (`rafraichirEtatOdoo`), so a document closed in Odoo closes it instead of being resumed. Abandon = no line ever sent (attachment alone leaves no part in the document).
  - **Odoo values per line** (base v9, TASK-34.4): **`lignes_odoo`** (PK session, `id_produit_odoo`, lot — `''` without lot — and `emplacement_id`) is a **copy, never a source** of the document lines odoo-api returns (On Hand `theorique`, `compte`, `ecart`, `compte_tablettes`, this session's `part`, conflict), replaced wholesale per session (`LigneOdooDao.remplacer`) on every send, « Rafraîchir » and conflict choice, readable offline and dated by `etat_odoo_lu_le`. Kept apart from `lignes_collecte` so nothing Odoo says touches a count. Rules pure in `domain/service/LignesOdoo.kt` (`LignesOdooTest`): numbers shown as read, never computed; before any send the line says they are unknown; matched by `LigneCollecteEntity.cle` on the session's location only.
  - **Conflict with Odoo web** (a line typed, changed or removed in Odoo after odoo-api wrote it): shown on the line with the Odoo value, author and date, plus a banner. **Never resolved without the user**: `DialogueConflitOdoo` has nothing preselected and « Confirmer » stays disabled until a choice is made (`garder_odoo` freezes the line until a new choice; `ecrire_comptage` writes the tablets' total), sent through `SyncService.resoudreConflit` → `POST /inventaires/<id>/conflits`; a `409` there means someone already settled it and the document is re-read. Choosing happens in Saisie only while the draft is open; Détail shows the values read-only.
  - **Reste à compter** (TASK-34.5, complete inventory only, `ResteACompter.concerne`): a banner above the Saisie lines (« Reste N articles à compter », progress bar) opens the inventory list (below) on « En stock seulement » + « À compter ». Pure rules in `domain/service/ResteACompter.kt` (`ResteACompterTest`), two sources: the **document copy** (`lignes_odoo`, sub-locations included — expected = theoretical stock > 0; counted = tablets' total known, a line not pre-filled, a pre-filled value changed — neither 0, the pre-34.7 pre-fill, nor the On Hand — or a local line of the same `cle`, even unsent), else the **downloaded catalogue** (`ArticleOdooDao.enStock`, only if `catalogueOdooEmplacement` is the session's `lieu`; product-level, this tablet's counts only — the sheet says so), else « inconnu ». Other tablets' counts appear after a send or « Rafraîchir ». Granularity follows the document: one entry per (product, lot).
  - **The document is built like Odoo** (odoo-api TASK-34.7): one line per (product, lot, location) the location **and its sub-locations** ever held, even at 0 today (~6 400 on MAGASIN CENTRAL PF, against ~220 in stock), Compté **pre-filled with the On Hand** — so an uncounted article **keeps its stock** at validation (never write « passe à 0 » for a shared inventory; only the old `POST /documents` path zeroes). The in-stock lines exist at creation, the rest are added in the background (~2 min): `inventaire.preparation` is kept by `SyncService.preparations` (in memory, per session) and the list shows « Préparation … X / Y lignes » with « Rafraîchir ». A `PUT` may wait or answer `503` while a batch holds the document lock. The tablets' total **replaces** the pre-filled value.
  - **Inventory list like Odoo** (TASK-34.8, base v10): « Toute la liste de l'inventaire » under the banner opens `FeuilleListeInventaire` (`ui/session/ResteACompterUi.kt`), pure rules in `domain/service/ListeInventaire.kt` (`ListeInventaireTest`): every document line (or, before any read, the catalogue's in-stock articles) plus local lines the document lacks, by code / name / lot / location; text filter (code, name, lot, location, no accents or case) and chips **« En stock seulement » (on by default: the old 220-article way) and « À compter »**, with the hidden count and « Tout afficher ». A tap opens `DialogueQuantiteListe` (pre-filled with this tablet's quantity, else the On Hand, live écart) → `SaisieViewModel.saisirQuantiteListe`, which **sets** the quantity of that (product, lot, location) line or creates it (0 included); a lot-tracked catalogue article without lot goes through `choisirArticle`. **Sub-locations**: `lignes_collecte.emplacement_id` (null = the session's location) and `cleOdoo(id, lot, emplacementId)` = `odoo:<id>|<lot>@<emp>` — the `@` part only for a sub-location, so older keys are unchanged; `LignesOdoo.cleDe` / `sousEmplacement` map a document line to it, `nomEmplacement` gives the short name shown after the lot. `CorpsEnvoi` sends `emplacement_id` per line only when set, the conflict choice too (`SyncService.resoudreConflit(…, emplacementId)`). `lignes_odoo.emplacement` keeps the location name.
  - **Live On Hand and difference while counting** (TASK-34.6, complete inventory only): each line shows « En stock 45 · Écart −5 » (or « Total 42 : vous 40, autres tablettes 2 · Écart −3 » once other tablets have counted; `valeurs` says « Vous » for this tablet's part), recomputed **while the quantity is being typed** — `StepperQuantite(onSaisie = …)` reports the displayed value without writing it (only `onChange` writes, at validation / focus loss, so the scanner-burst guard is untouched). Pure in `LignesOdoo.enDirect` / `texteEnDirect` / `provenanceStock`: On Hand = the document line's `theorique` (per lot); document read and no line = 0 (the pre-fill covers the location's whole stock); else the catalogue stock of the session's location (`StockCatalogueOdoo`), for a lot-less line only; else « Stock inconnu ». Total = other tablets' parts as last read (`compte_tablettes − part`) + the typed quantity. A complete inventory's document is **read silently once when Saisie opens it** (`lireDocumentEnSilence`: no message, nothing offline, a closed document shows the usual dialog), so per-lot On Hand is there from creation. A conflict line keeps the 34.4 values read from Odoo. Partial inventories are unchanged.
  - **Joining a document opened in Odoo web** (TASK-35, odoo-api TASK-35.1, base v11) — user decisions: while **any** inventory document is open in Odoo on the location, the tablet can only **join** it, never create one (odoo-api answers `POST` without `document_id` with `409 {inventaire: null, autres_documents}` → `ResultatInventaire.DocumentsOuverts` → `Decision.DocumentsOuverts`). `GET /inventaires?emplacement=` describes each document (`DocumentOdooOuvert`: author, date, mode, `preremplissage`, `rejoignable` + `raison` — a draft or a multi-location document can't be joined); an older server sends only id/name (`connu = false`) and is merely signalled, never blocking (`OuvertureInventaire.doitRejoindre`). Nouvelle session then shows one « Rejoindre « nom » » card per document (`TagsNouvelleSession.document(id)`), no partiel/complet cards; `creerSession(documentOdoo = id)` posts `document_id`, `attendu` = that id. The mode comes from the document (empty = PARTIEL, else COMPLET), and **`sessions.preremplissage_odoo`** (`PreremplissageOdoo.STOCK` | `ZERO`, null = created by StockCollect = stock) freezes what Compté holds on an uncounted line: texts use `PreremplissageOdoo.nonCompte` (« garde son stock » vs « passe à 0 »). odoo-api adopts only untouched lines (`write_date == create_date` and Compté = the pre-fill) as pre-filled; lines typed in Odoo web stay Odoo's, and a tablet count on one is **always a conflict, even at equal value** (two shelves at 3 make 6). `DialogueConflitOdoo` offers a third choice **« Additionner »** (`CHOIX_ADDITIONNER`, `LignesOdoo.peutAdditionner`: Odoo carries a value) — Odoo gets its value + the tablets' total, kept as **`lignes_odoo.base_odoo`** for later sends and shown in the live total (« Total 9 : vous 4, autres tablettes 2, Odoo web 3 »). The document's name, note and state are never touched; it is validated in Odoo only.
  - « À envoyer » (Accueil, Sessions) includes an open shared inventory with counts not transmitted (`observerSessionsAvecComptagesNonEnvoyes`); pills and titles use `PastilleSession` / `libelleStatut(session)` (« En cours dans Odoo », « Validé dans Odoo »…).

Flow: import catalogue → import barcode correspondence → create BROUILLON session → scan or search adds lines → `cloturer` → `CsvExportService.exporter` writes the CSV and flips the session to EXPORTEE.

## CSV contracts

Easy to break, and not visible from any single file.

- **All imports are headerless.** `CsvParser.lireFichier` treats every line as data; a file with a header row simply produces one error row.
- Catalogue columns: `0 = code_produit`, `1 = code_barre_principal`, **`2` ignored**, `3 = nom_produit`, then **quantity and price are read from the END of the row** (second-to-last and last). Requires ≥ 4 columns. Always go through `CsvParser.mapperCatalogue` — never index `Constants.COL_CATALOGUE_QUANTITE` / `_PRIX` directly, they only hold for a 6-column row.
  - Why: the source file does **not** escape commas inside product names. `AL-NUAIM WHITE ORCHID 9,9ML` yields 7 columns. Reading fixed indices silently truncated the name, set the quantity to 0 and took the price from the wrong column — on 4 real rows of `catalogue17022025.csv`, with no error reported. `mapperCatalogue` rejoins the surplus into the name; `CsvParserTest` pins the four real cases.
- Correspondence columns: `0 = code_barre`, `1 = code_produit`. Requires ≥ 2, refuses to run while `articles` is empty, and does a full `deleteAll()` + reinsert.
- Separator is auto-detected per file — `;` wins only on a strict majority over `,`. Encoding is UTF-8 with an ISO-8859-1 fallback.
- An import aborts entirely if more than 10% of rows error (`Constants.IMPORT_SEUIL_ERREUR_POURCENTAGE`). A quantity or price that is present but not numeric is an **error**, not a silent `0.0`.
- Export (`CsvExportService`): comma-separated, CRLF, UTF-8, header `Code Barre,Code Produit,Nom Produit,Quantité`. Commas inside product names are replaced with spaces rather than quoted. Quantities are written by `formatQuantite`: integers as before (`12.0`), fractional ones with up to 3 decimals (`1.25`, formerly rounded to `1.3`) — the third-party consumer must accept a variable number of decimals. The line format is `CsvExportService.ligneCsvExport`, pinned byte for byte by `CsvExportLigneTest`.
  - **No UTF-8 BOM, deliberately.** The file is consumed by a third-party system that does not tolerate it. Excel on Windows will therefore show accented names and the `Quantité` header as mojibake — that is expected, not a bug to fix. Do not reintroduce a BOM.
  - The flat, unquoted format is likewise assumed: no product name in the catalogue contains a `"`.
- Filename comes from `DateUtils.toFileName()` → `STOCK_ddMMyyyy_HHmm.csv`, written to a user-chosen SAF URI.
- Sample files sit at the repo root (`catalogue17022025.csv`, `art_codebarre.csv`, `produits.csv`, `STOCK_10062026_1210.csv`) and work as import fixtures. They are **untracked on purpose** — real JD Cosmetics product data, prices included — so `git status` always lists them and a fresh clone won't have them. Don't commit them, and don't "fix" the dirty working tree by adding them. The unit tests don't need them: `CsvParserTest` pins the tricky real rows as inline strings.

## Language conventions

Domain and UI identifiers are **French** (`resoudre`, `ajouterLigne`, `cloturer`, `EcranSaisie`, `BandeauEntete`, `nbLignes`). Framework and lifecycle identifiers stay English (`uiState`, `Idle`/`Loading`, `onClick`). All user-facing text is French, with no translations.

User-facing text is **hardcoded French literals in Kotlin** (`strings.xml` holds only `app_name`): screen titles, dialogs, statut labels, Snackbar text.

- Statuses and types are `object StatutSession` / `object TypeOperation` string constants in `data/db/entity/SessionEntity.kt`, **not enums**. `TypeOperation.label()` gives the display string.
- Formatting lives in `util/DateUtils.kt`, which holds two objects: `DateUtils` (`nowIso`, `toDisplay`, `toFileName`) and `FormatUtils` (`formatQuantite` → at least 1 and at most 3 decimals, `12.0` / `1.25`, **CSV export and API only**; `formatQuantiteAffichage` → `15` / `1,25`, French comma, for **every quantity shown on screen** — `StockNirgescom.formatQuantite` / `formatUnites` delegate to it, so never send their output anywhere; `normaliserQuantite`; `formatPrix` → FCFA; `formatMontant` → the same number without « FCFA », for a band figure).
- **Every quantity written to `lignes_collecte` goes through `FormatUtils.normaliserQuantite`** (3 decimals, in `SessionRepository`). Summed `Double`s drift (`1.1 + 2.2` = `3.3000000000000003`), the API refuses more than 3 decimals with a 422, and a closed session can no longer be corrected — so the drift must never reach the database. Screen, CSV and Nirgescom thus carry the same value.

## Changing the database schema

The database is at `version = 11` (4 → 5 rebuilds `lignes_collecte` to drop its FK to `articles`, copying every row with its `id_ligne`; 5 → 6 adds `sessions.emplacement_id`; 6 → 7 adds `sessions.mode_inventaire` and `articles_odoo.stock`; 7 → 8 adds `sessions.inventaire_odoo_id`, `etat_odoo`, `etat_odoo_lu_le` and `lignes_collecte.quantite_envoyee` — all nullable, never invented by the migration; 8 → 9 creates the empty `lignes_odoo`; 9 → 10 adds `lignes_collecte.emplacement_id` and `lignes_odoo.emplacement`; 10 → 11 adds `sessions.preremplissage_odoo` and `lignes_odoo.base_odoo`). `.fallbackToDestructiveMigration()` has been **removed** — it silently wiped collected sessions on the magasinier's tablet at every schema change. A missing migration now makes the database fail to open, which is loud but recoverable.

Every entity change therefore needs three things, not one: a `Migration` in `data/db/Migrations.kt` added to the `MIGRATIONS` array, the exported JSON in `app/schemas/` **committed**, and a case in `app/src/androidTest/.../MigrationTest.kt`. The migration's raw SQL must match Room's generated `createSql` **character for character** (backticks, column order, `DEFAULT` values) — `runMigrationsAndValidate` is what catches a mismatch before the tablet does.

## Version originale (V1) — branche `v1-original`

The original offline app, before any lot and without the WiFi sync, is preserved on the branch **`v1-original`** (pushed to `origin`): commit `e384227` plus a documentation-only `README.md` that holds the full procedure. `master` pointed at the same commit until the V2 merge, after which that branch is the only named way back.

- Never merge `master` or this branch into `v1-original`. A V1 hotfix goes on a branch cut from it (`git switch -c v1-correctif v1-original`).
- To build it: `git switch v1-original` (or `git worktree add ../stockCollect-v1 v1-original`), then `./gradlew :app:assembleDebug`. Its `assembleRelease` fails — `proguard-rules.pro` is missing there.
- **V2 is `versionCode = 2`, V1 is `1`, on purpose — keep V2's strictly above.** Both share the same `applicationId`; with equal codes Android accepted V1 over V2 without a word, and V1 — finding a version-3 database, with `fallbackToDestructiveMigration()` covering downgrades too — recreated it empty. Android now refuses the downgrade. It can still be forced (`adb install -r -d` on a debug build, or uninstalling first), and both wipe the data: export (or sync) every session to keep first, then reimport the catalogue. V1 → V2 is safe (migrations 1→2→3).

<!-- BACKLOG.MD GUIDELINES START -->
<!-- backlog.md-instructions-version: 1.48.0 -->
<CRITICAL_INSTRUCTION>

## Backlog.md Workflow

This project uses Backlog.md for task and project management.

**For every user request in this project, run `backlog instructions overview` before answering or taking action.**

Use the overview to decide whether to search, read, create, or update Backlog tasks.

Before task lifecycle actions, read the matching detailed guide:
- `backlog instructions task-creation` before creating or splitting tasks
- `backlog instructions task-execution` before planning, changing status or assignee, adding a plan or implementation notes, or implementing task work
- `backlog instructions task-finalization` before checking acceptance criteria, writing final summaries, or moving tasks to terminal statuses

Use `backlog <command> --help` before running unfamiliar commands. Help shows options, fields, and examples.

Do not edit Backlog task, draft, document, decision, or milestone markdown files directly. Use the `backlog` CLI so metadata, relationships, and history stay consistent.

</CRITICAL_INSTRUCTION>
<!-- BACKLOG.MD GUIDELINES END -->
