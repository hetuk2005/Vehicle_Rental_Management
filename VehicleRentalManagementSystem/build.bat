@echo off
setlocal
pushd "%~dp0"
call tools\java.bat tools\Build.java %*
set "RESULT=%ERRORLEVEL%"
if not "%RESULT%"=="0" pause
popd
exit /b %RESULT%
