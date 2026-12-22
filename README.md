# GB Flash Player — Android

## ▶ [Télécharger sur Google Play](https://play.google.com/store/apps/details?id=fr.alanpradet.fgbxplayer)

L'application est **gratuite**. Elle est pour l'instant en **test fermé** : le lien ne fonctionne que pour les testeurs
inscrits. Il sera ouvert à tout le monde à la sortie officielle.

Appli Android (téléphone, tablette, **Android TV**) pour **copier, sauvegarder, flasher et jouer** à tes cartouches
**Game Boy, Game Boy Color et Game Boy Advance**, avec un lecteur USB-OTG :
**GBxCart RW**, **BennVenn Joey Jr** (firmware FlashGBX), **ChisFlash Burner**, **Epilogue GB Operator**.

Éditeur : **AlanPradet** — distribué par le Discord « Game Boy - Jeux, Homebrews, Mods ». Licence **GNU GPL v3**.
Composants repris (auteurs, licences, sources) : `app/src/main/assets/licences/NOTICES.txt`, aussi affiché dans
l'appli (À propos → Licences open source).

> **Conditions supplémentaires (article 7 de la GPL v3)** : toute copie ou version modifiée doit garder **en entier**
> les mentions de l'écran À propos (AlanPradet, le Discord, Développement avec Smalink et Mister Chocos, Testeurs,
> crédits et sources), se présenter comme une version modifiée, et porter **un autre nom et un autre logo** que
> « GB Flash Player ». Elle doit aussi garder le **lien vers l'application d'origine sur Google Play**.
> Détails : [CONDITIONS_SUPPLEMENTAIRES.md](CONDITIONS_SUPPLEMENTAIRES.md).

## Fonctions
- Backup ROM + save vérifiés (base No-Intro, sommes de contrôle), écriture de save, flash de ROM sur cartouches flashables.
- Jouer depuis la cartouche (la save revient sur la cartouche après la partie).
- Émulateur intégré (Gambatte, mGBA, Super Game Boy), turbo, états, shaders, palettes.
- Bibliothèque avec jaquettes (grille / liste), test mémoire SRAM/FRAM, journal partageable, sauvegarde ZIP.

État détaillé par lecteur : [docs/LECTEURS.md](docs/LECTEURS.md) — historique : [CHANGELOG.md](CHANGELOG.md).

## Compiler
1. **Android Studio** (récent), *File → Open* ce dossier. JDK 17+, SDK 36, NDK + CMake 3.22.1 (installés automatiquement).
2. Variante **discordRelease** (*Build Variants*), puis *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.
3. APK : `app/build/outputs/apk/discord/release/app-discord-release.apk`.
   La version **Google Play** (variante `playRelease`, fichier `.aab`) est produite et signée par GitHub Actions.

Publier une version : [docs/PUBLIER_UNE_VERSION.md](docs/PUBLIER_UNE_VERSION.md).
Agents IA / reprise du projet : [AGENTS.md](AGENTS.md).

## Crédits
FlashGBX © Lesserkuma (protocole GBxCart RW / Joey Jr, définitions de flashcarts, bases de jeux) — beggar_socket © tautcony
(ChisFlash) — gb-operator-reverse-engineering (jaames), gbopyrator (N0ciple), wii-gb-operator (GB Operator) —
usb-serial-for-android © mik3y — LibretroDroid © Swordfish90 (modifié) — Gambatte, mGBA, Oboe, libretro-common —
No-Intro, Libretro Thumbnails. Merci aux testeurs : Binc, Mister Chocos, GBrew (Smalink), Mugen, AP89GP.
Game Boy est une marque de Nintendo ; ce projet n'est pas affilié à Nintendo.
