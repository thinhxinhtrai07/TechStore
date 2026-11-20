@echo off
setlocal
cd /d "%~dp0.."
call scripts\build.bat
if errorlevel 1 exit /b 1
call scripts\test.bat
if errorlevel 1 exit /b 1
java -cp "target\classes;target\test-classes;lib/*;target/lib/*" vn.techstore.SqlServerSmokeTest
