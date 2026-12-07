@echo off
setlocal
cd /d "%~dp0backend"
if exist "%~dp0db-config.cmd" call "%~dp0db-config.cmd"
if not exist "target\admin-platform-1.0.0.jar" (
  echo [ERROR] Jar not found. Build first:
  echo     mvn -DskipTests package
  pause
  exit /b 1
)
echo Starting admin-platform on port %SERVER_PORT% ...
java -jar target\admin-platform-1.0.0.jar
pause