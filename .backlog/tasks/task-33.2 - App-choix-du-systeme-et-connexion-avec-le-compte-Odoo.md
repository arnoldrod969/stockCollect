---
id: TASK-33.2
title: 'App : choix du systeme et connexion avec le compte Odoo'
status: Done
assignee:
  - '@claude'
created_date: '2026-11-16 05:12'
updated_date: '2026-11-16 09:23'
labels:
  - odoo
  - ui
dependencies:
  - TASK-33.1
parent_task_id: TASK-33
ordinal: 36000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Ecran de connexion au demarrage : choix du systeme (seul Odoo propose pour l'instant, Nirgescom masque), adresse du serveur, identifiant et mot de passe Odoo. Le jeton remplace la cle d'API ; le mot de passe n'est pas garde sur le telephone. Puis choix de l'entrepot autorise et de l'emplacement. Deconnexion possible ; une session non envoyee survit a une deconnexion.
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 Premier lancement : l'utilisateur choisit Odoo, se connecte avec son compte Odoo, puis choisit entrepot et emplacement
- [x] #2 Le mot de passe n'est stocke nulle part sur le telephone ; seul le jeton l'est
- [x] #3 Jeton expire : l'app redemande la connexion sans perdre les sessions non envoyees
- [x] #4 Le nom de l'utilisateur connecte est affiche et part avec chaque session
<!-- AC:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Fait (app, base v6) :
- Porte PorteConnexionOdoo par-dessus la navigation : connexion (adresse, identifiant, mot de passe) -> choix entrepot/emplacement (principal en tete, recherche) -> telechargement du catalogue de l'emplacement (Reessayer / Continuer sans le catalogue). Seul Odoo est propose ; une tablette deja reglee sur Nirgescom ne voit pas la porte.
- Mot de passe jamais ecrit (champ en remember, pas rememberSaveable) ; prefs : jeton + expiration, compte, entrepot, emplacement. Bearer envoye a la place de la cle d'API.
- 401 avec jeton -> jeton oublie, porte avec << Votre connexion a expire >> ; sessions intactes, renvoyees apres reconnexion. Deconnexion dans Reglages (confirmation). Un autre compte repart sans emplacement.
- sessions.emplacement_id (MIGRATION_5_6) fige a la creation, envoye dans emplacement_id ; une session Odoo d'avant sans emplacement est refusee (export CSV).
- Nom du magasinier : sous-titre de l'Accueil, section Compte Odoo des Reglages, champ utilisateur de chaque envoi.
- Sous la porte : ni focus clavier, ni TalkBack, ni scan de douchette (LocalScansMaterielsActifs).

Tests : ConnexionOdooTest (19, JVM), CorpsEnvoiTest (emplacement_id), MigrationTest 5->6 + 1->6 (9/9 sur le telephone), NavigationPrincipaleTest adapte (regle une adresse avant lancement ; non relance : emulateur eteint). 402 tests unitaires OK.

Essai reel (SM-A075F + odoo-api local + Odoo local) : premier lancement -> mauvais mot de passe refuse -> connexion -> BB SARL / WH/MAGASIN CENTRAL PF -> 6 325 articles -> inventaire 1 article -> deconnexion (session gardee, mot de passe absent des 11 fichiers de l'app, jeton revoque cote serveur) -> reconnexion directe a l'emplacement -> jeton revoque cote serveur -> envoi : porte << connexion expiree >>, session en echec gardee -> reconnexion -> envoi OK, document Odoo 4788 (PARTIEL, emplacement 8, nom du magasinier). Ne pas valider 4788.

Reste pour 33.3 : libelles Nirgescom encore visibles en mode Odoo (Accueil << A envoyer a Nirgescom >>, recherche << se cree dans Nirgescom >>, Reglages Import du catalogue qui compte le catalogue Nirgescom).
<!-- SECTION:NOTES:END -->
