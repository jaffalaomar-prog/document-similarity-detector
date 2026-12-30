@echo off
rem Compiles and starts the app. Usage: run.bat [web [port] | chat | report [folder]]
cd /d "%~dp0"
if not exist build mkdir build
javac -encoding UTF-8 -d build src\similarity\*.java || exit /b 1
xcopy /e /i /y /q src\web build\web >nul
java -cp build similarity.Main %*
