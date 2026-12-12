# Journal de bord

Une entrée par session de travail (la plus récente en haut). But : qu'une autre IA ou une nouvelle conversation
reprenne exactement au bon endroit. Format : date — fait — reste à faire — retours testeurs.

## 12/12/2026 — 0.9.4 : refonte graphique (Claude)
- 0.9.3 compilée et testée par le propriétaire sur la télé (OK).
- Maquette validée : https://claude.ai/artifact/RnHM8A6MLehN1QVxy2TR4E (téléphone portrait / paysage, télé ; écran Musique).
  Choix du propriétaire : fond = **logo du Discord seul**, flouté, étoiles floutées aussi (pas de décor pixel-art).
- Code : `ui/Fond.kt` (fond), `ui/Theme.kt` (verre, police pixel), `ui/App.kt` (fond, titre avec logo, barre à
  4 onglets, onglet Musique « bientôt », cartes en verre, crédits). Ressources : `res/drawable-nodpi/fond_logo_flou.png`,
  `fond_etoiles.png`, `logo_appli.png`, `res/font/silkscreen_regular.ttf`. **Non compilé ici** (pas d'accès aux
  dépôts Maven depuis l'environnement de Claude) : à compiler dans Android Studio.
- **Reste** : compiler / tester la 0.9.4 (téléphone portrait + paysage, télé, thème clair) ; habiller ensuite chaque écran
  comme la maquette (tuiles d'actions, bibliothèque) ; lecteur de musique ; logo sans « Nintendo » pour une V1 publique.

## 12/12/2026 — 0.9.3 : GBA sur le GB Operator (Claude)
- Doc officielle trouvée par le propriétaire : **SDK Epilogue** (epilogue.co/developers) — protocole complet, sessions,
  écriture de save sécurisée, horloge. Résumée dans `docs/PROTOCOLE_GB_OPERATOR.md`.
- Analyse de la capture GBA de Mister Chocos (`session 2.pcapng`, 13 jeux, lecture + « Upload Save ») : codes des saves
  GBA (EEPROM / SRAM / Flash) et signature de la cartouche. **Découverte** : l'octet que l'on croyait « taille de save
  en Ko » est la **taille du jeu** → écriture de save GB/GBC corrigée.
- Code : `hw/GbOperator.kt` (signature, ROM/save GBA, écriture GBA, paramètres corrects, détection SDK en lecture
  seule) et `AppViewModel.kt` (identification, backup ROM/save, flasher la save, jouer + retour de save, test mémoire
  en GBA). Vérifié : `GbOperator.kt` compile (kotlinc + remplaçants USB) et les commandes recalculées pour les 11 jeux
  avec save sont **identiques octet pour octet** à celles de Playback. `AppViewModel.kt` non compilé ici (Android Studio).
- Version **0.9.3 Beta** (versionCode 93), CHANGELOG, LECTEURS, TESTS, FEUILLE_DE_ROUTE à jour. **Pas encore publié.**
- Réponse au propriétaire : Playback copie d'abord la ROM puis joue (même principe que « Jouer depuis la cartouche »).
- **Reste** : compiler + tester la 0.9.3 (GBA et écriture GB corrigée) ; savoir quel firmware a le SDK ; puis passer
  écritures/horloge sur le SDK ; **lecteur de musique** des jeux copiés (à étudier) ; **refonte graphique**.

## 12/12/2026 — Mise en place du dépôt GitHub (Claude)
- Dépôt privé `alanpradet-prog/GB-Flash-Player` : code 0.9.2 complet, `.gitignore` propre, `AGENTS.md`, `CLAUDE.md`,
  `CHANGELOG.md`, `docs/` (protocole GB Operator, lecteurs, tests, feuille de route, publication), GitHub Actions
  (APK + Release par étiquette), `publier_sur_github.bat`. Ancienne version de Codex (même code) remplacée.
- **Reste** : secret `DEBUG_KEYSTORE_BASE64` à ajouter sur GitHub si pas fait ; vérifier que la Release v0.9.2 contient l'APK.

## 09/12/2026 — 0.9.2 : écriture de save sur le GB Operator
- Analyse des captures USB de Mister Chocos (SML3, Wario Land, Pokémon Émeraude, Pokémon Argent) → protocole d'écriture
  de save GB/GBC (`docs/PROTOCOLE_GB_OPERATOR.md`). Ajout : flasher la save, retour de save après une partie, test mémoire.
- **À tester** par les testeurs (jamais essayé sur un vrai GB Operator au moment de l'écriture).
- **Reste** : GBA sur GB Operator (capture « Upload Save » GBA + autres types de save), EEPROM GBA sur GBxCart/Joey,
  horloge MBC3, résultats des sondages Discord (clôture ~20/12/2026).

## 06/12/2026 — 0.8.9 → 0.9.1
- Menu émulateur à la télécommande, journal persistant, À propos lisible, remerciements, message alimentation GB Operator,
  confirmation « Quitter », **Joey Jr** (connexion validée par AP89GP, V2++ firmware L16), bouton « Connecter votre flasher ».
- 5 sondages Discord (GBxCart, Joey Jr, ChisFlash, GB Operator, Box TV), 2 semaines.

## Novembre 2026 — 0.8.5 → 0.8.8
- Voir `CHANGELOG.md`. Points marquants : test mémoire SRAM/FRAM, liste de partage TV, signature release, octets
  parasites GBxCart L1, titre/jaquette GB Operator.
