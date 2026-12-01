---
id: TASK-33.1
title: >-
  odoo-api : connexion par compte Odoo, entrepots autorises, inventaire partiel
  ou complet
status: Done
assignee:
  - '@claude'
created_date: '2026-11-16 05:12'
updated_date: '2026-11-16 08:03'
labels:
  - odoo
  - sync
dependencies: []
parent_task_id: TASK-33
ordinal: 35000
---

## Description

<!-- SECTION:DESCRIPTION:BEGIN -->
Dans ../odoo-api (Django). Remplacer la cle d'API partagee par une connexion utilisateur : l'identifiant et le mot de passe Odoo sont verifies aupres d'Odoo (common.authenticate), odoo-api rend un jeton de session ; le mot de passe n'est jamais stocke. Les entrepots et emplacements internes sont lus dans Odoo, limites aux entrepots autorises du compte. Le document stock.inventory reste cree par le compte technique, avec le nom de l'utilisateur. Option par session : partiel (start_empty) ou complet (pre-rempli avec le stock de l'emplacement).
<!-- SECTION:DESCRIPTION:END -->

## Acceptance Criteria
<!-- AC:BEGIN -->
- [x] #1 POST de connexion : identifiants Odoo valides -> jeton + nom de l'utilisateur ; invalides -> 401 ; le mot de passe n'est ni stocke ni journalise
- [x] #2 Toutes les routes de l'app acceptent le jeton ; un jeton absent, expire ou revoque -> 401
- [x] #3 Liste des entrepots autorises du compte et de leurs emplacements internes, lus dans Odoo
- [x] #4 Le document d'inventaire porte le nom du magasinier connecte et l'emplacement choisi par la session
- [x] #5 Une session complete pre-remplit le document avec le stock de l'emplacement ; une session partielle ne contient que les articles comptes
- [x] #6 Tests Django couvrant connexion, droits par entrepot et les deux modes ; recette contre l'Odoo local
<!-- AC:END -->

## Implementation Plan

<!-- SECTION:PLAN:BEGIN -->
1. Odoo : champ x_entrepots_inventaire (many2many res.users -> stock.warehouse) cree en mode developpeur et affiche sur la fiche utilisateur ; cree sur l'Odoo local pour la recette, procedure donnee a l'informatique pour la production. Absent ou vide -> aucun entrepot, message explicite.
2. Modele Connexion : empreinte sha256 du jeton (jamais le jeton en clair), uid Odoo, login, nom, tablette, cree_le, utilise_le, expire_le (duree reglable, 12 h par defaut), revoquee. Migration.
3. POST /api/connexion {login, mot_de_passe, tablette} : common.authenticate sur la base du .env ; 401 sinon ; mot de passe jamais journalise ni stocke ; reponse {jeton, expire_le, utilisateur, entrepots}. POST /api/deconnexion revoque.
4. Authentification : Authorization: Bearer <jeton> accepte partout a cote de X-Api-Key (scripts, recette) ; un emetteur commun (utilisateur ou cle) porte les entrepots autorises.
5. GET /api/entrepots : entrepots autorises et leurs emplacements internes (stock.location usage internal, warehouse_id stocke).
6. POST /documents : champs facultatifs emplacement_id et mode (PARTIEL par defaut, COMPLET) ; avec un jeton, emplacement obligatoire et dans un entrepot autorise (403 sinon) ; Session garde location_id, mode, utilisateur. Document Odoo : nom avec l'utilisateur, note ; COMPLET = start_empty False + prefill zero (non comptes a 0), PARTIEL = start_empty comme aujourd'hui. Un document par session.
7. GET /catalog?emplacement= : lots de l'emplacement demande (autorise).
8. Tests Django (FauxOdoo etendu) + recette contre l'Odoo local ; README.
<!-- SECTION:PLAN:END -->

## Implementation Notes

<!-- SECTION:NOTES:BEGIN -->
Livre dans ../odoo-api (sauvegarde avant changement : scratchpad sauvegarde_avant_connexion). 100 tests Django OK.
- Champ x_entrepots_inventaire cree sur l'Odoo LOCAL (ir.model.fields 24743, vue heritee 3305, onglet StockCollect de la fiche utilisateur) ; WH coche pour le compte technique. Procedure pour la production dans le README (a faire par l'informatique).
- Modele Connexion (empreinte sha256, 12 h), POST /api/connexion, /api/deconnexion, GET /api/entrepots ; Bearer accepte partout a cote de X-Api-Key ; imports reserves aux cles ; 429 apres 10 echecs en 15 min par IP. Admin : Connexions, action fermer.
- Entrepots relus dans Odoo a chaque envoi/catalogue/entrepots : decocher ou archiver prend effet tout de suite (compte archive -> connexion revoquee, 401).
- POST /documents : emplacement_id (obligatoire avec jeton, interne et dans un entrepot autorise) et mode PARTIEL/COMPLET. Session : location_id/nom, mode, uid/login Odoo, tablette, zero_a_poser. Nom du document avec l'emplacement et le magasinier ; note : qui, tablette, mode.
- Ecart au plan : COMPLET n'utilise PAS le pre-remplissage deltatech (mesure reelle : 6 365 lignes, 109 s, depasse le delai de 60 s). L'API pose elle-meme une ligne a 0 par (produit, lot, emplacement) en stock (220 lignes, 7,5 s), en un create, idempotent apres coupure ; les comptages s'y ajoutent. Un second document d'une session complete (premier deja valide) est partiel.
- Robustesse : l'id du document est garde avant action_start ; un brouillon reste est demarre au renvoi (plus d'orphelin). Coupure Odoo pendant le push -> 503 (etait 500).
- GET /catalog?emplacement= : lots + stock de l'emplacement (child_of), emplacement {id, nom}, lu_le. L'app ignore deja les champs inconnus.
- Recette reelle (Odoo local) : connexion 401/200, entrepots WH (67 emplacements internes), catalogue 6 325 articles dont 117 en stock en 6,8 s, RDC refuse 403, PARTIEL doc 4785, COMPLET doc 4786 (220 lignes), renvoi idempotent, deconnexion -> 401. Docs 4785/4786 gardes pour verification. recette_e2e par cle : inchangee.
- A noter : des emplacements internes sans entrepot (MAGASIN DCM, CABINET...) ne sont pas proposes.
<!-- SECTION:NOTES:END -->
