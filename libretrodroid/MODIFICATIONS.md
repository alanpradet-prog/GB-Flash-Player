# LibretroDroid — modifications pour GB Flash Player

Ce dossier contient **LibretroDroid 0.13.0** (© 2019-2025 Filippo Scognamiglio, GNU GPL v3 ou ultérieure,
https://github.com/Swordfish90/LibretroDroid), **modifié en 2026 par AlanPradet pour GB Flash Player**
(première version modifiée publiée le 12 décembre 2026, GB Flash Player 0.9.2). Licence : voir `LICENSE` (GPL v3).

Chaque modification est repérée dans le code par le commentaire `[GB Flash Player]`. Les fichiers modifiés portent
en tête la mention « Modified in 2026 for GB Flash Player ».

## Fichiers modifiés
- `src/main/cpp/audio.cpp`, `audio.h` : rééchantillonneur sinc, limiteur doux, réserve audio agrandie, filtre 11 kHz
  (désactivé en GBA), état du son pour le diagnostic.
- `src/main/cpp/fpssync.cpp`, `fpssync.h` : cadence du cœur corrigée avec la vsync ; lecture pour le diagnostic.
- `src/main/cpp/libretrodroid.cpp`, `libretrodroid.h` : appels protégés avant le chargement du jeu, diagnostic de
  cadence, état du son.
- `src/main/cpp/libretrodroidjni.cpp`, `libretrodroidjni.h` : fonctions JNI du filtre son et de l'état du son.
- `src/main/cpp/shadermanager.cpp`, `shadermanager.h` : shader « Aucun » (pixels bruts), chaînes « Dot + Pixel
  Transparency v1.1 » et « GBA Color + Dot » (réglages de Smalink, une passe à la taille de l'écran).
- `src/main/cpp/CMakeLists.txt` : toujours optimisé, en-têtes standard injectés (NDK récents).
- `src/main/java/com/swordfish/libretrodroid/LibretroDroid.java`, `ShaderConfig.kt`, `GLRetroView.kt` : shaders
  « Aucun », « Dot + Pixel Transparency v1.1 » et « GBA Color + Dot », filtre son, état du son.
- `build.gradle.kts` : module compilé localement dans le projet.

## Fichiers ajoutés
- `src/main/cpp/gbflashplayer_sinc_resampler.h` : rééchantillonneur sinc fenêtré et limiteur.
- `src/main/cpp/gbflashplayer_std_includes.h` : inclusions standard pour les NDK récents.
