@echo off
chcp 65001 > nul
echo ====================================================
echo    INICIANDO SIMULADOR PRACTICA 04 (JADE MULTIAGENT)
echo ====================================================
cd /d "%~dp0"

if not exist "build\classes\practica04\MainClass.class" (
    echo El proyecto aun no ha sido compilado. Compilando automaticamente...
    call build.bat
)

set "JAVA_CMD=java"
if exist "C:\Program Files\Java\jdk-26.0.2.1\bin\java.exe" (
    set "JAVA_CMD=C:\Program Files\Java\jdk-26.0.2.1\bin\java.exe"
) else if exist "C:\Program Files\Java\jdk-25.0.4.1\bin\java.exe" (
    set "JAVA_CMD=C:\Program Files\Java\jdk-25.0.4.1\bin\java.exe"
) else if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
)

"%JAVA_CMD%" -cp "build\classes;lib\jade.jar;jade.jar" practica04.MainClass

if %errorlevel% neq 0 (
    echo.
    echo Ocurrio un error al ejecutar la aplicacion.
    pause
)
