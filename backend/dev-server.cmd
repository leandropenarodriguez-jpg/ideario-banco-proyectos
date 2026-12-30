@echo off
rem ---------------------------------------------------------------------------
rem Arranque del backend para desarrollo.
rem
rem Existe para que el servidor se levante siempre igual, sin depender de que
rem quien lo arranca recuerde fijar el JDK ni exportar el .env a mano. Lo usa
rem la configuracion de preview y tambien sirve para arrancarlo suelto.
rem
rem Perfiles: `local` abre CORS y la documentacion OpenAPI; `demo` siembra los
rem datos de demostracion. Sin `demo` la base queda vacia.
rem ---------------------------------------------------------------------------
setlocal enabledelayedexpansion
cd /d "%~dp0"

rem El proyecto exige Java 21; se busca primero en rutas habituales de JDK 21
rem y, si no, se deduce desde `where java` en PATH.
rem Si JAVA_HOME apunta a un JRE (sin javac.exe), se descarta para buscar un JDK real.
if defined JAVA_HOME if not exist "%JAVA_HOME%\bin\javac.exe" set "JAVA_HOME="
if not defined JAVA_HOME (
    for /d %%D in ("C:\Program Files\Java\jdk-21*" "C:\Program Files\Eclipse Adoptium\jdk-21*" "C:\Program Files\Microsoft\jdk-21*" "C:\Program Files\Amazon Corretto\jdk21*" "C:\Program Files\Zulu\zulu-21*") do (
        if exist "%%~fD\bin\javac.exe" set "JAVA_HOME=%%~fD"
    )
)
if not defined JAVA_HOME (
    for /f "delims=" %%J in ('where javac 2^>nul') do (
        if not defined JAVA_HOME (
            for %%P in ("%%~dpJ..") do if exist "%%~fP\bin\javac.exe" set "JAVA_HOME=%%~fP"
        )
    )
)
if defined JAVA_HOME set "PATH=%JAVA_HOME%\bin;%PATH%"
where java >nul 2>&1
if errorlevel 1 (
    echo [dev-server] No se encontro un JDK. Instala Java 21 o define JAVA_HOME.
    exit /b 1
)

if not exist ".env" (
    echo [dev-server] Falta backend\.env. Copialo de .env.example antes de arrancar.
    exit /b 1
)

rem Carga el .env: se ignoran comentarios y lineas en blanco. Los valores no se
rem imprimen nunca: este archivo contiene credenciales.
for /f "usebackq eol=# tokens=1,* delims==" %%c in (".env") do (
    if not "%%c"=="" if not "%%d"=="" set "%%c=%%d"
)

echo [dev-server] Java: %JAVA_HOME%
echo [dev-server] Perfiles: local,demo

rem Ruta explicita: Windows no busca ejecutables en el directorio actual.
call "%~dp0mvnw.cmd" spring-boot:run -Dspring-boot.run.profiles=local,demo
