@echo off
chcp 65001 >nul
setlocal EnableExtensions
set "DOSSIER=%USERPROFILE%\GBFP_cles"
set "DEBUGKS=%USERPROFILE%\.android\debug.keystore"
title GB Flash Player - Secrets GitHub de la signature
echo ==============================================================
echo   GB Flash Player - Envoyer les cles a GitHub (secrets)
echo ==============================================================
echo.
echo La page des secrets du depot va s'ouvrir. Pour chaque secret : New repository secret,
echo tape le NOM indique, colle (Ctrl+V) la valeur, puis Add secret.
echo.
for %%f in ("%DOSSIER%\gbfp-release.jks" "%DOSSIER%\gbfp-lineage.bin" "%DEBUGKS%") do if not exist %%f (
  echo [!] Fichier manquant : %%~f  ^(lance d'abord 1_creer_cle_et_rotation.bat^)
  goto :fin
)
start "" "https://github.com/alanpradet-prog/GB-Flash-Player/settings/secrets/actions"
echo.
powershell -NoProfile -Command "[Convert]::ToBase64String([IO.File]::ReadAllBytes($env:DOSSIER + '\gbfp-release.jks')) | Set-Clipboard"
echo [1/4] Copie dans le presse-papiers. Nom du secret : RELEASE_KEYSTORE_BASE64
pause
powershell -NoProfile -Command "[Convert]::ToBase64String([IO.File]::ReadAllBytes($env:DOSSIER + '\gbfp-lineage.bin')) | Set-Clipboard"
echo [2/4] Copie dans le presse-papiers. Nom du secret : SIGNING_LINEAGE_BASE64
pause
powershell -NoProfile -Command "[Convert]::ToBase64String([IO.File]::ReadAllBytes($env:DEBUGKS)) | Set-Clipboard"
echo [3/4] Copie dans le presse-papiers. Nom du secret : DEBUG_KEYSTORE_BASE64
echo       (s'il existe deja : Update secret, pour etre sur que c'est bien la cle de ce PC)
pause
powershell -NoProfile -Command "Set-Clipboard -Value ' '"
echo [4/4] Nom du secret : RELEASE_KEYSTORE_PASSWORD
echo       Valeur : TAPE toi-meme le mot de passe de la cle de publication (rien n'est copie).
echo.
echo Termine. Le presse-papiers a ete vide.
:fin
echo.
pause
