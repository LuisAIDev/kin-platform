# KIN — Instalación On-Premise (hospital / IPS)

Guía de despliegue de KIN Medical dentro de la infraestructura del hospital:
PostgreSQL + backend Spring Boot + frontend Next.js, todo detrás de un reverse
proxy con TLS (Caddy). **Sólo el proxy publica puertos (80/443)**; la base de
datos y el backend quedan en redes internas sin exposición al host.

```
                 Internet / LAN
                       │  443 (TLS)
                 ┌─────▼─────┐
                 │   Caddy   │  kin_edge
                 └──┬─────┬──┘
          /api/v1   │     │  /
             ┌──────▼┐  ┌─▼─────────────────┐
             │backend│  │ kin-frontend-medical│
             └───┬───┘  └───────────────────┘
                 │ kin_internal (internal: true)
             ┌───▼────┐
             │postgres│
             └────────┘
```

---

## 1. Requisitos

| Requisito | Mínimo |
|---|---|
| Docker Engine | 24+ |
| Docker Compose | v2 (`docker compose`) |
| CPU / RAM / disco | 2 vCPU / 4 GB RAM / 40 GB disco |
| Puertos | 80/TCP y 443/TCP (y 443/UDP opcional para HTTP/3) |
| DNS | Un hostname que resuelva al servidor (p. ej. `kin.hospital.com`) |
| Licencia | Archivo `license.key` emitido para este servidor |
| Correo (opcional) | Relay SMTP accesible desde el servidor |

> Para una instalación sin dominio público (LAN), usa un hostname interno y la
> CA de Caddy (`tls internal`). Ver §5.

---

## 2. Archivos de la instalación

```
.
├── docker-compose.onpremise.yml
├── .env.onprem.example          # plantilla (se versiona)
├── .env.onprem                  # secretos reales (NO se versiona)
├── config/
│   ├── Caddyfile                # reverse proxy + TLS
│   └── license.key              # licencia (montada :ro)
└── scripts/
    ├── gen-onprem-secrets.ps1   # Windows
    └── gen-onprem-secrets.sh    # Linux
```

---

## 3. Generar secretos y `.env.onprem`

### Windows (PowerShell)

```powershell
powershell -ExecutionPolicy Bypass -File scripts/gen-onprem-secrets.ps1 `
    -PublicHost kin.hospital.com -AdminEmail admin@hospital.com
```

### Linux

```bash
chmod +x scripts/gen-onprem-secrets.sh
./scripts/gen-onprem-secrets.sh kin.hospital.com admin@hospital.com
```

El script crea `.env.onprem` (permisos `600`) y genera:

- `POSTGRES_PASSWORD` — 40 caracteres alfanuméricos.
- `JWT_SECRET` — Base64 de 64 bytes (HS256).
- `KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET` — Base64 de 48 bytes (AES/GCM).
- `KIN_ADMIN_INITIAL_PASSWORD` — contraseña temporal fuerte.

Después **revisa** el archivo antes de arrancar:

```bash
# Linux
$EDITOR .env.onprem
```

Como mínimo confirma:

- `KIN_PUBLIC_HOST` (sin `https://`) y `KIN_PUBLIC_URL` (con `https://`).
- `KIN_TLS_EMAIL` (avisos de expiración del certificado).
- `KIN_ADMIN_EMAIL` y `KIN_ADMIN_INITIAL_PASSWORD` (las usarás en el primer login).
- `APP_MAIL_*` solo si el hospital tiene relay SMTP.
- `KIN_ADMIN_PLATFORM=MEDICAL` (por defecto): el administrador aterriza en la
  interfaz de salud.

> **Nunca** commitees `.env.onprem` (`*.key` y `.env.onprem` están en
> `.gitignore`). Si el archivo se filtra, rota todos los secretos.

---

## 4. Montar la licencia

El backend valida la licencia al arrancar (`fail-fast`). Copia el archivo
**antes** de levantar los contenedores: si no existe, Docker crearía un
directorio en su lugar y el backend no arrancaría.

```powershell
# Windows
New-Item -ItemType Directory -Force config | Out-Null
Copy-Item C:\ruta\license.key config\license.key
```

```bash
# Linux
mkdir -p config
install -m 600 license.key config/license.key
```

Comprueba:

```bash
test -f config/license.key && echo "licencia OK"
```

El contenedor la monta en `/opt/kin/config/license.key:ro`, por lo que no puede
modificarla ni eliminarla.

---

## 5. Dominio y TLS

### Opción A — Dominio público (recomendado)

1. Crea un registro DNS `A`/`AAAA` para `KIN_PUBLIC_HOST` apuntando al servidor.
2. Abre 80/TCP y 443/TCP (y 443/UDP opcional).
3. Caddy obtiene y renueva el certificado automáticamente.

### Opción B — LAN / sin dominio público

Edita `config/Caddyfile`:

1. Cambia el bloque de sitio a `https://kin.hospital.local`.
2. Descomenta `tls internal` al final del bloque.
3. Distribuye la CA de Caddy a los clientes:

```bash
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml \
    exec caddy cat /data/caddy/pki/authorities/local/root.crt > kin-root-ca.crt
```

Instala `kin-root-ca.crt` en el almacén de confianza de los equipos del
hospital. Sin ese paso, el navegador mostrará advertencia de certificado.

---

## 6. Arranque

