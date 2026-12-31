@echo off
rem Starts the Onimaru test server. Type "stop" in here to turn it off.
setlocal
set "JAVA_HOME=%USERPROFILE%\.jdks\jdk-21.0.13.1+2"
cd /d "%~dp0"
call "%~dp0gradlew.bat" --console=plain -q :demo:runServer
