@echo off
rem 运行校园失物招领系统（内置 H2 数据库，无需 MySQL）
chcp 65001 >nul
cd /d "%~dp0"
if not exist "bin\ui\Main.class" (
    echo.
    echo [ERROR] 尚未编译，请先运行 compile.bat。
    pause
    exit /b 1
)
java -Dfile.encoding=UTF-8 -cp "bin;lib/*" ui.Main
if errorlevel 1 pause
