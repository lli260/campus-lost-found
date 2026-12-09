@echo off
rem 编译并运行测试：单元测试（无需数据库）+ 数据库回归测试（需独立测试库）
chcp 65001 >nul
cd /d "%~dp0"
if not exist bin mkdir bin

echo [1/3] 编译源码与测试...
dir /s /b src\*.java test\*.java > sources.txt
javac -encoding UTF-8 -d bin @sources.txt
if errorlevel 1 (
    echo.
    echo [ERROR] 编译失败
    del sources.txt
    pause
    exit /b 1
)
del sources.txt

echo.
echo [2/3] 运行纯逻辑单元测试...
java -cp "bin;lib/*" UnitTests
if errorlevel 1 (
    echo.
    echo [ERROR] 单元测试未通过
    pause
    exit /b 1
)

echo.
echo [3/3] 数据库回归测试
echo 说明：回归测试只会连接库名包含 test 的数据库，且测试数据会自动清理。
echo 若未配置 -Dcampus.db.url 指向测试库，本步骤会直接提示并跳过。
echo.
java -Dcampus.db.url="jdbc:mysql://localhost:3306/campus_lost_found_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8&useUnicode=true" -cp "bin;lib/*" DbRegressionTest
if errorlevel 1 (
    echo.
    echo [提示] 数据库回归测试未通过或未连接测试库，请查看上方输出。
    pause
    exit /b 1
)

echo.
echo [OK] 全部测试通过
pause
