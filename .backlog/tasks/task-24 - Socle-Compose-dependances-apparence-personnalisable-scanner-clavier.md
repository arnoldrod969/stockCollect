---
id: TASK-24
title: 'Socle Compose : dependances, apparence personnalisable, scanner clavier'
status: To Do
assignee: []
created_date: '2026-10-20 15:41'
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
- [ ] #1 Compose compile a cote des ecrans actuels (compilateur 1.5.11 pour Kotlin 1.9.23)
- [ ] #2 Preferences d'apparence (mode, couleur source, logo copie dans filesDir) persistantes, avec un theme Compose clair et sombre genere depuis la couleur source
- [ ] #3 Detection d'un scan clavier (frappes rapides terminees par Entree) en logique pure testee en JVM
- [ ] #4 Analyse camera ML Kit avec un client unique ferme et des formats restreints
<!-- AC:END -->
