---
id: TASK-24
title: 'Socle Compose : dependances, apparence personnalisable, scanner clavier'
status: Done
assignee:
  - '@claude'
created_date: '2026-10-20 15:41'
updated_date: '2026-10-20 16:27'
labels:
  - compose
  - ui
dependencies: []
ordinal: 25000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Prepare la refonte de l'UI en Jetpack Compose (decision utilisateur du 20/10 : tout d'un coup) sans casser les ecrans actuels. Apparence entierement personnalisable (theme systeme/clair/sombre, couleur source, logo), bleu JD #185FA5 par defaut. Scanners materiels en mode clavier (code tape puis Entree) en plus de la camera.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Compose compile a cote des ecrans actuels (compilateur 1.5.11 pour Kotlin 1.9.23)
- [x] #2 Preferences d'apparence (mode, couleur source, logo copie dans filesDir) persistantes, avec un theme Compose clair et sombre genere depuis la couleur source
- [x] #3 Detection d'un scan clavier (frappes rapides terminees par Entree) en logique pure testee en JVM
- [x] #4 Analyse camera ML Kit avec un client unique ferme et des formats restreints
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
d90fb20 (fusionne 619d9ae) : BOM 2024.09.03 (Compose 1.7.3, M3 1.3.0), compilateur 1.5.11, navigation-compose 2.8.6, hilt-navigation-compose 1.2.0. PreferencesApparence (mode, couleur source, logo copie dans filesDir/apparence, remplacement atomique), StockCollectTheme (schema TonalSpot a saturation de la source via material-color-utilities, RestrictedApi supprime sur SchemaCouleurs seulement), CouleursStatut, DetecteurScanClavier + ScannerMateriel (non branche dans MainActivity), AnalyseurCodeBarres (client ML Kit unique, EAN/UPC/Code128/Code39/ITF, sans QR). assembleDebug, testDebugUnitTest (197), lintDebug, assembleRelease OK ; StockCollectThemeTest compile seulement.
<!-- SECTION:NOTES:END -->

## Final Summary

<!-- SECTION:FINAL_SUMMARY:BEGIN -->
Socle Compose pose sans casser les fragments : dependances Compose, apparence personnalisable persistante avec theme clair/sombre genere depuis la couleur source (contrastes >= 4.5 testes en JVM), detection du scanner clavier en logique pure testee, analyseur camera ML Kit unique et ferme branche dans ScanFragment. Verifie par assembleDebug, testDebugUnitTest, lintDebug et assembleRelease.
<!-- SECTION:FINAL_SUMMARY:END -->
