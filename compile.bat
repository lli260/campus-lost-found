@echo off
rem Compile all Java sources (UTF-8) into bin\
chcp 65001 >nul
cd /d "%~dp0"
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d bin @sources.txt
if errorlevel 1 (
    echo.
    echo [ERROR] Compile failed. Check messages above.
    del sources.txt
    pause
    exit /b 1
)
if exist db.properties copy /y db.properties bin\ >nul
del sources.txt
echo.
echo [OK] Build finished. Run run.bat to start the app.
pause
