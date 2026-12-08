@echo off
rem Run the Campus Lost & Found app
chcp 65001 >nul
cd /d "%~dp0"
if not exist "bin\ui\Main.class" (
    echo.
    echo [ERROR] Not compiled yet. Please run compile.bat first.
    pause
    exit /b 1
)
if exist db.properties copy /y db.properties bin\ >nul
java -Dfile.encoding=UTF-8 -cp "bin;lib/*;resources" ui.Main
if errorlevel 1 pause
