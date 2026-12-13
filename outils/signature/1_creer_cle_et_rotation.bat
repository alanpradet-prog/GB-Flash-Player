@echo off
chcp 65001 >nul
setlocal EnableExtensions
set "DOSSIER=%USERPROFILE%\GBFP_cles"
set "DEBUGKS=%USERPROFILE%\.android\debug.keystore"
title GB Flash Player - Creer la cle de publication
echo ==============================================================
echo   GB Flash Player - Cle de publication + rotation (une seule fois)
echo ==============================================================
echo.
echo Ce script :
echo   1. copie ta cle de debug actuelle dans %DOSSIER%
echo   2. cree la vraie cle de publication (gbfp-release.jks) dans ce dossier
echo   3. cree la "lignee" (gbfp-lineage.bin) : elle dit a Android que la nouvelle cle
echo      remplace l'ancienne, pour que tout le monde mette a jour SANS desinstaller.
echo.
echo Les mots de passe se tapent ICI, sur ton PC. Ne les donne jamais dans une conversation.
echo Rien n'est ecrit dans le dossier du projet.
echo.

if not exist "%DEBUGKS%" (
  echo [!] Cle de debug introuvable : %DEBUGKS%
  echo     C'est elle qui signe toutes les versions actuelles. Sans elle, pas de rotation possible.
  goto :fin
)
if exist "%DOSSIER%\gbfp-release.jks" (
  echo [!] Une cle de publication existe deja : %DOSSIER%\gbfp-release.jks
  echo     Le script s'arrete pour ne JAMAIS l'ecraser.
  goto :fin
)

rem --- keytool (Java d'Android Studio) ---
set "KEYTOOL="
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe" set "KEYTOOL=%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe"
if not defined KEYTOOL if exist "%ProgramFiles%\Android\Android Studio\jre\bin\keytool.exe" set "KEYTOOL=%ProgramFiles%\Android\Android Studio\jre\bin\keytool.exe"
if not defined KEYTOOL for /f "delims=" %%k in ('where keytool 2^>nul') do if not defined KEYTOOL set "KEYTOOL=%%k"
if not defined KEYTOOL (
  echo [!] keytool introuvable. Installe Android Studio dans son dossier par defaut.
  goto :fin
)

rem --- apksigner (build-tools le plus recent du SDK) ---
set "SDK=%LOCALAPPDATA%\Android\Sdk"
set "BT="
for /f "delims=" %%d in ('dir /b /ad /o:n "%SDK%\build-tools" 2^>nul') do set "BT=%SDK%\build-tools\%%d"
if not defined BT (
  echo [!] SDK Android introuvable dans %SDK%
  goto :fin
)
set "APKSIGNER=%BT%\apksigner.bat"
if not exist "%APKSIGNER%" (
  echo [!] apksigner introuvable dans %BT%
  goto :fin
)

mkdir "%DOSSIER%" 2>nul
copy /y "%DEBUGKS%" "%DOSSIER%\debug.keystore" >nul
echo [1/3] Copie de la cle de debug : %DOSSIER%\debug.keystore
echo.
echo [2/3] Creation de la cle de publication.
echo       Choisis un mot de passe solide (12 caracteres ou plus) et NOTE-LE sur papier.
echo       keytool va le demander deux fois.
echo.
"%KEYTOOL%" -genkeypair -v -storetype PKCS12 -keystore "%DOSSIER%\gbfp-release.jks" -alias gbfp -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=AlanPradet, O=GB Flash Player, C=FR"
if errorlevel 1 (
  echo [!] La cle n'a pas ete creee.
  goto :fin
)
echo.
echo [3/3] Rotation : ancienne cle (debug) vers nouvelle cle.
echo       apksigner va demander le mot de passe de la NOUVELLE cle (celui que tu viens de choisir).
echo.
call "%APKSIGNER%" rotate --out "%DOSSIER%\gbfp-lineage.bin" --old-signer --ks "%DEBUGKS%" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --new-signer --ks "%DOSSIER%\gbfp-release.jks" --ks-key-alias gbfp
if errorlevel 1 (
  echo [!] La rotation a echoue. La cle est creee mais pas la lignee : relance seulement la rotation
  echo     ou demande de l'aide avant de diffuser un APK.
  goto :fin
)
echo.
call "%APKSIGNER%" lineage --in "%DOSSIER%\gbfp-lineage.bin" --print-certs
echo.
echo ==============================================================
echo   Termine. Dans %DOSSIER% :
echo     debug.keystore      (ancienne cle : TOUJOURS necessaire)
echo     gbfp-release.jks    (nouvelle cle)
echo     gbfp-lineage.bin    (lignee de rotation)
echo.
echo   A FAIRE MAINTENANT : copie ce dossier sur une cle USB ET dans un cloud prive.
echo   Garde le mot de passe a part (papier ou gestionnaire de mots de passe).
echo   Ensuite : lance 2_secrets_github.bat
echo ==============================================================
:fin
echo.
pause
