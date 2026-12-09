@echo off
rem 编译并运行测试：单元测试 + 数据库回归测试（均使用临时目录下的嵌入式 H2）
chcp 65001 >nul
cd /d "%~dp0"
if not exist bin mkdir bin

echo [1/3] 编译源码与测试...
dir /s /b src\*.java test\*.java > sources.txt
javac -encoding UTF-8 -cp "lib/*" -d bin @sources.txt
if errorlevel 1 (
    echo.
    echo [ERROR] 编译失败
    del sources.txt
    pause
    exit /b 1
)
del sources.txt

rem 初始化脚本需要在 classpath 根目录（DBUtil 通过 /schema-h2.sql 读取）
copy /y sql\schema-h2.sql bin\ >nul
copy /y sql\seed-h2.sql bin\ >nul

set TESTHOME=%TEMP%\campus-lost-found-test

echo.
echo [2/3] 运行纯逻辑单元测试...
java -Dcampus.home="%TESTHOME%" -cp "bin;lib/*" UnitTests
if errorlevel 1 (
    echo.
    echo [ERROR] 单元测试未通过
    pause
    exit /b 1
)

echo.
echo [3/3] 数据库回归测试
java -Dcampus.home="%TESTHOME%" -cp "bin;lib/*" DbRegressionTest
if errorlevel 1 (
    echo.
    echo [提示] 数据库回归测试未通过，请查看上方输出。
    pause
    exit /b 1
)

echo.
echo [OK] 全部测试通过
pause
