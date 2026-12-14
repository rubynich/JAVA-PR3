@echo off
chcp 65001 >nul
cd /d "%~dp0"
if exist out rmdir /s /q out
mkdir out
javac -encoding UTF-8 -d out src\main\java\ru\edu\pr13\*.java
if errorlevel 1 goto end
java -Dfile.encoding=UTF-8 -cp out ru.edu.pr13.SelfCheck
:end
pause
