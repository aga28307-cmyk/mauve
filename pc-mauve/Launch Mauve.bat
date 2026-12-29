@echo off
title Mauve
cd /d "%~dp0"
where node >nul 2>nul
if errorlevel 1 (
    echo Node.js not found. Please install Node.js 18+ to run Mauve Desktop.
    pause
    exit /b 1
)
node server.mjs --open-app
