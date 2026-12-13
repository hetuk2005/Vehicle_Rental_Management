@echo off
setlocal
pushd "%~dp0"
call tools\java.bat -jar Kilometre.jar
set "RESULT=%ERRORLEVEL%"
if not "%RESULT%"=="0" pause
popd
exit /b %RESULT%
