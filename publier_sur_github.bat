@echo off
chcp 65001 >nul
setlocal EnableExtensions
title GB Flash Player - Publier sur GitHub
cd /d "%~dp0"

echo ==============================================
echo   GB Flash Player - Publication sur GitHub
echo ==============================================
echo.

rem --- Verifications --------------------------------------------------------
where git >nul 2>&1
if errorlevel 1 goto :pas_de_git
git rev-parse --is-inside-work-tree >nul 2>&1
if errorlevel 1 goto :pas_de_depot

rem --- Version lue dans app\build.gradle.kts --------------------------------
set "VERSION="
for /f "usebackq delims=" %%v in (`powershell -NoProfile -Command "(Select-String -Path 'app\build.gradle.kts' -Pattern 'versionName\s*=\s*\x22([^\x22]+)\x22').Matches[0].Groups[1].Value"`) do set "VERSION=%%v"
if not defined VERSION goto :pas_de_version
for /f "tokens=1" %%a in ("%VERSION%") do set "TAG=v%%a"
echo Version du projet : %VERSION%   (etiquette %TAG%)
echo.

rem --- Version deja publiee ? -----------------------------------------------
set "NOUVELLE_VERSION=1"
git rev-parse -q --verify "refs/tags/%TAG%" >nul 2>&1
if errorlevel 1 goto :message
echo [!] La version %TAG% a DEJA ete publiee.
echo     Pour publier une nouvelle version, augmente d'abord versionCode et versionName
echo     dans app\build.gradle.kts (et ajoute une ligne dans CHANGELOG.md).
echo.
choice /c ON /m "Envoyer quand meme le code sur GitHub, sans nouvelle version (O = oui, N = annuler)"
if errorlevel 2 goto :annule
set "NOUVELLE_VERSION=0"

:message
rem --- Message de la modification -------------------------------------------
set "MSG="
set /p "MSG=Description des changements (Entree = Version %VERSION%) : "
if not defined MSG set "MSG=Version %VERSION%"

rem --- Enregistrement local ---------------------------------------------------
echo.
echo [1/3] Enregistrement des modifications...
git add -A
git diff --cached --quiet
if errorlevel 1 (git commit -q -m "%MSG%") else (echo     Aucune modification de fichier a enregistrer.)

rem --- Envoi sur GitHub ------------------------------------------------------
echo [2/3] Envoi sur GitHub (une fenetre de connexion GitHub peut s'ouvrir la 1re fois)...
git push -u origin main
if not errorlevel 1 goto :etiquette

echo.
echo [!] GitHub a refuse l'envoi : sa version est differente de celle de ce PC
echo     (par exemple la toute premiere version mise en ligne par Codex).
choice /c ON /m "Remplacer la version de GitHub par celle de ce PC ? L'ancienne sera gardee sur ce PC (O/N)"
if errorlevel 2 goto :annule
for /f "usebackq delims=" %%d in (`powershell -NoProfile -Command "Get-Date -Format yyyyMMdd-HHmm"`) do set "STAMP=%%d"
git fetch origin
rem Copie de securite gardee SUR CE PC uniquement (rien de plus sur GitHub, qui reste propre)
git branch "sauvegarde-%STAMP%" origin/main
echo     Ancienne version gardee sur ce PC (branche locale sauvegarde-%STAMP%).
git push --force -u origin main
if errorlevel 1 goto :echec

:etiquette
rem --- Etiquette de version = Release + APK automatique ----------------------
if "%NOUVELLE_VERSION%"=="0" goto :fin
echo [3/3] Publication de la version %TAG%...
git tag -a "%TAG%" -m "GB Flash Player %VERSION%"
git push origin "%TAG%"
if errorlevel 1 goto :echec

:fin
echo.
echo ==============================================
echo   Termine !
if "%NOUVELLE_VERSION%"=="1" echo   GitHub compile l'APK (environ 10 minutes) puis cree la Release %TAG%.
echo   Suivi : https://github.com/alanpradet-prog/GB-Flash-Player/actions
echo ==============================================
start "" "https://github.com/alanpradet-prog/GB-Flash-Player/actions"
pause
exit /b 0

:pas_de_git
echo [X] Git n'est pas installe. Installe-le depuis https://git-scm.com puis relance ce fichier.
pause
exit /b 1

:pas_de_depot
echo [X] Ce dossier n'est pas un depot Git. Ce fichier doit rester a la racine du projet.
pause
exit /b 1

:pas_de_version
echo [X] versionName introuvable dans app\build.gradle.kts.
pause
exit /b 1

:annule
echo Annule : rien n'a ete envoye.
pause
exit /b 1

:echec
echo.
echo [X] L'envoi a echoue. Verifie ta connexion internet et ta connexion a GitHub, puis relance.
pause
exit /b 1
