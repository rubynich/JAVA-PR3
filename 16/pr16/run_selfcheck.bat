@echo off
chcp 65001 >nul
cd /d "%~dp0"

if exist out rmdir /s /q out
mkdir out

echo Compilation...

javac -encoding UTF-8 -sourcepath src -d out src\ru\edu\pr13\SelfCheck.java

if errorlevel 1 (
  echo Compilation error!
  pause
  exit /b 1
)

echo Compilation successful.
java -cp out ru.edu.pr13.SelfCheck

echo.
echo Finished.
pause