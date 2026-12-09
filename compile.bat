@echo off
rem 编译全部 Java 源码（UTF-8）到 bin\，并复制资源与内置数据库脚本
chcp 65001 >nul
cd /d "%~dp0"
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -cp "lib/*" -d bin @sources.txt
if errorlevel 1 (
    echo.
    echo [ERROR] 编译失败，请检查上方报错。
    del sources.txt
    pause
    exit /b 1
)
del sources.txt

rem 地图底图与初始化脚本放到类路径根目录
if exist resources\*.jpg copy /y resources\*.jpg bin\ >nul
if exist resources\*.png copy /y resources\*.png bin\ >nul
copy /y sql\schema-h2.sql bin\ >nul
copy /y sql\seed-h2.sql bin\ >nul

echo.
echo [OK] 编译完成。运行 run.bat 启动程序。
echo      数据库为嵌入式 H2，首次运行自动建库，无需安装 MySQL。
pause
