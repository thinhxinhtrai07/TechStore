@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
if not exist dist\TechStore.jar (
  call scripts\build.bat
  if errorlevel 1 (
    pause
    exit /b 1
  )
)
java -cp "dist\TechStore.jar;lib/*;target/lib/*" vn.techstore.Main %*
if errorlevel 1 pause
