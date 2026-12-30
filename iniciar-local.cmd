@echo off
chcp 65001 >nul
setlocal enabledelayedexpansion
rem ===========================================================================
rem Ideario — Arranque automatico local para Windows (doble clic o terminal)
rem ===========================================================================
set "RAIZ=%~dp0"
if "%RAIZ:~-1%"=="\" set "RAIZ=%RAIZ:~0,-1%"

echo.
echo ============================================================
echo   Ideario - Banco de Proyectos del Caribe - Arranque local
echo ============================================================
echo.

rem 1. Verificar JDK 21 (con compilador javac.exe)
if defined JAVA_HOME if not exist "%JAVA_HOME%\bin\javac.exe" set "JAVA_HOME="
if not defined JAVA_HOME (
    for /d %%D in ("C:\Program Files\Java\jdk-21*" "C:\Program Files\Eclipse Adoptium\jdk-21*" "C:\Program Files\Microsoft\jdk-21*" "C:\Program Files\Amazon Corretto\jdk21*" "C:\Program Files\Zulu\zulu-21*") do (
        if exist "%%~fD\bin\javac.exe" set "JAVA_HOME=%%~fD"
    )
)
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"

where javac >nul 2>&1
if errorlevel 1 (
    echo [ERROR] No se encontro un JDK 21 con compilador ^(javac^). Solo tienes JRE o falta Java 21.
    echo         Instalalo con: winget install --id EclipseAdoptium.Temurin.21.JDK -e
    pause
    exit /b 1
)

rem 2. Verificar Node.js / npm
where npm >nul 2>&1
if errorlevel 1 (
    echo [ERROR] No se encontro npm. Instala Node.js 22+ y vuelve a intentar.
    pause
    exit /b 1
)

rem 3. Verificar Docker y levantar PostgreSQL + Silo S3
where docker >nul 2>&1
if errorlevel 1 (
    echo [ERROR] No se encontro Docker. Instala Docker Desktop y vuelve a intentar.
    pause
    exit /b 1
)

docker info >nul 2>&1
if not errorlevel 1 goto DOCKER_LISTO

if exist "C:\Program Files\Docker\Docker\Docker Desktop.exe" (
    echo [1/4] Iniciando Docker Desktop...
    start "" "C:\Program Files\Docker\Docker\Docker Desktop.exe"
) else (
    echo [ERROR] Docker no esta ejecutandose. Abre Docker Desktop y reintenta.
    pause
    exit /b 1
)

set /a INTENTOS=0
:ESPERAR_DOCKER
docker info >nul 2>&1
if not errorlevel 1 goto DOCKER_LISTO
set /a INTENTOS+=1
if !INTENTOS! GEQ 45 (
    echo [ERROR] Docker no respondio a tiempo. Verifica Docker Desktop y reintenta.
    pause
    exit /b 1
)
timeout /t 3 /nobreak >nul
goto ESPERAR_DOCKER

:DOCKER_LISTO

rem 4. Preparar backend\.env si no existe
if not exist "%RAIZ%\backend\.env" (
    echo [1/4] Creando backend\.env desde backend\.env.example...
    copy /y "%RAIZ%\backend\.env.example" "%RAIZ%\backend\.env" >nul
)

echo [2/4] Levantando PostgreSQL 16 y almacenamiento S3 con Docker Compose...
pushd "%RAIZ%\backend"
docker compose up -d
if errorlevel 1 (
    popd
    echo [ERROR] Fallo docker compose up -d. Revisa que los puertos 5432, 9000 y 9001 esten libres.
    pause
    exit /b 1
)
popd

rem 5. Instalar dependencias del frontend solo si faltan
if exist "%RAIZ%\frontend\node_modules" goto FRONTEND_LISTO
echo [3/4] Instalando dependencias del frontend con npm ci...
pushd "%RAIZ%\frontend"
call npm ci
if errorlevel 1 (
    popd
    echo [ERROR] Fallo npm ci en frontend.
    pause
    exit /b 1
)
popd
goto INICIAR_SERVICIOS

:FRONTEND_LISTO
echo [3/4] Dependencias del frontend ya instaladas.

:INICIAR_SERVICIOS
rem 6. Abrir backend y frontend en ventanas visibles
echo [4/4] Iniciando Backend puerto 8080 y Frontend Angular puerto 4200...
start "Ideario - Backend 8080" /D "%RAIZ%\backend" cmd /k call dev-server.cmd
start "Ideario - Frontend 4200" /D "%RAIZ%\frontend" cmd /k npm start

echo.
echo ============================================================
echo   Todo iniciado. En 20-40 segundos abre en tu navegador:
echo   http://localhost:4200
echo.
echo   Credenciales demo ^(Universidad del Magdalena^):
echo   - Estudiante:     laura.meza@unimagdalena.edu.co / Demo.Ideario2026
echo   - Profesora:      marta.villalba@unimagdalena.edu.co / Demo.Ideario2026
echo   - Administradora: adriana.castro@unimagdalena.edu.co / Adm1n.Ideario2026
echo ============================================================
echo.
pause
