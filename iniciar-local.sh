#!/usr/bin/env bash
set -euo pipefail

# ===========================================================================
# Ideario: Arranque automatico local para macOS y Linux
# ===========================================================================
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo ""
echo "============================================================"
echo "  Ideario: Universidad del Magdalena (Arranque local)"
echo "============================================================"
echo ""

for cmd in docker java npm; do
  if ! command -v "$cmd" >/dev/null 2>&1; then
    echo "[ERROR] Falta '$cmd' en PATH. Instala JDK 21, Node.js 22+ y Docker."
    exit 1
  fi
done

JAVA_MAJOR="$(java -version 2>&1 | awk -F '[".]' '/version/ {print $2; exit}')"
if [[ -n "$JAVA_MAJOR" && "$JAVA_MAJOR" -lt 21 ]]; then
  echo "[ERROR] Se requiere Java 21 o superior (detectado Java $JAVA_MAJOR)."
  exit 1
fi

if ! docker info >/dev/null 2>&1; then
  echo "[ERROR] Docker no esta corriendo. Inicia Docker Desktop o el demonio de Docker y reintenta."
  exit 1
fi

if [[ ! -f "$RAIZ/backend/.env" ]]; then
  echo "[1/4] Creando backend/.env desde backend/.env.example..."
  cp "$RAIZ/backend/.env.example" "$RAIZ/backend/.env"
fi

echo "[2/4] Levantando PostgreSQL 16 con Docker Compose (adjuntos en disco local)..."
(cd "$RAIZ/backend" && docker compose up -d)

if [[ ! -d "$RAIZ/frontend/node_modules" ]]; then
  echo "[3/4] Instalando dependencias del frontend (npm ci)..."
  (cd "$RAIZ/frontend" && npm ci)
else
  echo "[3/4] Dependencias del frontend ya instaladas."
fi

BACKEND_PID=""
limpiar() {
  if [[ -n "$BACKEND_PID" ]] && kill -0 "$BACKEND_PID" >/dev/null 2>&1; then
    echo ""
    echo "Deteniendo backend..."
    kill "$BACKEND_PID" >/dev/null 2>&1 || true
  fi
}
trap limpiar EXIT INT TERM

echo "[4/4] Iniciando Backend (puerto 8080, perfiles local,demo)..."
(
  cd "$RAIZ/backend"
  set -a
  # shellcheck disable=SC1091
  source .env
  set +a
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=local,demo
) &
BACKEND_PID=$!

echo ""
echo "============================================================"
echo "  Iniciando Frontend Angular en http://localhost:4200"
echo "  Credenciales demo:"
echo "  - Estudiante:     laura.meza@unimagdalena.edu.co / Demo.Ideario2026"
echo "  - Profesor tutor: marta.villalba@unimagdalena.edu.co / Demo.Ideario2026"
echo "  - Administradora: adriana.castro@unimagdalena.edu.co / Adm1n.Ideario2026"
echo "  Pulsa Ctrl+C para detener ambos servicios."
echo "============================================================"
echo ""

cd "$RAIZ/frontend"
npm start