> El archivo `.env.onprem` **debe** pasarse con `--env-file`: Compose resuelve
> con él las variables obligatorias `${VAR:?mensaje}`.

```bash
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml up -d --build
```

La primera vez compila backend y frontend (puede tardar varios minutos).
PostgreSQL se inicializa con `POSTGRES_PASSWORD`; el backend aplica Flyway y
crea el administrador inicial si la base no tiene ningún `ADMIN`.

Sigue el arranque:

```bash
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml ps
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml logs -f kin-backend
```

Estados esperados: `postgres`, `kin-backend`, `kin-frontend-medical` y `caddy`
en `healthy`/`running`.

---

## 7. Verificación

```bash
# Sustituye el host por KIN_PUBLIC_HOST
curl -fsS https://kin.hospital.com/api/v1/actuator/health
# {"status":"UP"}
```

Si usas la CA interna y aún no la confías, añade `-k` **solo** para la prueba
(inseguro en producción).

Comprueba el flujo completo:

1. Abre `https://kin.hospital.com` → debe cargar KIN Medical.
2. Inicia sesión con `KIN_ADMIN_EMAIL` y `KIN_ADMIN_INITIAL_PASSWORD`.
3. **Cambia la contraseña** desde ajustes (la inicial es temporal).
4. Verifica que PostgreSQL **no** responde desde el host:

```bash
# Debe fallar / no conectar: el puerto 5432 no se publica
nc -vz <servidor> 5432
```

---

## 8. Operación

```bash
# Logs
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml logs -f

# Reiniciar tras cambiar .env.onprem
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml up -d

# Actualizar imágenes (rebuild)
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml up -d --build

# Detener (conserva volúmenes)
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml down
```

### Backup

Los datos viven en los volúmenes `kin_pgdata` y `kin_documents`. Usa los
scripts existentes como referencia:

- `scripts/backup-postgres.ps1` / `.sh`
- `scripts/restore-postgres.ps1` / `.sh`

Respaldar también el volumen de documentos:

```bash
docker run --rm -v kin_documents:/data -v "$PWD":/backup alpine \
    tar czf /backup/kin_documents_$(date +%F).tar.gz -C /data .
```

---

## 9. Seguridad aplicada

- PostgreSQL y backend **sin puertos publicados**; base de datos en red
  `internal: true` (sin salida a Internet).
- Sólo Caddy expone 80/443 (con `cap_drop: ALL` + `NET_BIND_SERVICE`).
- Backend con `read_only: true`, `/tmp` en `tmpfs`, `cap_drop: ALL` y
  `no-new-privileges`.
- Frontend y Caddy sin privilegios añadidos; usuarios no-root.
- Licencia montada `:ro`.
- Secretos obligatorios mediante `${VAR:?}` y validados al arrancar
  (`OnPremiseSecurityValidator` rechaza placeholders y valores de prueba).
- IA saliente apagada por defecto (`KIN_AI_ENABLED=false`).
- Documentos clínicos en volumen persistente, no en el rootfs del contenedor.

---

## 10. Solución de problemas

### El backend aborta con «Configuración ON-PREMISE insegura o incompleta»

El mensaje lista cada variable afectada:

- `JWT_SECRET`: Base64 de ≥ 32 bytes (`openssl rand -base64 64`).
- `POSTGRES_PASSWORD`: ≥ 16 caracteres, distinta de los demás secretos.
- `KIN_HEALTH_TELEMEDICINE_CRYPTO_SECRET`: ≥ 32 caracteres.
- `KIN_LICENSE_PATH`: debe apuntar a un archivo legible (no a un directorio).
- `KIN_ADMIN_EMAIL` + `KIN_ADMIN_INITIAL_PASSWORD`: definir ambos o ninguno
  (ninguno solo si ya existe un ADMIN).

Corrige `.env.onprem` y reinicia.

### `license.key` se creó como directorio

Ocurre si el archivo no existía al hacer `up`. Detén el stack, elimina el
directorio vacío, coloca el archivo real y vuelve a arrancar:

```bash
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml down
rm -rf config/license.key        # solo si es un directorio vacío
install -m 600 license.key config/license.key
docker compose --env-file .env.onprem -f docker-compose.onpremise.yml up -d
```

### Caddy no obtiene el certificado

- El DNS debe resolver al servidor y los puertos 80/443 deben estar abiertos.
- Revisa `docker compose ... logs caddy`.
- En LAN, usa `tls internal` y confía en la CA (§5).

### El administrador no se creó

Solo se crea si **no existe ningún** `ADMIN`. Si ya existe, el bootstrap es
idempotente y no hace nada. Revisa los logs `OnPremiseAdminBootstrap`.

### Cambié `POSTGRES_PASSWORD` y el backend ya no conecta

PostgreSQL aplica `POSTGRES_PASSWORD` **solo al inicializar** el volumen. Si la
base ya existe, rota la contraseña con SQL (`ALTER USER ... PASSWORD ...`) y
actualiza `.env.onprem`; recrear el volumen borra los datos.

---

## 11. Notas de la fase

- `KIN_ADMIN_PLATFORM` (por defecto `MEDICAL`) permite que el administrador
  inicial aterrice en la interfaz de salud. El bootstrap solo se ejecuta con el
  perfil `onprem`.
- La contraseña inicial **no obliga** todavía a cambiarse en el primer login.
  Está documentado como deuda funcional en `kin-docs/DEUDA_TECNICA_TESTS.md`
  (no bloquea la instalación).
