# Ideario — backend

Cimientos del backend de Ideario sobre Java 21, Spring Boot, PostgreSQL, Flyway y almacenamiento compatible con S3.

## Requisitos

- JDK 21.
- Docker Desktop con Compose.
- Los puertos locales `5432`, `9000` y `9001` disponibles.

El wrapper descarga Maven 3.9.14; no hace falta una instalación global de Maven.

## Arranque desde cero

Desde esta carpeta:

```powershell
Copy-Item .env.example .env
docker compose pull
docker compose up -d
docker compose ps -a
```

`postgres` y `minio` deben aparecer como `healthy`; `minio-init` debe terminar con código `0`. Este último crea `ideario-proyectos`, le quita cualquier acceso anónimo y verifica que existe.

Para cargar las variables de `.env` en la sesión de PowerShell y ejecutar las verificaciones:

```powershell
Get-Content .env |
    Where-Object { $_ -match '^[^#][^=]*=' } |
    ForEach-Object {
        $name, $value = $_ -split '=', 2
        Set-Item -Path "Env:$name" -Value $value
    }

$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
./mvnw.cmd clean verify
./mvnw.cmd spring-boot:run
```

La salud de la aplicación queda disponible en `http://127.0.0.1:8080/actuator/health`. Swagger UI queda en `http://127.0.0.1:8080/swagger-ui.html`.

Para detener la infraestructura sin borrar sus volúmenes:

```powershell
docker compose down
```

## Servicios locales

| Servicio | Dirección | Persistencia |
|---|---|---|
| PostgreSQL 16.14 | `127.0.0.1:5432` | volumen `postgres_data` |
| MinIO API S3 | `http://127.0.0.1:9000` | volumen `minio_data` |
| MinIO consola | `http://127.0.0.1:9001` | volumen `minio_data` |

Las credenciales de `.env.example` son únicamente valores falsos de desarrollo. `.env` está ignorado por Git. En producción todas las credenciales y orígenes CORS deben llegar mediante variables de entorno.

## Base de datos

Flyway es la única autoridad del esquema. Hibernate está configurado siempre con `ddl-auto: validate`.

- `V1__esquema_inicial.sql`: 17 tablas, claves, restricciones e índices.
- `V2__datos_semilla.sql`: roles, categorías, tipos y geografía mínima.
- `V3__correcciones_auditoria.sql`: nombre del usuario, aprobación de cuenta, borrado lógico de adjuntos y listas como `text[]`.
- `V4__tokens_de_refresco_y_clave_de_categoria.sql`: tabla `refresh_tokens` y columna `categories.slug`.

Los campos obligatorios al enviar un proyecto permanecen nullable en PostgreSQL para permitir borradores incompletos; la transición de estado deberá validarlos en el servicio de dominio.

