@echo off
chcp 65001 >nul
title GB Flash Player - Secrets GitHub (automatique)
echo Envoi automatique des cles dans les secrets GitHub (rien a taper).
echo.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0secrets_github_auto.ps1"
echo.
pause
