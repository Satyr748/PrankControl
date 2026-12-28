@echo off
setlocal
cd /d "%~dp0"
gradle build --no-daemon
if errorlevel 1 goto :error
echo.
echo Fertige Client-Mod: build\libs\prankcontrol-1.21.1-1.2.0.jar
pause
exit /b 0
:error
echo Build fehlgeschlagen. Pruefe die Java-21- und Gradle-Installation.
pause
exit /b 1
