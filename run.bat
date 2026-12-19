@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"
echo [AlgoVerse] Compiling Java sources...
if exist out rmdir /s /q out
mkdir out
dir /s /b src\main\java\*.java > sources.txt
javac -encoding UTF-8 --release 17 -d out @sources.txt
del sources.txt
if errorlevel 1 (
    echo [ERROR] Compilation failed.
    pause
    exit /b 1
)
xcopy /E /I /Y src\main\resources\web out\web > nul
echo [AlgoVerse] Launching server on http://localhost:8080 ...
java -cp out com.algoverse.Main 8080
