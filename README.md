# GB Flash Player — Android

## ▶ [Get it on Google Play](https://play.google.com/store/apps/details?id=fr.alanpradet.fgbxplayer)

The app is **free**. It is currently in **closed testing**: the link only works for registered testers.
It will open to everyone at the official release.

Android app (phone, tablet, **Android TV**) to **back up, save, flash and play** your **Game Boy, Game Boy Color and
Game Boy Advance** cartridges with a USB-OTG cartridge reader:
**GBxCart RW**, **BennVenn Joey Jr** (FlashGBX firmware), **ChisFlash Burner**, **Epilogue GB Operator**.

The interface is available in **English and French**.

Publisher: **AlanPradet** — distributed by the "Game Boy - Jeux, Homebrews, Mods" Discord. Licensed under the
**GNU GPL v3** ([LICENSE](LICENSE)).
Third-party components (authors, licenses, sources): `app/src/main/assets/licences/NOTICES.txt`, also shown in the app
(About → Open source licenses).

> **Additional terms (section 7 of the GPL v3)**: any copy or modified version must keep the notices of the About
> screen **in full** (AlanPradet, the Discord, development with Smalink and Mister Chocos, testers, credits and
> sources), be presented as a modified version, and use **a different name and a different logo** from
> "GB Flash Player". It must also keep the **link to the original app on Google Play**.
> Full text (in French): [CONDITIONS_SUPPLEMENTAIRES.md](CONDITIONS_SUPPLEMENTAIRES.md).

## Features
- Verified ROM and save backups (No-Intro database, checksums), save writing, ROM flashing on flashable cartridges.
- Play straight from the cartridge (the save goes back to the cartridge after the game).
- Built-in emulator (Gambatte, mGBA, Super Game Boy), fast-forward, save states, shaders, palettes.
- Library with box art (grid / list), SRAM/FRAM memory test, shareable log, ZIP backup.
- Jukebox: listen to the music of your backed-up games.

Support varies by reader. Detailed status: [docs/LECTEURS.md](docs/LECTEURS.md) — history: [CHANGELOG.md](CHANGELOG.md)
(both in French).

## Build
1. **Android Studio** (recent), *File → Open* this folder. JDK 17+, SDK 36, NDK + CMake 3.22.1 (installed automatically).
2. Select the **discordRelease** variant (*Build Variants*), then *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.
3. APK: `app/build/outputs/apk/discord/release/app-discord-release.apk`.
   The **Google Play** version is the `playRelease` variant (`.aab` file).

Publishing a version: [docs/PUBLIER_UNE_VERSION.md](docs/PUBLIER_UNE_VERSION.md).
AI agents / taking over the project: [AGENTS.md](AGENTS.md). Both are in French.

## Credits
FlashGBX © Lesserkuma (GBxCart RW / Joey Jr protocol, flashcart definitions, game databases) — beggar_socket © tautcony
(ChisFlash) — gb-operator-reverse-engineering (jaames), gbopyrator (N0ciple), wii-gb-operator (GB Operator) —
usb-serial-for-android © mik3y — LibretroDroid © Swordfish90 (modified) — Gambatte, mGBA, Oboe, libretro-common —
No-Intro, Libretro Thumbnails. Thanks to the testers: Binc, Mister Chocos, GBrew (Smalink), Mugen, AP89GP.

Game Boy is a trademark of Nintendo; this project is not affiliated with Nintendo.
