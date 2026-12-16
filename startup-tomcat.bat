@echo off
cd /d "%~dp0apache-tomcat\bin"

rem If an instance is already running on 8095, stop it first (double-click again = restart).
set "OLDPID="
for /f "tokens=5" %%P in ('netstat -ano ^| findstr ":8095" ^| findstr "LISTENING"') do set "OLDPID=%%P"
if not defined OLDPID goto START_TOMCAT
echo [startup-tomcat] Stopping old instance PID=%OLDPID% ...
taskkill /F /PID %OLDPID% >nul 2>&1
set /a WAITCNT=0
:WAIT_PORT
netstat -ano | findstr ":8095" | findstr "LISTENING" >nul 2>&1
if errorlevel 1 goto START_TOMCAT
set /a WAITCNT+=1
if %WAITCNT% GEQ 20 goto START_TOMCAT
ping -n 1 127.0.0.1 >nul
goto WAIT_PORT

:START_TOMCAT
call startup.bat