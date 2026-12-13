# Publier une version

**Le plus simple : double-clic sur `publier_sur_github.bat`** (à la racine du projet). Il enregistre les
modifications, les envoie sur GitHub et crée l'étiquette de version (→ APK + Release automatiques).
Il suffit d'avoir augmenté `versionCode` / `versionName` avant.

À la main :

1. Mettre à jour `versionCode` (+1) et `versionName` dans `app/build.gradle.kts`, et ajouter l'entrée dans `CHANGELOG.md`.
2. Android Studio : *Git → Commit* (message « Version 0.x.y : … »), puis *Git → Push*.
3. Créer l'étiquette : *Git → New Tag…* `v0.x.y`, puis *Git → Push* en cochant **Push Tags**.
   GitHub Actions compile alors l'APK et crée la **Release** `v0.x.y` avec `GB-Flash-Player-0.x.y.apk` en pièce jointe.
4. Poster le message Discord (< 2000 caractères) avec l'APK ou le lien de la Release.

## Signature (important)
- Jusqu'à la mise en place de la clé de publication (ci-dessous), les APK sont signés avec la **clé debug** du PC du propriétaire (`%USERPROFILE%\.android\debug.keystore`) : c'est ce qui
  permet aux testeurs de mettre à jour sans désinstaller. **Ne jamais committer de clé.**
- Pour que GitHub signe avec la **même** clé : GitHub → dépôt → *Settings → Secrets and variables → Actions* →
  *New repository secret* `DEBUG_KEYSTORE_BASE64` = contenu de `debug.keystore` encodé en base64
  (PowerShell : `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\debug.keystore")) | Set-Clipboard`).
  Sans ce secret, l'APK de GitHub est signé avec une autre clé : les testeurs devraient désinstaller avant de l'installer.
- APK local : variante **discordRelease** → `app/build/outputs/apk/discord/release/app-discord-release.apk`. Si le nom contient « -unsigned », ne pas le diffuser.

## Clé de publication et rotation (depuis le 13/12)
Les versions diffusées passent de la clé de debug à une **vraie clé de publication**, sans désinstallation grâce à la
**rotation de clé** (`apksigner --lineage`). À faire **une seule fois**, sur le PC du propriétaire :
1. Double-clic sur `outils\signature\1_creer_cle_et_rotation.bat` : copie la clé de debug, crée
   `gbfp-release.jks` (mot de passe tapé sur le PC) et la lignée `gbfp-lineage.bin`, le tout dans
   `%USERPROFILE%\GBFP_cles\` (jamais dans le projet).
2. **Copier ce dossier** sur une clé USB et dans un cloud privé, et garder le mot de passe à part.
3. Double-clic sur `outils\signature\2_secrets_github.bat` : crée les secrets GitHub `RELEASE_KEYSTORE_BASE64`,
   `SIGNING_LINEAGE_BASE64`, `DEBUG_KEYSTORE_BASE64` et `RELEASE_KEYSTORE_PASSWORD` (celui-ci tapé à la main).

Ensuite la CI signe chaque APK avec les deux clés : v1/v2 avec la clé de debug (Android 8 la vérifie encore),
v3 avec la lignée à partir d'Android 9.
- **La clé de debug reste nécessaire** tant que l'appli accepte Android 8 (minSdk 26) : ne jamais la perdre.
- **Ne plus diffuser d'APK compilé sur le PC** (signé avec la clé de debug seule) : sur Android 9 et plus, il ne
  s'installe plus par-dessus une version signée avec la nouvelle clé. Diffuser l'APK de la Release GitHub.
- **Play Store** : à la publication, la clé de publication servira de clé d'importation (Play App Signing).

## Testeurs et dépôt privé
Les Releases d'un dépôt privé ne sont visibles que des **collaborateurs**. Options : inviter les testeurs (*Settings →
Collaborators*, rôle Read), continuer à poster l'APK sur Discord, ou publier les APK dans un dépôt public séparé.

## Google Play
- GitHub Actions produit à chaque compilation **`GB-Flash-Player-<version>-GooglePlay.aab`** (variante `playRelease`,
  sans « Accès à tous les fichiers »), signé avec la clé de publication : il se télécharge sur la page de la
  compilation (*Actions* → la compilation → *Artifacts*). Il n'est jamais joint à la Release publique.
- Play Console, une seule fois : *Signature d'application* → **utiliser sa propre clé** → exporter `gbfp-release.jks`
  avec l'outil PEPK de Google (la Console donne la commande exacte et la clé de chiffrement) → envoyer le fichier .zip.
  Clé d'importation = la même clé. Ainsi les testeurs Android 9+ passent de l'APK Discord à la version Play sans
  désinstaller.
- Chaque version : augmenter `versionCode` (Play refuse un numéro déjà utilisé), télécharger le .aab de la compilation
  de l'étiquette, l'envoyer dans la Play Console.
