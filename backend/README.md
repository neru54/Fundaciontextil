# Backend Textil Circular – Microservicios Spring Boot

Backend de la app Android **Textil Circular**: un **API Gateway** y dos microservicios independientes. Cada microservicio tiene su propia base de datos y sigue la arquitectura **Controller → Service → Repository → Model**.

| Servicio | Puerto | Responsabilidad | Swagger |
|---|---|---|---|
| `gateway-service` | **8080** | Punto de entrada único de la app; enruta a cada microservicio | http://localhost:8080/swagger-ui.html (ambas APIs) |
| `usuarios-service` | 8081 | Registro, login y perfil de socias | http://localhost:8081/swagger-ui.html |
| `catalogo-service` | 8082 | Prendas del catálogo (CRUD, búsqueda, fotos) | http://localhost:8082/swagger-ui.html |
| `textil-common` | — | Librería compartida (no es un servicio): arranque, errores de la API (`ErrorDeNegocio` + manejador común), validación del token JWT y Swagger | — |

```
                                ┌─ /api/usuarios/**  ─▶ usuarios-service (8081) ──▶ H2 usuarios-db
App Android ──▶ API Gateway ────┤                              ▲
                  (8080)        └─ /api/productos/** ─▶ catalogo-service (8082) ──▶ H2 catalogo-db
                                                               │
                                                               └─ RestClient: valida la socia al publicar
```

La app **solo conoce el gateway** (puerto 8080). El gateway decide a qué microservicio va cada petición según la ruta, así los puertos internos pueden cambiar sin tocar la app.

**Tecnologías:** Java 17 · Spring Boot 4.0.6 · Spring Cloud Gateway (2025.1.1) · Spring Web MVC · Spring Data JPA · Bean Validation · H2 (o MySQL) · Lombok · springdoc-openapi (Swagger) · BCrypt · JUnit 5 + Mockito.

## API Gateway

Configurado en [`gateway-service/src/main/resources/application.yml`](gateway-service/src/main/resources/application.yml):

