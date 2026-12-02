@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0.."

if not exist "%JAVA_HOME%\bin\javac.exe" (
    for /f "delims=" %%D in ('dir /b /ad /o-n "C:\Program Files\Java\jdk*" 2^>nul') do (
        if exist "C:\Program Files\Java\%%D\bin\javac.exe" (
            set "JAVA_HOME=C:\Program Files\Java\%%D"
            goto :java_ok
        )
    )
    for /f "delims=" %%J in ('where javac 2^>nul') do (
        for %%P in ("%%~dpJ..") do set "JAVA_HOME=%%~fP"
        goto :java_ok
    )
    echo [ERRO] JDK 21+ nao encontrado. Instale o Java JDK e tente novamente.
    exit /b 1
)

:java_ok
echo ========================================================
echo   AHOY E-COMMERCE - Executando testes automatizados
echo   JAVA_HOME: %JAVA_HOME%
echo ========================================================
call "%CD%\mvnw.cmd" test
exit /b %errorlevel%
