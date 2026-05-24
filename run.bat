@echo off
REM ---------------------------------------------------------------------
REM Build and run DARPA Drone Dispatch on Windows.
REM Usage:  double-click run.bat   OR   run.bat from a cmd prompt
REM ---------------------------------------------------------------------

cd /d "%~dp0"

where javac >nul 2>&1
if errorlevel 1 (
  echo ERROR: 'javac' not found. Install Java 11+ (Temurin / Adoptium).
  echo   https://adoptium.net/temurin/releases/
  pause
  exit /b 1
)

if not exist .env (
  echo NOTE: no .env file found -- the program will run but the Grok
  echo       tactical decisions will be skipped.
  echo       To enable Grok: copy .env.example .env  and paste your key.
  echo.
)

echo Compiling...
javac RecursiveMin\*.java
if errorlevel 1 (
  echo Compile failed.
  pause
  exit /b 1
)

echo Running...
java -cp . RecursiveMin.DroneDispatch
pause
