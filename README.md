# GB Flash Player — Android

## ▶ [Get it on Google Play](https://play.google.com/store/apps/details?id=fr.alanpradet.gbflashplayer)

The app is **free**. A new Google Play listing is being set up: the link will work as soon as testing opens there.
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

## Test it and send feedback
Remaining tests for each reader: [docs/TESTS.md](docs/TESTS.md) (in French).
**[Send a test report](https://github.com/alanpradet-prog/GB-Flash-Player/issues/new?template=retour_test.yml)**: what worked, what did not, and the app log.

## Build it yourself
This repository provides the **source code only**: no APK, no signing key. Build the app with Android Studio and sign it
with your own key.

1. **Android Studio** (recent), *File → Open* this folder. JDK 17+, SDK 36, NDK + CMake 3.22.1.
2. Select the **discordRelease** variant (*Build Variants*), then *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.
   The APK is signed with your computer's own debug key.
3. APK: `app/build/outputs/apk/discord/release/app-discord-release.apk`.
   To use your own release key: *Build → Generate Signed App Bundle / APK*.

An APK you build cannot be installed over the official version, because the keys differ. Uninstall the official app
first, after exporting a ZIP backup.

## Contributing
Pull requests are welcome: fork the repository, create a branch, then open a pull request to `main`. Please build and
test before submitting. Any visual change needs a mockup approved by AlanPradet first.
Project rules (in French): [AGENTS.md](AGENTS.md) — build and release notes: [docs/PUBLIER_UNE_VERSION.md](docs/PUBLIER_UNE_VERSION.md).

## Credits
FlashGBX © Lesserkuma (GBxCart RW / Joey Jr protocol, flashcart definitions, game databases) — beggar_socket © tautcony
(ChisFlash) — gb-operator-reverse-engineering (jaames), gbopyrator (N0ciple), wii-gb-operator (GB Operator) —
usb-serial-for-android © mik3y — LibretroDroid © Swordfish90 (modified) — Gambatte, mGBA, Oboe, libretro-common —
No-Intro, Libretro Thumbnails. Thanks to the testers: Binc, Mister Chocos, GBrew (Smalink), Mugen, AP89GP.

Game Boy is a trademark of Nintendo; this project is not affiliated with Nintendo.
