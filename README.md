# dental-inventory

Microservicio Spring Boot para gestión de inventario de insumos dentales de la clínica **Dental JC**. Forma parte de un sistema distribuido junto al backend Go y el panel de administración Next.js.

---

## Arquitectura del sistema

```
┌─────────────────────────────────────────────────────┐
│                   dental-app-backend_dental-net      │
│                                                     │
│  ┌──────────────┐    JWT     ┌───────────────────┐  │
│  │  Next.js     │──────────▶│  Go Backend       │  │
│  │  (frontend)  │           │  :8080            │  │
│  │              │──────────▶│  dental-inventory  │  │
│  └──────────────┘    JWT    └───────────────────┘  │
│                                      │              │
│                              ┌───────▼──────┐       │
│                              │  PostgreSQL  │       │
│                              │  :5432       │       │
│                              └──────────────┘       │
└─────────────────────────────────────────────────────┘
```

El frontend obtiene un token JWT del Go backend al hacer login. Ese mismo token se usa para autenticar las peticiones a este microservicio — no hay un sistema de autenticación separado.

---

## Stack

- **Java 21**
- **Spring Boot 4.0.6**
- **Spring Data JPA** — acceso a datos
- **Spring Security** — validación JWT
- **Spring Validation** — validaciones de entrada
- **PostgreSQL** — base de datos compartida con el Go backend
- **JJWT 0.12.3** — librería para parsear y verificar tokens JWT
- **Maven** — gestión de dependencias

---

## Estructura del proyecto

```
src/main/java/com/dentaljc/dental_inventory/
├── controller/
│   └── SupplyController.java      # Endpoints HTTP REST
├── domain/
│   └── Supply.java                # Entidad JPA → tabla supplies
├── exception/
│   ├── GlobalExceptionHandler.java
│   └── ResourceNotFoundException.java
├── repository/
│   └── SupplyRepository.java      # Acceso a datos (JpaRepository)
├── security/
│   ├── JwtFilter.java             # Valida el token en cada petición
│   └── SecurityConfig.java        # Configuración de Spring Security
└── service/
    └── SupplyService.java         # Lógica de negocio
```

---

## Endpoints

Base URL: `/api/supplies/v1`

Todos los endpoints requieren el header:
```
Authorization: Bearer <access_token>
```

| Método | Ruta | Descripción |
|--------|------|-------------|
| `GET` | `/api/supplies/v1` | Lista todos los insumos |
| `GET` | `/api/supplies/v1/{id}` | Obtiene un insumo por ID |
| `POST` | `/api/supplies/v1` | Crea un insumo nuevo |
| `PUT` | `/api/supplies/v1/{id}` | Actualiza un insumo |
| `DELETE` | `/api/supplies/v1/{id}` | Elimina un insumo |
| `GET` | `/api/supplies/v1/critical` | Lista insumos con stock crítico |
| `GET` | `/api/supplies/v1/low-stock/{threshold}` | Lista insumos con stock menor al umbral |

### Cuerpo de creación / actualización

```json
{
  "name": "Guantes de látex",
  "category": "Desechables",
  "stock": 150,
  "minimumStock": 20
}
```

### Respuesta de un insumo

```json
{
  "id": 1,
  "name": "Guantes de látex",
  "category": "Desechables",
  "stock": 150,
  "minimumStock": 20,
  "critical": false
}
```

El campo `critical` se calcula automáticamente: es `true` cuando `stock <= minimumStock`.

### Códigos de respuesta

| Código | Situación |
|--------|-----------|
| `200` | Operación exitosa |
| `400` | Datos inválidos (nombre vacío, stock negativo) |
| `401` | Token ausente, inválido o expirado |
| `404` | Insumo no encontrado |

---

## Variables de entorno

| Variable | Descripción | Requerida |
|----------|-------------|-----------|
| `JWT_SECRET` | Secreto para verificar tokens JWT. Debe coincidir exactamente con el del Go backend. Mínimo 32 caracteres. | Sí en producción |

Si `JWT_SECRET` no está definida, la app usa un fallback de desarrollo. **No usar ese fallback en producción.**

---

## Prerequisitos

- Docker y Docker Compose
- El stack del Go backend corriendo (`dental-app-backend`)

Para desarrollo local también:
- Java 21
- Maven 3.9+

---

## Ejecución

### Con Docker (recomendado)

El Go backend debe estar corriendo primero para que la red `dental-app-backend_dental-net` exista.

```bash
# 1. Construir la imagen
docker build -t dental-inventory:1.0 .

# 2. Correr el contenedor
JWT_SECRET=tu-secreto docker compose up -d
```

En Windows PowerShell:

```powershell
docker build -t dental-inventory:1.0 .
$env:JWT_SECRET = "tu-secreto"
docker compose up -d
```

El microservicio queda disponible en `http://localhost:8081`.

### En local (desarrollo)

```bash
# Exportar el secreto antes de arrancar
export JWT_SECRET=dev-local-secret-change-in-production-min32

./mvnw spring-boot:run
```

Requiere PostgreSQL corriendo en `localhost:5433`. Ajusta `application.properties` si tu configuración es distinta.

---

## Integración con el Go backend

El Go backend es el único que emite tokens JWT. Este microservicio solo los **verifica** — no los genera.

Ambos servicios deben usar el mismo valor en `JWT_SECRET`. En el Go backend ese valor se define en el archivo `.env`:

```
JWT_SECRET=dev-local-secret-change-in-production-min32
```

El token JWT contiene los claims:
- `type`: debe ser `"access"` para pasar la validación
- `user_id`: ID del usuario autenticado
- `exp`: timestamp de expiración (1 hora para access tokens)

Los refresh tokens son rechazados explícitamente por el filtro.

---

## Integración con el frontend Next.js

El frontend guarda el access token en `sessionStorage` con la clave `dental_access_token` después del login. La función `authFetch` de `lib/auth.tsx` agrega el header `Authorization: Bearer <token>` automáticamente.

Para consumir este microservicio desde Next.js, usar `authFetch` directamente con la URL del microservicio — no a través del cliente del Go backend:

```typescript
const INVENTORY_URL = process.env.NEXT_PUBLIC_INVENTORY_URL || "http://localhost:8081";

const res = await authFetch(`${INVENTORY_URL}/api/supplies/v1`, {
  method: "GET",
  headers: { "Content-Type": "application/json" },
});
```

Definir la variable de entorno en `.env.local` del proyecto Next.js:

```
NEXT_PUBLIC_INVENTORY_URL=http://localhost:8081
```

---

## Base de datos

El microservicio se conecta a la misma instancia de PostgreSQL que usa el Go backend. La tabla `supplies` debe crearse manualmente antes del primer arranque:

```sql
CREATE TABLE supplies (
    id            BIGSERIAL PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    category      VARCHAR(255),
    stock         INTEGER NOT NULL DEFAULT 0,
    minimum_stock INTEGER NOT NULL DEFAULT 0,
    critical      BOOLEAN NOT NULL DEFAULT FALSE
);
```

`spring.jpa.hibernate.ddl-auto=validate` verifica que la tabla exista al arrancar pero no la modifica. Cambios al esquema se hacen con SQL directo.

---

## Lógica de negocio

La única regla de negocio activa es el cálculo del estado crítico:

```
critical = (stock <= minimumStock)
```

Se recalcula automáticamente en cada creación y actualización. No se puede modificar directamente desde la API.
