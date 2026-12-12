# Journal de bord

Une entrée par session de travail (la plus récente en haut). But : qu'une autre IA ou une nouvelle conversation
reprenne exactement au bon endroit. Format : date — fait — reste à faire — retours testeurs.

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
