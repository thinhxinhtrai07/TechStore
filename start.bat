@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
set "TECHSTORE_JAVA="
for /f "delims=" %%J in ('where java.exe 2^>nul') do if not defined TECHSTORE_JAVA set "TECHSTORE_JAVA=%%J"
if not defined TECHSTORE_JAVA if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "TECHSTORE_JAVA=%JAVA_HOME%\bin\java.exe"
if not defined TECHSTORE_JAVA for /f "delims=" %%J in ('powershell.exe -NoProfile -Command "$env:Path=[Environment]::GetEnvironmentVariable('Path','Machine')+';'+[Environment]::GetEnvironmentVariable('Path','User'); (Get-Command java.exe -ErrorAction SilentlyContinue).Source"') do if not defined TECHSTORE_JAVA set "TECHSTORE_JAVA=%%J"
if not defined TECHSTORE_JAVA (
  echo Chua tim thay Java. Hay cai JDK 17 tro len, sau do mo lai start.bat.
  pause
  exit /b 1
)
if not exist dist\TechStore.jar (
  "%TECHSTORE_JAVA%" scripts\Build.java
  if errorlevel 1 (
    pause
    exit /b 1
  )
)
"%TECHSTORE_JAVA%" -cp "dist\TechStore.jar;lib/*;target/lib/*" vn.techstore.Main %*
if errorlevel 1 pause
