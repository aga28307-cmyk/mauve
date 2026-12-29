@echo off
title Building Mauve Windows Installer
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-installer.ps1"
if errorlevel 1 (
    echo.
    echo Build failed. See errors above.
    pause
    exit /b 1
)
echo.
pause
