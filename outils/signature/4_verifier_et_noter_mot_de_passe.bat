@echo off
chcp 65001 >nul
setlocal EnableExtensions EnableDelayedExpansion
title GB Flash Player - Verifier et noter le mot de passe de la cle
set "KS=%USERPROFILE%\GBFP_cles\gbfp-release.jks"
set "KEYTOOL="
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe" set "KEYTOOL=%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe"
if not defined KEYTOOL for /f "delims=" %%k in ('where keytool 2^>nul') do if not defined KEYTOOL set "KEYTOOL=%%k"
if not defined KEYTOOL (echo [!] keytool introuvable.& goto :fin)
if not exist "%KS%" (echo [!] Cle introuvable : %KS%& goto :fin)
:essai
echo.
set "PW="
set /p "PW=Mot de passe de la cle GB Flash Player : "
if not defined PW goto :fin
"%KEYTOOL%" -list -keystore "%KS%" -storepass "!PW!" >nul 2>&1
if errorlevel 1 (
  echo.
  echo   MAUVAIS mot de passe. Essaie encore ^(Entree sans rien taper pour quitter^).
  goto :essai
)
echo.
echo   BON mot de passe.
set "NOTE=MOTS DE PASSE - A GARDER PRECIEUSEMENT.txt"
for %%D in ("%USERPROFILE%\GBFP_cles") do call :ecrire "%%~D"
for /d %%D in ("%USERPROFILE%\Desktop\Cl*Android") do if exist "%%~D\GBFP_cles" call :ecrire "%%~D\GBFP_cles"
echo.
echo   Le fichier "%NOTE%" est enregistre a cote de la cle.
goto :fin
:ecrire
> "%~1\%NOTE%" (
  echo GB Flash Player - cle de publication
  echo Fichier : gbfp-release.jks
  echo Alias : gbfp
  echo Mot de passe ^(cle et magasin^) : !PW!
  echo Cle de debug : debug.keystore - alias androiddebugkey - mot de passe android
)
echo   Ecrit : %~1\%NOTE%
exit /b
:fin
echo.
pause
