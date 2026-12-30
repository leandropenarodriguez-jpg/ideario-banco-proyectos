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

rem El proyecto exige Java 21; el JDK por defecto del sistema es el 17 y no
rem compila. Se prefiere el 21 cuando esta instalado.
if exist "C:\Program Files\Java\jdk-21\bin\java.exe" (
    set "JAVA_HOME=C:\Program Files\Java\jdk-21"
)
if not defined JAVA_HOME (
    echo [dev-server] No se encontro un JDK. Instala Java 21 o define JAVA_HOME.
    exit /b 1
)
set "PATH=%JAVA_HOME%\bin;%PATH%"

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