| Ruta en el gateway | Se envía a |
|---|---|
| `/api/usuarios`, `/api/usuarios/**` | `usuarios-service` (http://localhost:8081) |
| `/api/productos`, `/api/productos/**` | `catalogo-service` (http://localhost:8082) |
| `/usuarios-service/v3/api-docs`, `/catalogo-service/v3/api-docs` | Documentación OpenAPI de cada servicio (Swagger unificado) |

- Cada petición enrutada lleva el header `X-Request-Source: gateway-service`.
- Las URLs de los microservicios se pueden cambiar con las variables de entorno `USUARIOS_SERVICE_URL` y `CATALOGO_SERVICE_URL`.
- Rutas configuradas: http://localhost:8080/actuator/gateway/routes · Estado: http://localhost:8080/actuator/health

## Estructura de cada microservicio

```
src/main/java/com/textilcircular/<servicio>/
├── controller/   Endpoints REST (@RestController) documentados con Swagger
├── service/      Lógica de negocio (@Service, @Transactional)
├── repository/   Acceso a datos (JpaRepository)
├── model/        Entidades JPA (@Entity)
├── dto/          Objetos de entrada/salida (con validaciones)
├── exception/    ManejadorGlobal (@RestControllerAdvice) y excepciones
├── validation/   (usuarios) Validador de RUT chileno
├── client/       (catálogo) Cliente HTTP hacia usuarios-service
└── config/       Swagger, BCrypt y carga de datos de ejemplo
```

Los nombres de los campos JSON son **los mismos de los modelos de la app** (`Partner` y `Product`), así se pueden mapear directo con Retrofit + Gson.

## Cómo ejecutar

Requisitos: JDK 17 o superior y Maven (o abrir la carpeta `backend` en IntelliJ / VS Code / STS).

```bash
cd backend
mvn clean package
```

Luego, en tres terminales (en este orden):

```bash
java -jar usuarios-service/target/usuarios-service-0.0.1-SNAPSHOT.jar
```

```bash
java -jar catalogo-service/target/catalogo-service-0.0.1-SNAPSHOT.jar
```

```bash
java -jar gateway-service/target/gateway-service-0.0.1-SNAPSHOT.jar
```

Todas las pruebas se pueden hacer contra el gateway: `http://localhost:8080/api/...`.

Por defecto usan **H2 en archivo** (`./data/`), así que no hay que instalar ninguna base de datos. Consola H2: `http://localhost:8081/h2-console` (JDBC URL `jdbc:h2:file:./data/usuarios-db`, usuario `sa`, sin contraseña).

Para usar **MySQL**, se activa el perfil `mysql` (crea las bases `textil_usuarios` y `textil_catalogo`):

```bash
java -jar usuarios-service/target/usuarios-service-0.0.1-SNAPSHOT.jar --spring.profiles.active=mysql
```

Por defecto se conecta a `localhost:3306` con el usuario `root`. Se puede cambiar con las variables de entorno `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`.

**Datos de ejemplo:** al iniciar por primera vez se cargan las 3 socias y las 6 prendas de `SampleData.kt`, cada prenda con su foto (fotos libres de Unsplash en `catalogo-service/src/main/resources/seed-images/`, créditos en `CREDITOS.md`). Solo se cargan si la base está vacía.
Cuenta demo: `valentina@textilcircular.cl` / `telar2026`. En el perfil `prod` no se cargan (ver abajo).

## Despliegue en AWS (perfil `prod`)

1. **Base de datos:** crear una instancia RDS MySQL **sin acceso público** y, desde la EC2, ejecutar una vez `sudo bash deploy/setup-db.sh <endpoint-rds>` (pide la contraseña maestra por teclado). Crea `textil_usuarios` y `textil_catalogo`, cada una con su propio usuario y una contraseña aleatoria que se genera en la EC2 y queda solo en `/etc/textil/*.env`. También genera el `JWT_SECRET` compartido (si ya existía, lo conserva) y deja todas las variables del perfil `prod` de la tabla de abajo. Antes, preparar la EC2 con `sudo bash deploy/setup-ec2.sh`.
2. **Red:** solo el gateway (8080) debe ser accesible desde internet. `usuarios-service` (8081) y `catalogo-service` (8082) solo aceptan tráfico desde dentro de la VPC, y el security group de RDS (3306) solo desde las instancias del backend.
3. **Arranque:** cada servicio con `SPRING_PROFILES_ACTIVE=prod` y sus variables:

| Variable | usuarios | catálogo | gateway | Ejemplo |
|---|:-:|:-:|:-:|---|
| `SPRING_PROFILES_ACTIVE` | ✔ | ✔ | ✔ | `prod` |
| `DB_URL` | ✔ | ✔ | | `jdbc:mysql://<endpoint-rds>:3306/textil_usuarios?sslMode=REQUIRED&connectionTimeZone=America/Santiago` |
| `DB_USERNAME` / `DB_PASSWORD` | ✔ | ✔ | | `usuarios_app` / *(la del script)* |
| `USUARIOS_SERVICE_URL` | | ✔ | ✔ | `http://<ip-privada-usuarios>:8081` |
| `CATALOGO_SERVICE_URL` | ✔ | | ✔ | `http://<ip-privada-catalogo>:8082` |
| `SEED_DEMO_DATA` | opcional | opcional | | `true` solo para una demo (crea la cuenta demo con contraseña conocida) |
| `JWT_SECRET` | ✔ | ✔ | | El **mismo** valor aleatorio en ambos (mín. 32 caracteres) |
| `APP_TIMEZONE` | opcional | opcional | | `America/Santiago` (por defecto) |

Las variables marcadas con ✔ no tienen valor por defecto en el perfil `prod`: si falta alguna, el servicio **no arranca** y el log muestra el error de Spring al resolverla (por ejemplo, sin `DB_URL`: `'url' must start with "jdbc"`). Es a propósito: sin el perfil `prod` usaría H2 en el disco de la instancia y los datos se perderían.

**Esquema de la base (Flyway):** las tablas se crean y cambian con los scripts versionados de `src/main/resources/db/migration` (`V1__…`, `V2__…`), que Flyway aplica una sola vez por base al arrancar y registra en `flyway_schema_history`. Hibernate solo valida (`ddl-auto: validate`). Para cambiar el esquema: agregar un script `V<n+1>__descripcion.sql`, nunca editar uno ya aplicado.

**Health check** para el Load Balancer o Elastic Beanstalk: `GET /actuator/health` en cada servicio (responde `{"status":"UP"}` y comprueba la conexión a la base de datos).

**Tests:** `mvn test` (45 tests: services, reglas de dueña, token JWT, datos de ejemplo, validación de fotos, búsqueda y migración de esquema).

## Endpoints

**Autenticación:** `login` y `registro` devuelven los datos de la socia más un `token` (JWT, 7 días). Las rutas marcadas con 🔒 exigen el header `Authorization: Bearer <token>` y que el recurso sea de la socia del token: sin token o con token vencido responden **401**; con el token de otra socia, **403**. Ambos servicios validan el token con el mismo secreto (`JWT_SECRET`). En Swagger, botón **Authorize**.

### usuarios-service (`/api/usuarios`)

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| POST | `/registro` | Registrar socia | 201, 400 (por campo), 409 (correo/RUT duplicado) |
| POST | `/login` | Iniciar sesión (devuelve el token) | 200, 401 |
| GET 🔒 | `/{id}` | Perfil propio (también lo consulta catalogo-service reenviando el token) | 200, 401, 403, 404 |
| PUT 🔒 | `/{id}` | Editar perfil propio (también actualiza nombre y comuna en sus prendas) | 200, 400, 401, 403, 409 |
| DELETE 🔒 | `/{id}` | Eliminar cuenta propia (primero elimina sus prendas del catálogo; si el catálogo no responde, no elimina nada) | 204, 401, 403, 503 |

No hay listado de socias: expondría RUT, correo y teléfono de todas.

Ejemplo de registro:

```json
POST /api/usuarios/registro
{
  "name": "Ana Rojas",
  "rut": "12.345.678-5",
  "email": "ana@correo.cl",
  "phone": "+56 9 8765 4321",
  "comuna": "Recoleta",
  "workshopName": "Taller Hilos del Norte",
  "password": "costura2026"
}
```

Respuesta (nunca incluye la contraseña; se guarda con hash BCrypt):

```json
{ "id": 4, "name": "Ana Rojas", "rut": "12345678-5", "email": "ana@correo.cl",
  "phone": "+56987654321", "comuna": "Recoleta", "workshopName": "Taller Hilos del Norte", "memberCode": "TC-004",
  "token": "eyJhbGciOiJIUzI1NiJ9..." }
```

### catalogo-service (`/api/productos`)

| Método | Ruta | Descripción | Respuestas |
|---|---|---|---|
| GET | `/?category=&q=` | Catálogo con filtro opcional por categoría y texto | 200 |
| GET | `/categorias` | Categorías válidas | 200 |
| GET | `/{id}` | Detalle de prenda | 200, 404 |
| GET | `/socia/{partnerId}` | Prendas de una socia (Mi Taller) | 200 |
| DELETE 🔒 | `/socia/{partnerId}` | Eliminar todas las prendas de la socia (lo usa usuarios-service al eliminar la cuenta) | 204, 401, 403 |
| PUT 🔒 | `/socia/{partnerId}/datos` | Actualizar nombre y comuna copiados en sus prendas (lo usa usuarios-service al editar el perfil) | 204, 400, 401, 403 |
| POST 🔒 | `/` | Publicar prenda (`partnerId` = la socia del token) | 201, 400, 401, 403, 503 |
| PUT 🔒 | `/{id}` | Editar prenda propia | 200, 400, 401, 403, 404 |
| DELETE 🔒 | `/{id}` | Eliminar prenda propia | 204, 401, 403, 404 |
| POST 🔒 | `/{id}/imagen` | Subir foto de una prenda propia (multipart, campo `imagen`, máx. 5 MB) | 200, 400, 401, 403, 404, 413 |
| GET | `/{id}/imagen` | Descargar foto | 200, 404 |

Ejemplo de publicación (los campos `description`, `kgSaved`, `litersWater`, `fabricOrigin` y `colorHex` son opcionales y toman los mismos valores por defecto que la app):

```json
POST /api/productos
{
  "title": "Chaleco de Lana Reciclada",
  "price": 24990,
  "category": "Chaquetas",
  "partnerId": 1,
  "ecoTag": "Lana Hilada Reclaimed"
}
```

### Formato de errores (ambos servicios)

```json
{
  "status": 400,
  "message": "Hay campos con errores",
  "fieldErrors": { "rut": "El RUT no es válido (ej: 12.345.678-5)", "email": "Ingresa un correo válido (ej: nombre@correo.cl)" },
  "timestamp": "2026-11-15T14:54:47.29"
}
```

`fieldErrors` usa los mismos nombres de campo del formulario, así la app puede mostrar cada mensaje bajo su input.

## Conectar desde Android

La app usa **una sola URL base: la del gateway**.

- Desde el **emulador**, `localhost` del PC es `10.0.2.2` → `BASE_URL = "http://10.0.2.2:8080/"`.
- Desde un **celular físico**, usar la IP del PC en la misma red Wi-Fi (ej: `http://192.168.1.10:8080/`).
- La app necesita el permiso `INTERNET` en el `AndroidManifest.xml` y, como es HTTP sin TLS en desarrollo, `android:usesCleartextTraffic="true"` en `<application>`.
- La foto de una prenda se carga con `BASE_URL + imageUrl` (ej: `http://10.0.2.2:8080/api/productos/7/imagen`).
