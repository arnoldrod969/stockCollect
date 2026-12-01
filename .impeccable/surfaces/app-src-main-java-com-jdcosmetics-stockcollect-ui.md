---
version: 1
slug: "app-src-main-java-com-jdcosmetics-stockcollect-ui"
primary_target: "app/src/main/java/com/jdcosmetics/stockcollect/ui"
related_targets: []
---

## Scope

Toute l'app Android StockCollect (Compose), mode Operate. Utilisateurs : magasiniers en inventaire,
rayonnistes en pré-commande, responsable qui règle la tablette. Téléphone et tablette, caméra et
scanner clavier. Maquettes de référence : https://claude.ai/artifact/2YqVLfZmeoTFhXLkXDttNP
(colonne « Material 3 standard » + bandeau de la colonne « Étiquette cosmétique »).

## Direction contract

THESIS: Material 3 joué droit, au niveau des meilleures apps Android, avec un seul geste
identitaire : le bandeau d'en-tête plein dans la couleur de marque choisie par l'utilisateur. Refuse
l'écran gris à accent unique et le tableau de bord de tuiles.

OWN-WORLD: surfaces tonales M3 générées depuis la couleur source (bleu JD #185FA5 par défaut,
personnalisable, clair et sombre) ; Roboto, échelle typographique M3, chiffres tabulaires ; le
bandeau d'en-tête (status bar comprise) en primary plein, texte on-primary, qui porte titre,
contexte (dépôt, statut) et le chiffre clé de l'écran en grand ; états en pastilles tonales
(brouillon ambre, clôturée, envoyée vert, erreur rouge).

STORY: l'opérateur voit d'abord ce qui attend une action (session en cours, sessions à envoyer),
compte sans geste superflu (scan = +1), voit tout ce qui est écarté ou refusé, et envoie à
Nirgescom juste après la clôture.

FIRST VIEWPORT: Accueil — bandeau primary avec logo, « StockCollect », dépôt réglé et le nombre de
sessions à envoyer en grand ; dessous, carte session en cours (Reprendre, bouton plein), carte « À
envoyer » (liste courte + Tout envoyer, tonal), puis Nouvelle session et Consulter un article ;
barre de navigation Accueil / Sessions / Stock / Réglages (rail sur tablette).

FORM: canon Material 3 (standing exit choisi par l'utilisateur), avec le bandeau de l'Étiquette
cosmétique comme seul emprunt. seed:38bd023fb2e1f9cb

Signature interaction : le scan +1 — la ligne remonte en tête, se teinte primary-container et
affiche « +1 » pendant ~1,2 s, vibration courte et bip au même instant, Snackbar « Annuler ».
Motion : ressorts critiquement amortis (dampingRatio 1, stiffness moyenne) par défaut, léger
rebond seulement pour les feuilles lancées au geste ; animateItem pour insertion/retrait ;
interruptible ; « Supprimer les animations » système → fondus courts ou coupe nette.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance
