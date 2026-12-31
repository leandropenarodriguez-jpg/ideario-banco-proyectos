# Ideario: Banco y Repositorio de Proyectos · Universidad del Magdalena

Plataforma web full-stack (**Java 21 / Spring Boot 3.5 / PostgreSQL 16 / Flyway** + **Angular 21 / MapLibre GL / Vitest**) para el registro, validación académica por docentes y administración, seguimiento territorial y publicación abierta de los proyectos de intervención de la **Universidad del Magdalena** en las comunidades del Caribe colombiano. En desarrollo local los adjuntos se guardan en disco (`backend/uploads`) y el almacenamiento S3/MinIO queda como perfil opcional.

## Arranque rápido en tu computador

### Requisitos
- **Java (JDK) 21** (el wrapper `./mvnw` descarga Maven automáticamente).
- **Node.js 22+** (incluye `npm`).
- **Docker Desktop** con Docker Compose.
- Puertos locales libres: `4200` (frontend), `8080` (backend) y `5432` (PostgreSQL). Si activas el perfil opcional `s3`, también `9000` y `9001` (MinIO).

### En Windows (un solo clic o terminal)
Haz doble clic en **`iniciar-local.cmd`** o ejecuta desde PowerShell en la raíz del proyecto:
```powershell
.\iniciar-local.cmd
```

### En macOS / Linux
```bash
chmod +x iniciar-local.sh
./iniciar-local.sh
```

El script crea automáticamente `backend/.env` desde `backend/.env.example`, levanta PostgreSQL 16 con Docker Compose (sin exigir MinIO en modo local), instala dependencias del frontend si faltan y arranca el backend con los perfiles `local,demo` junto al servidor de Angular. Si necesitas probar almacenamiento compatible con S3 en local, levanta MinIO con `docker compose --profile s3 up -d` y define `APP_STORAGE_MODE=s3`.

Abre luego en tu navegador:
- **Aplicación web:** `http://localhost:4200`
- **Salud del backend:** `http://localhost:8080/actuator/health`
- **Documentación OpenAPI / Swagger:** `http://localhost:8080/swagger-ui.html`

### Credenciales de demostración (perfil `demo`)

| Perfil | Correo | Contraseña | Alcance |
|---|---|---|---|
| Estudiante | `laura.meza@unimagdalena.edu.co` | `Demo.Ideario2026` | Crea y gestiona solo sus proyectos en 3 pasos, selecciona docente a cargo al registrarse y consulta el repositorio y mapa públicos |
| Profesor tutor | `marta.villalba@unimagdalena.edu.co` | `Demo.Ideario2026` | Crea proyectos propios, ve los proyectos de sus estudiantes asignados (también en el mapa) y evalúa sus entregas con rúbrica académica de 4 criterios |
| Profesor tutor (alterno) | `rafael.zuleta@unimagdalena.edu.co` | `Demo.Ideario2026` | Igual que profesor tutor, asignado a otro grupo de estudiantes de la Universidad del Magdalena |
| Administradora (nivel superior) | `adriana.castro@unimagdalena.edu.co` | `Adm1n.Ideario2026` | Control total del repositorio público (publicación/retiro), registro directo de docentes, cuentas, taxonomía, categorías, auditoría y supervisión global |

## Pruebas y verificación

- **Frontend (Vitest + build de producción):**
  ```bash
  cd frontend
  npm ci
  npx ng test --watch=false
  npm run build
  ```
- **Backend (JUnit 5 + Testcontainers contra PostgreSQL):**
  ```bash
  cd backend
  ./mvnw clean verify
  ```
  *(En Windows: `.\mvnw.cmd clean verify`)*

## Documentación técnica
- [AGENTS.md](AGENTS.md): reglas de ingeniería y arquitectura.
- [DISENO.md](DISENO.md): guía visual e identidad Editorial Caribe.
- [ESTADO_DEL_PROYECTO.md](ESTADO_DEL_PROYECTO.md): bitácora técnica verificada y estado actual.
- [backend/README.md](backend/README.md): detalle de infraestructura, migraciones Flyway (`V1` a `V36`) y perfil `demo`.