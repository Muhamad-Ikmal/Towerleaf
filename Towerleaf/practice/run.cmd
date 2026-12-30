@echo off
setlocal
cd /d "%~dp0.."
if not exist build\practice mkdir build\practice
if exist "%JAVA_HOME%\bin\javac.exe" set "PATH=%JAVA_HOME%\bin;%PATH%"
where javac >nul 2>nul
if errorlevel 1 if exist "%ProgramFiles%\Android\Android Studio\jbr\bin\javac.exe" set "PATH=%ProgramFiles%\Android\Android Studio\jbr\bin;%PATH%"
javac -encoding UTF-8 -d build\practice app\src\main\java\com\towerleaf\garden\Garden.java practice\TowerLab.java practice\CheckWeek.java
if errorlevel 1 exit /b 1
if /I "%~1"=="check" (
  java -cp build\practice com.towerleaf.garden.CheckWeek
) else (
  java -cp build\practice com.towerleaf.garden.TowerLab
)
