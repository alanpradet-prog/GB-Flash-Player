# AGENTS.md — GB Flash Player (Android)

Ce fichier est la **référence commune pour tout agent IA** (Claude, Codex, Copilot…) ou développeur qui reprend
le projet. Lis-le en entier avant de modifier quoi que ce soit, puis lis `CHANGELOG.md` et `docs/`.

## Le projet en bref
- **GB Flash Player** : appli Android **téléphone + Android TV** (Kotlin, Jetpack Compose).
- Lit / écrit les cartouches **Game Boy, Game Boy Color, Game Boy Advance** via 4 lecteurs USB-OTG :
  **GBxCart RW**, **BennVenn Joey Jr** (firmware FlashGBX), **ChisFlash Burner**, **Epilogue GB Operator**.
- **Émulateur intégré** : LibretroDroid (module local modifié) + cœurs **Gambatte** (GB/GBC) et **mGBA** (GBA, Super Game Boy).
- Éditeur : **AlanPradet** — distribué par le Discord « Game Boy - Jeux, Homebrews, Mods ». Licence **GNU GPL v3**.
- Testeurs principaux : Mister Chocos (Mi Box 4 / Android 9 32 bits, GBxCart v1.3 L1, GB Operator fw 10.x),
  AP89GP (Joey Jr V2++ L16), Mugen, GBrew (Smalink), Binc.

## Règles de travail (demandées par le propriétaire — à respecter)
1. **Si une demande n'est pas claire, demander** au lieu de produire quelque chose « à côté ».
2. **Quand le propriétaire pose une question, répondre sans modifier le code.** On ne code que sur demande.
3. **Ne jamais bloquer les homebrews / reproductions** à cause de l'en-tête (logo, sommes de contrôle) : avertir, pas refuser.
4. **Aucune écriture sur cartouche sans** : sauvegarde préalable de l'existant (`saves/anciennes/`), vérification que
   c'est le bon jeu, puis **relecture + comparaison**.
5. **Ne jamais deviner un protocole d'écriture** : seulement ce qui est documenté (FlashGBX, gbopyrator) ou relevé sur une
   capture USB (`docs/PROTOCOLE_GB_OPERATOR.md`). Une mauvaise commande peut effacer une save.
6. Chaque livraison = **une version** (`versionCode` / `versionName` dans `app/build.gradle.kts`) + une entrée dans
   `CHANGELOG.md` + un message Discord court (< 2000 caractères) pour les testeurs.
7. L'appli doit rester **pilotable à la télécommande** (Android TV) : tout élément interactif doit être focusable
   (`tvFocusPill()`, `tvFocusGlow()` dans `ui/TvFocus.kt`), pas de fenêtre système non pilotable.
8. Textes de l'interface **en français**, clairs pour un non-technicien.
9. Le propriétaire compile lui-même dans Android Studio : livrer du code qui compile (imports, noms exacts).

## Arborescence
```
app/src/main/kotlin/fr/alanpradet/fgbxplayer/
  AppViewModel.kt        état de l'appli, connexion USB, toutes les opérations cartouche (GBX/Joey, CHIS, GBO)
  MainActivity.kt        point d'entrée, retour de l'émulateur
  ui/App.kt              toute l'interface Compose (onglets Cartouche / Bibliothèque / Réglages, dialogues)
  ui/TvFocus.kt          focus visible télécommande       ui/Theme.kt  thème
  emu/EmulatorActivity.kt  émulateur (LibretroDroid), menu, shaders, SGB, turbo, états
  hw/GbxCartRw.kt        protocole LK (FlashGBX) : GBxCart RW + Joey Jr (identifyJoey)
  hw/ChisFlashBurner.kt  protocole beggar_socket       hw/GbOperator.kt  GB Operator (USB bulk, voir docs)
  hw/Flashcart.kt        flash de ROM (profils FlashGBX)   hw/CartInfo.kt  en-têtes, mappers
  hw/SaveMemoryTest.kt   test SRAM/FRAM                hw/UsbLink.kt  port série tamponné
  data/Library.kt  ROM + saves (stockage privé)  data/BoxArt.kt  base No-Intro + jaquettes  data/Prefs.kt  réglages
  data/CustomMeta.kt  nom/jaquette perso   data/Backup.kt  export/import ZIP
app/src/main/assets/       bases db_DMG.json / db_AGB.json (FlashGBX / No-Intro)
app/src/main/jniLibs/<abi>/ cœurs libretro (gambatte, mgba) arm64-v8a + armeabi-v7a (voir CORES_32BITS.md)
libretrodroid/             LibretroDroid 0.13.0 modifié (audio : rééchantillonneur sinc, limiteur, SGB ; shader « Aucun »)
docs/                      protocoles, état des lecteurs, tests, feuille de route, publication
```

## Compiler / publier
- Ouvrir le dossier dans **Android Studio**, variante **release**, *Build → Build APK(s)* →
  `app/build/outputs/apk/release/app-release.apk` (signé avec la clé debug locale, voir `docs/PUBLIER_UNE_VERSION.md`).
- GitHub Actions (`.github/workflows/android.yml`) compile à chaque push et publie l'APK sur une **Release** pour chaque tag `v*`.

## Où en est-on
Voir `docs/LECTEURS.md` (état par lecteur), `docs/FEUILLE_DE_ROUTE.md` (à faire) et `docs/TESTS.md`.