Las coordenadas y códigos se tomaron del [Marco Geoestadístico Nacional 2025 del DANE](https://geoportal.dane.gov.co/mparcgis/rest/services/Divipola/Serv_DIVIPOLA_MGN_2025/FeatureServer/305): Barranquilla `08001`, Valledupar `20001`, Riohacha `44001` y Santa Marta `47001`.

## Datos de demostración

El perfil `demo` activa un sembrador que carga un administrador, doce autores y
treinta y nueve proyectos repartidos por los ocho estados, con historial,
observaciones, revisiones, consentimientos y adjuntos PDF reales en MinIO. Es
idempotente: si el administrador ya existe, no vuelve a sembrar.

```powershell
./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local,demo"
```

Nunca se activa en producción y no vive en una migración de Flyway.

### Credenciales de demostración

Son valores de desarrollo y no deben existir en ningún despliegue real.

| Cuenta | Correo | Contraseña |
|---|---|---|
| Administradora | `adriana.castro@unimagdalena.edu.co` | `Adm1n.Ideario2026` |
| Autores (los doce) | ver `DatosDemo.AUTORES`, p. ej. `laura.meza@unimagdalena.edu.co` | `Demo.Ideario2026` |

`norelis.brito@uniguajira.edu.co` y `hernan.maestre@unicesar.edu.co` quedan con
la cuenta **pendiente de aprobación**: no pueden iniciar sesión hasta que un
administrador las apruebe, y sirven para ejercitar ese flujo.

## Versiones elegidas

| Componente | Versión |
|---|---|
| Spring Boot | 3.5.16 |
| AWS SDK para Java v2 | 2.49.0 |
| Flyway | 11.7.2, administrado por Spring Boot |
| Testcontainers | 1.21.4, administrado por Spring Boot |
| springdoc-openapi | 2.8.17 |
| PostgreSQL | 16.14-bookworm |
| MinIO OSS | RELEASE.2025-09-07T16-13-09Z |
| MinIO Client | RELEASE.2025-08-13T08-35-41Z |

## Advertencia sobre MinIO OSS

El repositorio de MinIO OSS fue archivado en abril de 2026. Su última imagen oficial publicada tiene vulnerabilidades conocidas que solo fueron corregidas en AIStor o en código fuente sin imagen OSS oficial. Por eso este Compose enlaza MinIO exclusivamente a `127.0.0.1` y se limita a desarrollo local.

Esta imagen no debe desplegarse en producción. Antes de una entrega productiva se debe aprobar una de estas decisiones: construir y mantener internamente la versión OSS corregida, aceptar la licencia de AIStor o elegir otro proveedor S3 compatible. La configuración Java ya permite cambiar proveedor únicamente mediante variables de entorno.

## Decisiones pendientes de producto

- `municipalities.dane_code` se añadió porque la semilla territorial exige conservar el código DIVIPOLA, aunque el E-R lo omitía.
- `attachments.original_name` y `attachments.content_type` se añadieron porque el SDD exige nombre original y tipo real; `stored_name` será la clave interna única del objeto.
- `specific_objectives` y `keywords` se conservan como `TEXT` hasta que se defina el contrato de listas con el frontend.
- El modelo aún no distingue el documento principal de otros adjuntos.
- El consentimiento representa una sola versión vigente por proyecto; no modela reaceptaciones históricas.
- Se asume por ahora que todo coautor referencia un usuario registrado.
- El nombre personal y la aprobación específica de cuentas de profesor siguen sin una definición de persistencia.

## Arrancar el backend en desarrollo

```
backend\dev-server.cmd
```

El script fija Java 21 —el JDK 17 del sistema no compila el proyecto—, carga
`.env` y arranca con los perfiles `local,demo`. Sin `demo` la base queda vacía;
sin `local`, CORS no autoriza al frontend y la documentación OpenAPI se cierra.

PostgreSQL y MinIO se levantan aparte con `docker compose up -d` y tienen
`restart: unless-stopped`, así que se recuperan solos tras un reinicio.


## Administrador de nivel superior

Es el propietario del software: puede revertir la decisión de otro
administrador, cambiar el rol de una cuenta normal y suspenderla. Serán tres
personas y solo tres.

**No es un rol nuevo**, es una marca sobre la cuenta. Un cuarto rol obligaría a
duplicar cada `@PreAuthorize` del sistema para una diferencia de tres
operaciones, y a probar el doble de combinaciones.

### La marca no se concede desde la aplicación

No existe ningún endpoint que la otorgue o la retire, ni siquiera protegido.
Es la decisión de seguridad central: si existiera esa ruta, sería el objetivo
de cualquier ataque contra el sistema. Al no existir, escalar a nivel superior
exige comprometer el servidor, no una sesión.

Se concede **solo con SQL**, ejecutado por quien tiene acceso al servidor.

### Cómo poner los tres propietarios reales

En el perfil `demo` quedan tres sembrados con datos genéricos. Para producción,
con los correos definitivos —que llegarán al implementar el correo SMTP—:

```sql
-- 1. Las tres cuentas deben existir y tener rol ADMINISTRADOR.
--    El disparador tg_users_marca_exige_administrador rechaza la marca si no.
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u, roles r
WHERE u.email IN ('uno@ejemplo.co', 'dos@ejemplo.co', 'tres@ejemplo.co')
  AND r.name = 'ADMINISTRADOR'
ON CONFLICT DO NOTHING;

-- 2. Se marca, dejando constancia de quién y cuándo.
UPDATE users
SET superadmin = TRUE,
    superadmin_granted_by = (SELECT id FROM users WHERE email = 'uno@ejemplo.co'),
    superadmin_granted_at = CURRENT_TIMESTAMP
WHERE email IN ('uno@ejemplo.co', 'dos@ejemplo.co', 'tres@ejemplo.co');

-- 3. Retirar la marca de los sembrados de demostración, si quedaron.
UPDATE users
SET superadmin = FALSE, superadmin_granted_by = NULL, superadmin_granted_at = NULL
WHERE email LIKE '%@ideario.co';
```

Comprobación:

```sql
SELECT email, superadmin_granted_at FROM users WHERE superadmin;
```

Deben salir exactamente tres filas.

### Lo que la base impide por sí sola

- La marca **solo puede existir sobre una cuenta con rol ADMINISTRADOR**. Lo
  garantizan dos disparadores, no el código: uno sobre `users`, aplazado al
  final de la transacción porque en un alta la fila del usuario se escribe
  antes que la del rol; y otro sobre `user_roles`, que impide quitarle el rol a
  una cuenta ya marcada. Sin el segundo bastaría con marcar al administrador y
  degradarlo después.
- Una marca sin fecha de concesión no es representable: no se podría auditar
  desde cuándo alguien tiene el privilegio máximo.

### Suspensión de cuentas

Es distinta de `active`, que es la baja lógica (RN-007). Tiene dos grados:

- `total` — no puede iniciar sesión.
- `envio` — entra y consulta, pero no crea ni envía proyectos. Sirve para
  frenar a quien satura el sistema sin cortarle el acceso a lo suyo.

Una cuenta de nivel superior **no se puede suspender**, ni por otra de su mismo
nivel ni por sí misma. Se comprueba por identidad, no por rol.