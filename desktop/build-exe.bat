@echo off
setlocal
cd /d "%~dp0"

py -m pip install --upgrade pip
if errorlevel 1 goto :error
py -m pip install -r requirements.txt
if errorlevel 1 goto :error
py -m PyInstaller --noconfirm --clean --onefile --windowed --name PrankControl app.py
if errorlevel 1 goto :error

echo.
echo Fertig! Deine EXE liegt hier:
echo %CD%\dist\PrankControl.exe
pause
exit /b 0

:error
echo.
echo Beim Erstellen der EXE ist ein Fehler aufgetreten.
pause
exit /b 1
