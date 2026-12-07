@echo off
chcp 65001 >nul
echo ============================================================
echo Dang bien dich du an Quan Ly Khach San (Mo hinh MVC)...
echo ============================================================

if not exist out mkdir out
javac -encoding UTF-8 -cp "lib/*" -sourcepath src -d out src\MainServer.java
if errorlevel 1 (
    echo.
    echo [LOI] Bien dich that bai! Hay kiem tra da cai JDK 17+ chua.
    pause
    exit /b 1
)

echo.
echo Dang khoi dong server tai http://localhost:8080 ...
java -cp "out;lib/*" MainServer
pause
