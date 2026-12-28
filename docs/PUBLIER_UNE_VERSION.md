# Compiler et publier

Le dépôt fournit **le code source seulement** (choix d'Alan du 28/12/2026) : pas d'APK, pas de compilation automatique
sur GitHub, aucune clé ni aucun secret. Chacun compile avec Android Studio et signe avec **ses propres clés**.

## Compiler pour soi (tout le monde)
1. Android Studio : *File → Open* le dossier du projet (JDK 17+, SDK 36, NDK et CMake 3.22.1).
2. Variante **discordRelease**, puis *Build → Build APK(s)*. L'APK est signé avec la clé de debug de ce PC : il
   s'installe directement, mais pas par-dessus la version officielle (désinstaller d'abord, après une sauvegarde).
3. Pour signer avec sa propre clé : *Build → Generate Signed App Bundle / APK*.
4. Pour diffuser une version modifiée : autre nom, autre logo, autre `applicationId`. Voir
   [CONDITIONS_SUPPLEMENTAIRES.md](../CONDITIONS_SUPPLEMENTAIRES.md).

## Publier une version officielle (Alan, sur son PC)
1. Claude augmente `versionCode` (Google Play refuse un numéro déjà utilisé) et `versionName`, complète
   `CHANGELOG.md` et met à jour GitHub et le dossier du PC.
2. Alan compile dans Android Studio. Les clés restent sur son PC, hors du projet ; Gradle les utilise si elles y sont :
   - **Google Play** : variante `playRelease`, fichier `.aab`, signé avec la clé d'importation ;
   - **Discord** : variante `discordRelease`, APK signé avec la rotation de clé (mise à jour sans désinstaller).
     À faire avec *Build APK(s)* ou `assembleDiscordRelease`.
3. Alan envoie le `.aab` dans la Play Console. Claude prépare le brouillon et les notes de version.
4. Étiquette `vX.Y.Z` : seulement avec l'accord d'Alan. Elle ne produit plus d'APK.

## Signature (important)
- **Ne jamais envoyer de clé, de mot de passe ou de lignée sur GitHub**, ni dans les fichiers ni dans les secrets.
- Le dossier des clés doit être copié sur une clé USB, avec le mot de passe à part : une clé perdue ne se refait pas.
- La clé de debug d'Alan reste nécessaire pour l'APK Discord tant que l'appli accepte Android 8 (minSdk 26).
- Google Play : l'appli est signée par la **clé créée par Google** (choix du 22/12). Passer de l'APK Discord à la
  version Play demande donc de désinstaller : exporter d'abord le ZIP (Paramètres > Sauvegarde de l'application).

## Proposer une modification
Faire un *fork* du dépôt, une branche, puis une *pull request* vers `main`. Compiler et tester avant l'envoi : il n'y a
plus de compilation automatique. Règles : `AGENTS.md` (maquette validée par Alan pour tout changement visuel).
