# Captures de revue — StockCollect (feat/v3-compose)

Émulateur MEmu 127.0.0.1:21503, app debug `com.jdcosmetics.stockcollect.debug`. Données **entièrement fictives** (25 articles cosmétiques inventés, codes 1000001…, EAN 2000000000017…, dépôt « DEPOT DEMO CENTRE » / DEMO01, tablette TAB01, URL d'API non routable 192.0.2.10 — aucun appel réel). Date de l'émulateur : 21/10/2026. **Deuxième passe, après correctifs** (build `feat/v3-compose` @ `bdb0bbc`) : l'app debug avait été désinstallée entre-temps, la même base fictive a été repoussée à l'identique.

- **phone** : 800×1280 px à 240 dpi (≈ 533×853 dp, barre de navigation en bas)
- **tablet** : `wm size 1280x800` + `wm density 160` (1280×800 dp, rail de navigation, mises en page à deux volets)
- **light / dark** : mode Clair / Sombre réglé dans les préférences d'apparence de l'app, couleur par défaut Bleu JD

## phone-light

- `phone-light-accueil.png` — Accueil : bandeau « N sessions à envoyer », carte session en cours (pré-commande brouillon), liste « À envoyer à Nirgescom » (dont un envoi échoué), actions
- `phone-light-sessions.png` — Sessions : puces de filtre, liste des 7 sessions (brouillons, clôturées, exportées, envoyée, envoi échoué avec message)
- `phone-light-detail-commande-envoyee.png` — Détail d'une pré-commande clôturée et envoyée (client, n° CMD-…, total indicatif FCFA, pastille Envoyée, lignes avec prix)
- `phone-light-nouvelle-session.png` — Nouvelle session : choix Inventaire / Pré-commande, dépôt hérité du réglage, observations
- `phone-light-saisie-inventaire.png` — Saisie d'un inventaire brouillon (8 lignes, steppers, stock Nirgescom par ligne, caméra noire = émulateur)
- `phone-light-saisie-apres-scan.png` — Saisie inventaire ~0,5-1 s après un scan matériel simulé : ligne surlignée (steppers visibles), badge +1, snackbar « +1 / Annuler », pas d'anneau de focus sur ←
- `phone-light-saisie-commande.png` — Saisie d'une pré-commande brouillon (client + n° dans le bandeau, total indicatif FCFA, prix par ligne)
- `phone-light-saisie-commande-feuille-quantite.png` — Pré-commande : feuille de quantité ouverte après un scan (prix rayon figé, stock, stepper, total, « Ajouter à la commande »)
- `phone-light-cloture-recap.png` — Feuille récapitulative de clôture (avertissement irréversible en ambre, liste des lignes, Continuer / Clôturer)
- `phone-light-fin-session.png` — Fin de session après clôture (récapitulatif avec tampon « Clôturée », envoi Nirgescom seul bouton plein, repli CSV, « Retour à l'accueil »)
- `phone-light-stock.png` — Stock, onglet Mon dépôt (copie hors ligne arrêtée le 21/10 07:30, filtre, quantités, « inconnu », 0)
- `phone-light-reglages.png` — Réglages (connexion réglée, import du catalogue, apparence, à propos)
- `phone-light-apparence.png` — Apparence (thème Système/Clair/Sombre, préréglages de couleur, hex, logo, aperçu)
- `phone-light-import.png` — Import du catalogue (étape 1 catalogue, étape 2 codes-barres secondaires, CSV ou Nirgescom)
- `phone-light-connexion.png` — Connexion et dépôt (adresse, clé masquée, identifiant tablette, dépôt choisi parmi 3 en cache)
- `phone-light-apparence-emeraude.png` — Apparence avec le préréglage Émeraude sélectionné
- `phone-light-accueil-emeraude.png` — Accueil avec la couleur Émeraude (thème personnalisé), base fictive d'origine (3 à envoyer)
- `phone-light-sessions-bas.png` — Sessions défilée : pastilles Envoyée (vert) / Exportée (ardoise) / Pas encore envoyée / Envoi échoué
- `phone-light-sessions-a-envoyer.png` — Sessions ouverte depuis « et 1 autre session » de l'Accueil : filtre À envoyer actif, 3 sessions
- `phone-light-stock-copie-masquee.png` — Stock, dépôt réglé changé (DEMO02) : copie hors ligne masquée, encadré ambre, tout « inconnu »
- `phone-light-saisie-scan-lent-200ms.png` — Saisie après `input text <EAN>` + ~200 ms + Entrée : reste en Saisie, snackbar « Code-barres mal lu »
- `phone-light-saisie-scan-lent-600ms.png` — idem avec ~600 ms avant Entrée

## phone-dark

- `phone-dark-accueil.png` — Accueil : bandeau « N sessions à envoyer », carte session en cours (pré-commande brouillon), liste « À envoyer à Nirgescom » (dont un envoi échoué), actions
- `phone-dark-sessions.png` — Sessions : puces de filtre, liste des 7 sessions (brouillons, clôturées, exportées, envoyée, envoi échoué avec message)
- `phone-dark-detail-commande-envoyee.png` — Détail d'une pré-commande clôturée et envoyée (client, n° CMD-…, total indicatif FCFA, pastille Envoyée, lignes avec prix)
- `phone-dark-nouvelle-session.png` — Nouvelle session : choix Inventaire / Pré-commande, dépôt hérité du réglage, observations
- `phone-dark-saisie-inventaire.png` — Saisie d'un inventaire brouillon (8 lignes, steppers, stock Nirgescom par ligne, caméra noire = émulateur)
- `phone-dark-saisie-apres-scan.png` — Saisie inventaire ~0,5-1 s après un scan matériel simulé : ligne surlignée (steppers visibles), badge +1, snackbar « +1 / Annuler », pas d'anneau de focus sur ←
- `phone-dark-saisie-commande.png` — Saisie d'une pré-commande brouillon (client + n° dans le bandeau, total indicatif FCFA, prix par ligne)
- `phone-dark-saisie-commande-feuille-quantite.png` — Pré-commande : feuille de quantité ouverte après un scan (prix rayon figé, stock, stepper, total, « Ajouter à la commande »)
- `phone-dark-cloture-recap.png` — Feuille récapitulative de clôture (avertissement irréversible en ambre, liste des lignes, Continuer / Clôturer)
- `phone-dark-fin-session.png` — Fin de session après clôture (récapitulatif avec tampon « Clôturée », envoi Nirgescom seul bouton plein, repli CSV, « Retour à l'accueil »)
- `phone-dark-stock.png` — Stock, onglet Mon dépôt (copie hors ligne arrêtée le 21/10 07:30, filtre, quantités, « inconnu », 0)
- `phone-dark-reglages.png` — Réglages (connexion réglée, import du catalogue, apparence, à propos)
- `phone-dark-apparence.png` — Apparence (thème Système/Clair/Sombre, préréglages de couleur, hex, logo, aperçu)
- `phone-dark-import.png` — Import du catalogue (étape 1 catalogue, étape 2 codes-barres secondaires, CSV ou Nirgescom)
- `phone-dark-sessions-bas.png` — Sessions défilée : pastilles de statut en sombre

## tablet-light

- `tablet-light-accueil.png` — Accueil : bandeau « N sessions à envoyer », carte session en cours (pré-commande brouillon), liste « À envoyer à Nirgescom » (dont un envoi échoué), actions
- `tablet-light-sessions.png` — Sessions : puces de filtre, liste des 7 sessions (brouillons, clôturées, exportées, envoyée, envoi échoué avec message)
- `tablet-light-detail-commande-envoyee.png` — Détail d'une pré-commande clôturée et envoyée (client, n° CMD-…, total indicatif FCFA, pastille Envoyée, lignes avec prix)
- `tablet-light-nouvelle-session.png` — Nouvelle session : choix Inventaire / Pré-commande, dépôt hérité du réglage, observations
- `tablet-light-saisie-inventaire.png` — Saisie d'un inventaire brouillon (8 lignes, steppers, stock Nirgescom par ligne, caméra noire = émulateur)
- `tablet-light-saisie-apres-scan.png` — Saisie inventaire ~0,5-1 s après un scan matériel simulé : ligne surlignée (steppers visibles), badge +1, snackbar « +1 / Annuler », pas d'anneau de focus sur ←
- `tablet-light-saisie-commande.png` — Saisie d'une pré-commande brouillon (client + n° dans le bandeau, total indicatif FCFA, prix par ligne)
- `tablet-light-saisie-commande-feuille-quantite.png` — Pré-commande : feuille de quantité ouverte après un scan (prix rayon figé, stock, stepper, total, « Ajouter à la commande »)
- `tablet-light-cloture-recap.png` — Feuille récapitulative de clôture (avertissement irréversible en ambre, liste des lignes, Continuer / Clôturer)
- `tablet-light-fin-session.png` — Fin de session après clôture (récapitulatif avec tampon « Clôturée », envoi Nirgescom seul bouton plein, repli CSV, « Retour à l'accueil »)
- `tablet-light-stock.png` — Stock, onglet Mon dépôt (copie hors ligne arrêtée le 21/10 07:30, filtre, quantités, « inconnu », 0)
- `tablet-light-reglages.png` — Réglages (connexion réglée, import du catalogue, apparence, à propos)
- `tablet-light-apparence.png` — Apparence (thème Système/Clair/Sombre, préréglages de couleur, hex, logo, aperçu)
- `tablet-light-import.png` — Import du catalogue (étape 1 catalogue, étape 2 codes-barres secondaires, CSV ou Nirgescom)
- `tablet-light-sessions-bas.png` — Sessions, volet liste défilé (puces repliées sur deux rangées)

## tablet-dark

- `tablet-dark-accueil.png` — Accueil : bandeau « N sessions à envoyer », carte session en cours (pré-commande brouillon), liste « À envoyer à Nirgescom » (dont un envoi échoué), actions
- `tablet-dark-sessions.png` — Sessions : puces de filtre, liste des 7 sessions (brouillons, clôturées, exportées, envoyée, envoi échoué avec message)
- `tablet-dark-detail-commande-envoyee.png` — Détail d'une pré-commande clôturée et envoyée (client, n° CMD-…, total indicatif FCFA, pastille Envoyée, lignes avec prix)
- `tablet-dark-nouvelle-session.png` — Nouvelle session : choix Inventaire / Pré-commande, dépôt hérité du réglage, observations
- `tablet-dark-saisie-inventaire.png` — Saisie d'un inventaire brouillon (8 lignes, steppers, stock Nirgescom par ligne, caméra noire = émulateur)
- `tablet-dark-saisie-apres-scan.png` — Saisie inventaire ~0,5-1 s après un scan matériel simulé : ligne surlignée (steppers visibles), badge +1, snackbar « +1 / Annuler », pas d'anneau de focus sur ←
- `tablet-dark-saisie-commande.png` — Saisie d'une pré-commande brouillon (client + n° dans le bandeau, total indicatif FCFA, prix par ligne)
- `tablet-dark-saisie-commande-feuille-quantite.png` — Pré-commande : feuille de quantité ouverte après un scan (prix rayon figé, stock, stepper, total, « Ajouter à la commande »)
- `tablet-dark-cloture-recap.png` — Feuille récapitulative de clôture (avertissement irréversible en ambre, liste des lignes, Continuer / Clôturer)
- `tablet-dark-fin-session.png` — Fin de session après clôture (récapitulatif avec tampon « Clôturée », envoi Nirgescom seul bouton plein, repli CSV, « Retour à l'accueil »)
- `tablet-dark-stock.png` — Stock, onglet Mon dépôt (copie hors ligne arrêtée le 21/10 07:30, filtre, quantités, « inconnu », 0)
- `tablet-dark-reglages.png` — Réglages (connexion réglée, import du catalogue, apparence, à propos)
- `tablet-dark-apparence.png` — Apparence (thème Système/Clair/Sombre, préréglages de couleur, hex, logo, aperçu)
- `tablet-dark-import.png` — Import du catalogue (étape 1 catalogue, étape 2 codes-barres secondaires, CSV ou Nirgescom)
- `tablet-dark-sessions-bas.png` — Sessions, volet liste défilé (puces repliées sur deux rangées)

`coquille-phone.png` était déjà présent dans le dossier et n'a pas été produit par cette série.

## Vérification après correctifs

1. **Scan matériel lent — PASS.** `input text 2000000000015` puis Entrée ~200 ms plus tard : la Saisie reste affichée, snackbar « Code-barres mal lu : scannez à nouveau » (`phone-light-saisie-scan-lent-200ms.png`) ; idem à ~600 ms (`phone-light-saisie-scan-lent-600ms.png`) ; texte + Entrée enchaînés : +1 compté. Plus d'anneau de focus gris sur ← (`*-saisie-apres-scan.png`, `*-saisie-commande-feuille-quantite.png`).
2. **Ligne surlignée — PASS.** Cercles − / + blancs sur le surlignage en clair, foncés en sombre (`*-saisie-apres-scan.png`) ; + à 16 dp du bord droit (24 px à 240 dpi) ; lignes de 1–2 lignes avec « Stock N » ; « Stock Nirgescom au 21/10 07:30 » une seule fois au-dessus de la liste.
3. **Quantités au format français — PASS.** « 15 », « 1,5 », « 74,5 unités » en Saisie, « 1 » dans la feuille, « 15 » / « 1,5 » au récapitulatif, « 26 unités » dans le bandeau Détail, « 15 unités » sur l'Accueil, « 2,5 » / « 102 » dans Stock (filtre Mascara vérifié).
4. **Accueil téléphone — PASS.** Carte « Session en cours » en primaryContainer, « À envoyer » à 2 lignes + « et 1 autre session », Nouvelle session / Consulter un article visibles au-dessus de la barre (`phone-light-accueil.png`, `phone-dark-accueil.png`) ; le lien ouvre Sessions filtrée sur À envoyer (`phone-light-sessions-a-envoyer.png`).
5. **Fin de session — PASS.** « Envoyer à Nirgescom » seul bouton plein, « Retour à l'accueil » en bouton texte, tampon vert « ✓ Clôturée » (`*-fin-session.png`) ; encadré de clôture ambre (`*-cloture-recap.png`) ; avis de copie masquée en Stock ambre (`phone-light-stock-copie-masquee.png`).
6. **Pastilles — PASS.** Envoyée vert, Exportée ardoise, distinctes et lisibles en clair et en sombre (`phone-*-sessions-bas.png`, `tablet-*-detail-commande-envoyee.png`).
7. **Logo — PASS.** Tuile blanche, marque couleur du bandeau, en Bleu JD (`*-accueil.png`) et en Émeraude (`phone-light-accueil-emeraude.png`, `phone-light-apparence-emeraude.png`).
8. **Tablette — PASS avec réserve.** Bande au-dessus du rail de la couleur du bandeau (pixel mesuré : #1960A6 en clair, #004883 en sombre) ; volet liste Sessions élargi, puces repliées sur deux rangées sans rognure, ligne méta sur une ligne (`tablet-*-sessions.png`) ; sous-titre pré-commande sur une ligne « Pharmacie du Marché · CMD-…-0001 · Brouillon » (`tablet-*-saisie-commande.png`, idem téléphone). **Réserve** : dans le volet Détail tablette, « N° de pré-commande » ne casse plus mais est **tronqué** en « N° de pré-comman… » (`tablet-*-detail-commande-envoyee.png`) ; en téléphone il tient entier.

### Défauts encore visibles

- **Séparateur en fin de ligne** sur la ligne client · n° hors bandeau : « Pharmacie du Marché · » / « CMD-DEMO01-TAB01-20261021-0001 » sur deux lignes, le point en bout de ligne — carte Session en cours de l'Accueil tablette (`tablet-*-accueil.png`) et lignes de pré-commande du volet Sessions tablette (`tablet-*-sessions*.png`, `tablet-*-detail-commande-envoyee.png`).
- **Message en double sur Stock quand la copie est masquée** : le même texte « Le stock enregistré vient d'un autre dépôt (code DEMO01)… » apparaît à côté de « Mettre à jour » puis répété dans l'encadré ambre (`phone-light-stock-copie-masquee.png`).
- Détail d'une pré-commande **déjà envoyée** : « Renvoyer à Nirgescom » reste le bouton le plus marqué (tonal pleine largeur) alors que l'envoi est fait (`*-detail-commande-envoyee.png`) — à confirmer comme voulu.

## Plantage observé

Aucun : `adb logcat -d -b crash` vide après chacune des quatre séries (le `FinalizerWatchdogDaemon` caméra de la première passe ne s'est pas reproduit).

## Non capturé

- Aperçu caméra réel : la caméra de MEmu ne fournit qu'une image noire.
