@echo off
title Ghost Client
cd /d "%~dp0launcher"
where node >nul 2>nul
if errorlevel 1 (
  echo Necesitas instalar Node.js primero. Se abrira la pagina de descarga.
  echo Instala la version LTS, y luego vuelve a abrir este archivo.
  start https://nodejs.org
  pause
  exit /b
)
if not exist node_modules (
  echo Primera vez: instalando componentes, espera unos minutos...
  call npm install
)
call npm start
