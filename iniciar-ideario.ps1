# ---------------------------------------------------------------------------
# Levanta Ideario entero y lo deja corriendo, independiente de cualquier sesion
# de terminal o de agente. Pensado para ejecutarse al iniciar sesion en Windows
# mediante la tarea programada "Ideario", y tambien a mano cuando haga falta.
#
# Es idempotente: si algo ya esta arriba, lo respeta y no lo duplica.
# ---------------------------------------------------------------------------
$ErrorActionPreference = 'Continue'
$raiz = Split-Path -Parent $MyInvocation.MyCommand.Path
$registro = Join-Path $raiz 'iniciar-ideario.log'

function Escribir($texto) {
    "$(Get-Date -Format 'yyyy-MM-dd HH:mm:ss')  $texto" | Add-Content -Path $registro -Encoding utf8
}

function PuertoOcupado($puerto) {
    $null -ne (Get-NetTCPConnection -LocalPort $puerto -State Listen -ErrorAction SilentlyContinue)
}

function ProcesoDelPuerto($puerto) {
    $conexion = Get-NetTCPConnection -LocalPort $puerto -State Listen -ErrorAction SilentlyContinue |
        Select-Object -First 1
    if ($null -eq $conexion) { return $null }
    return $conexion.OwningProcess
}

# Que el puerto este ocupado no significa que lo ocupe Ideario. Comprobar solo
# el puerto costo una sesion entera de depuracion el 9-ago: el 4200 lo tenia el
# `ng serve` de otro proyecto, este script lo dio por bueno y el frontend de
# Ideario nunca arranco. El sintoma llego disfrazado de error del backend.
#
# Devuelve 'libre', 'nuestro' o 'ajeno'.
function EstadoDelFrontend {
    $procId = ProcesoDelPuerto 4200
    if ($null -eq $procId) { return 'libre' }

    $proceso = Get-CimInstance Win32_Process -Filter "ProcessId = $procId" -ErrorAction SilentlyContinue
    if ($null -ne $proceso -and $proceso.CommandLine -like "*$raiz*") { return 'nuestro' }
    return 'ajeno'
}

# El backend no siempre expone su linea de comandos, asi que en vez de mirar el
# proceso se le pregunta. `geo/municipios` es publico y es nuestro: si responde,
# quien escucha en el 8080 es Ideario y no otra aplicacion.
function EstadoDelBackend {
    if (-not (PuertoOcupado 8080)) { return 'libre' }
    try {
        Invoke-RestMethod 'http://localhost:8080/api/v1/geo/municipios' -TimeoutSec 5 | Out-Null
        return 'nuestro'
    } catch {
        return 'ajeno'
    }
}

Escribir '--- arranque de Ideario ---'

# 1. Docker Desktop. Los contenedores tienen `restart: unless-stopped`, asi que
#    vuelven solos en cuanto el motor responde; solo hay que asegurarse de que
#    el motor este arriba.
if (-not (Get-Process 'Docker Desktop' -ErrorAction SilentlyContinue)) {
    $docker = 'C:\Program Files\Docker\Docker\Docker Desktop.exe'
    if (Test-Path $docker) {
        Start-Process $docker
        Escribir 'Docker Desktop lanzado'
    } else {
        Escribir 'AVISO: no se encontro Docker Desktop'
    }
}

# El motor tarda en aceptar conexiones aunque el proceso ya exista.
$intentos = 0
while ($intentos -lt 60) {
    docker info *> $null
    if ($LASTEXITCODE -eq 0) { break }
    Start-Sleep -Seconds 5
    $intentos++
}
if ($intentos -ge 60) {
    Escribir 'ERROR: el motor de Docker no respondio; sin base de datos no hay backend'
    exit 1
}
Escribir 'motor de Docker listo'

Push-Location (Join-Path $raiz 'backend')
docker compose up -d *> $null
Escribir 'contenedores arriba (postgres, minio)'
Pop-Location

# 2. Backend. Ventana oculta para que no estorbe, pero es un proceso propio que
#    sobrevive al cierre de cualquier terminal.
switch (EstadoDelBackend) {
    'nuestro' { Escribir 'backend de Ideario ya estaba escuchando en el 8080' }
    'ajeno'   { Escribir 'ERROR: el 8080 lo ocupa OTRA aplicacion. Ideario no arranco. Liberalo y vuelve a ejecutar este script.' }
    default   {
        Start-Process -FilePath 'cmd.exe' `
            -ArgumentList '/c', (Join-Path $raiz 'backend\dev-server.cmd') `
            -WorkingDirectory (Join-Path $raiz 'backend') `
            -WindowStyle Hidden
        Escribir 'backend lanzado'
    }
}

# 3. Frontend.
switch (EstadoDelFrontend) {
    'nuestro' { Escribir 'frontend de Ideario ya estaba escuchando en el 4200' }
    'ajeno'   {
        $procId = ProcesoDelPuerto 4200
        $otro = (Get-CimInstance Win32_Process -Filter "ProcessId = $procId" -ErrorAction SilentlyContinue).CommandLine
        Escribir "ERROR: el 4200 lo ocupa OTRO proyecto, no Ideario. El frontend NO arranco."
        Escribir "       proceso $procId -> $otro"
        Escribir "       detenlo con: Stop-Process -Id $procId -Force"
    }
    default   {
        Start-Process -FilePath 'cmd.exe' `
            -ArgumentList '/c', 'npm start' `
            -WorkingDirectory (Join-Path $raiz 'frontend') `
            -WindowStyle Hidden
        Escribir 'frontend lanzado'
    }
}

Escribir 'arranque completado'
