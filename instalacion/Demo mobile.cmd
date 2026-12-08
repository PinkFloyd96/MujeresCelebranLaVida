@echo off
setlocal
cd /d "%~dp0..\mobile"
where flutter >nul 2>nul
if errorlevel 1 (
  echo Flutter SDK no esta en PATH. Consulte la guia tecnica.
  pause
  exit /b 1
)
call flutter pub get
if errorlevel 1 goto fin
call flutter run -d chrome
:fin
pause
