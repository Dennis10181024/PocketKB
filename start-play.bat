@echo off
cd /d "%~dp0"
where node.exe >nul 2>nul
if errorlevel 1 (
  echo [PocketKB] Node.js not found. Please install Node.js LTS from https://nodejs.org/ and run start-play.bat again.
  pause
  exit /b 1
)
node scripts\play-server.js --open %*
if errorlevel 1 pause
