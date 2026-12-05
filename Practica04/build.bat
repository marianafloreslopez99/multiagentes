@echo off
chcp 65001 > nul
echo ====================================================
echo        COMPILANDO PRACTICA 04 (NETBEANS / JADE)
echo ====================================================
cd /d "%~dp0"

if not exist "build\classes" mkdir "build\classes"

set "JAVAC_CMD=javac"
if exist "C:\Program Files\Java\jdk-26.0.2.1\bin\javac.exe" (
    set "JAVAC_CMD=C:\Program Files\Java\jdk-26.0.2.1\bin\javac.exe"
) else if exist "C:\Program Files\Java\jdk-25.0.4.1\bin\javac.exe" (
    set "JAVAC_CMD=C:\Program Files\Java\jdk-25.0.4.1\bin\javac.exe"
) else if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\javac.exe" set "JAVAC_CMD=%JAVA_HOME%\bin\javac.exe"
)

"%JAVAC_CMD%" -encoding UTF-8 -cp "lib\jade.jar;jade.jar" -d build\classes src\org\jpl7\*.java src\practica04\*.java

if %errorlevel% neq 0 (
    echo.
    echo [ERROR] Ocurrio un error durante la compilacion.
    echo Verifique que JDK este instalado y en la variable PATH.
    pause
    exit /b %errorlevel%
)

echo.
echo [EXITO] Compilacion completada correctamente.
echo Ahora puede ejecutar 'run.bat' o abrir el proyecto en NetBeans.
echo ====================================================
