@echo off
setlocal
set "RENTAL_JAVA="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" set "RENTAL_JAVA=%JAVA_HOME%\bin\java.exe"
if not defined RENTAL_JAVA (
    for /f "delims=" %%J in ('dir /b /ad /o:-d "%ProgramFiles%\Java\jdk-*" 2^>nul') do if not defined RENTAL_JAVA if exist "%ProgramFiles%\Java\%%J\bin\java.exe" set "RENTAL_JAVA=%ProgramFiles%\Java\%%J\bin\java.exe"
)
if not defined RENTAL_JAVA set "RENTAL_JAVA=java"
"%RENTAL_JAVA%" %*
exit /b %ERRORLEVEL%
