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
- Les APK sont signés avec la **clé debug** du PC du propriétaire (`%USERPROFILE%\.android\debug.keystore`) : c'est ce qui
  permet aux testeurs de mettre à jour sans désinstaller. **Ne jamais committer de clé.**
- Pour que GitHub signe avec la **même** clé : GitHub → dépôt → *Settings → Secrets and variables → Actions* →
  *New repository secret* `DEBUG_KEYSTORE_BASE64` = contenu de `debug.keystore` encodé en base64
  (PowerShell : `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\debug.keystore")) | Set-Clipboard`).
  Sans ce secret, l'APK de GitHub est signé avec une autre clé : les testeurs devraient désinstaller avant de l'installer.
- APK local : variante **release** → `app/build/outputs/apk/release/app-release.apk`. Si le nom contient « -unsigned », ne pas le diffuser.

## Testeurs et dépôt privé
Les Releases d'un dépôt privé ne sont visibles que des **collaborateurs**. Options : inviter les testeurs (*Settings →
Collaborators*, rôle Read), continuer à poster l'APK sur Discord, ou publier les APK dans un dépôt public séparé.
