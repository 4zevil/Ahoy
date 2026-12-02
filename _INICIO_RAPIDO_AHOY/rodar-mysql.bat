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
    pause
    exit /b 1
)

:java_ok
echo ========================================================
echo   AHOY E-COMMERCE - Subindo MySQL via Docker + Servidor
echo   JAVA_HOME: %JAVA_HOME%
echo   Acesse:    http://localhost:8080
echo ========================================================
docker compose up -d
if errorlevel 1 (
    echo [ERRO] Nao foi possivel iniciar o Docker. Abra o Docker Desktop e tente novamente.
    pause
    exit /b 1
)
call "%CD%\mvnw.cmd" spring-boot:run "-Dspring-boot.run.profiles=mysql"
if errorlevel 1 pause
