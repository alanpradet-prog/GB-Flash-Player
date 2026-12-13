@echo off
chcp 65001 >nul
setlocal EnableExtensions
title GB Flash Player - Comparer avec une autre cle
set "DOSSIER=%USERPROFILE%\GBFP_cles"
echo ==============================================================
echo   Comparer la cle de GB Flash Player avec une autre cle (ex. IPTV)
echo ==============================================================
echo.
echo Ce script n'ecrit et ne modifie RIEN. Il affiche l'empreinte (SHA-256) de chaque cle.
echo Deux cles differentes ont toujours deux empreintes differentes.
echo.
set "KEYTOOL="
if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe" set "KEYTOOL=%ProgramFiles%\Android\Android Studio\jbr\bin\keytool.exe"
if not defined KEYTOOL for /f "delims=" %%k in ('where keytool 2^>nul') do if not defined KEYTOOL set "KEYTOOL=%%k"
if not defined KEYTOOL (
  echo [!] keytool introuvable.
  goto :fin
)
set "AUTRE="
set /p "AUTRE=Fais glisser ici le fichier de la cle IPTV (.jks ou .keystore), puis Entree : "
set "AUTRE=%AUTRE:"=%"
if not exist "%AUTRE%" (
  echo [!] Fichier introuvable : %AUTRE%
  goto :fin
)
echo.
echo --- 1/2  Cle de GB Flash Player : tape son mot de passe puis Entree (rien ne s'affiche pendant la frappe) ---
"%KEYTOOL%" -J-Duser.language=en -list -v -keystore "%DOSSIER%\gbfp-release.jks" > "%TEMP%\gbfp_cle1.txt" 2>&1 <con
type "%TEMP%\gbfp_cle1.txt" | findstr /i /c:"Alias name" /c:"SHA256:" /c:"Owner:" /c:"error" /c:"password"
del "%TEMP%\gbfp_cle1.txt" 2>nul
echo.
echo --- 2/2  Autre cle : %AUTRE% : tape SON mot de passe puis Entree ---
"%KEYTOOL%" -J-Duser.language=en -list -v -keystore "%AUTRE%" > "%TEMP%\gbfp_cle2.txt" 2>&1 <con
type "%TEMP%\gbfp_cle2.txt" | findstr /i /c:"Alias name" /c:"SHA256:" /c:"Owner:" /c:"error" /c:"password"
del "%TEMP%\gbfp_cle2.txt" 2>nul
echo.
echo Compare les lignes SHA256 : si elles sont differentes, ce sont deux cles differentes.
:fin
echo.
pause
