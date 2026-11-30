# Textil Circular 🧵♻️

Aplicación móvil Android para la **Fundación Textil Circular**, una red de socias artesanas que confeccionan prendas y accesorios a partir de mermas y retazos textiles (*upcycling*).

La app conecta a las socias con compradoras: las socias publican, editan y eliminan sus prendas con su trazabilidad ambiental, responden consultas de clientas y postulan a las convocatorias de la fundación. Las compradoras recorren el catálogo, ven el precio de referencia en dólares, euros y UF, agregan prendas al carrito y confirman sus pedidos.

> **Asignatura:** DSY1105 – Desarrollo de Aplicaciones Móviles · Evaluación Parcial 4

## 1. Nombre del proyecto

**Textil Circular**: app móvil (Kotlin + Jetpack Compose) + backend de microservicios (Spring Boot).

## 2. Integrantes

- Pablo Cabezas
- Cristian Díaz
- Claudia Díaz

## Arquitectura general

```
                                           ┌─ /api/usuarios/**  ─▶ usuarios-service (8081) ──▶ BD usuarios
 App Android ──Retrofit──▶ API Gateway ────┤                              ▲
 (Kotlin/Compose)           (8080)         └─ /api/productos/** ─▶ catalogo-service (8082) ──▶ BD catálogo
      │                                                                   │
      │                                                                   └─ valida la socia en usuarios-service
      └──Retrofit──▶ API externa mindicador.cl (dólar, euro, UF)
```

| Carpeta | Contenido |
|---|---|
| [`android/`](android) | App móvil: MVVM, Room como caché local, Retrofit, tests unitarios, APK firmado |
| [`backend/`](backend) | Microservicios Spring Boot (controller → service → repository → model) + API Gateway |
| [`docs/capturas/`](docs/capturas) | Capturas de la app funcionando contra los microservicios |

## 3. Funcionalidades

| Módulo | Qué hace | Origen de los datos |
|---|---|---|
| **Catálogo** | Buscador en tiempo real, filtros por categoría, tarjetas con socia, comuna, etiqueta ecológica y foto. Muestra el estado de conexión con el servidor y permite reintentar. | `catalogo-service` |
| **Detalle de prenda** | Trazabilidad (kg de tela rescatada, litros de agua ahorrados) y **precio de referencia en USD, EUR y UF**. | `catalogo-service` + **API externa mindicador.cl** |
| **Registro e inicio de sesión de socias** | Registro con RUT (dígito verificador), correo, celular chileno, comuna, taller y contraseña segura. Los errores del servidor (correo/RUT duplicado, campos inválidos) se muestran bajo cada campo. | `usuarios-service` |
| **Mi Taller (CRUD de prendas)** | Perfil de la socia e impacto ambiental. **Publicar** prendas con foto (cámara o galería), **editarlas** y **eliminarlas** con confirmación. | `catalogo-service` |
| **Carrito y checkout** | Agregar y quitar prendas, total en CLP y formulario de envío validado. | Local (Room) |
| **Anuncios (solo socias)** | Convocatorias de la fundación con cupos y postulación validada. | Local (Room) |
| **Mensajes (solo socias)** | Chat con clientas, contador de no leídos, notificaciones nativas y vibración. | Local (Room) |

**Recursos nativos:** cámara (permiso en tiempo de ejecución + FileProvider), selector de fotos, notificaciones (POST_NOTIFICATIONS) y vibración.

**Cómo se integra con los microservicios:** los microservicios son la fuente de verdad del catálogo y de las socias. Room guarda una copia local que las pantallas observan con `Flow`: cada creación, edición o eliminación se envía primero al API Gateway y, si el servidor la acepta, se actualiza la copia local, así que la interfaz se refresca al instante. Si el servidor no responde, la app muestra un aviso con opción de reintentar y mantiene visibles los datos guardados.

## 4. Endpoints utilizados

La app usa **una sola URL base para sus microservicios: el API Gateway** (`http://10.0.2.2:8080/` desde el emulador).

### Microservicios propios (vía API Gateway)

| Método | Endpoint | Microservicio | Uso en la app |
|---|---|---|---|
| POST | `/api/usuarios/registro` | usuarios-service | Formulario "Quiero ser socia" |
| POST | `/api/usuarios/login` | usuarios-service | Inicio de sesión |
| GET | `/api/usuarios/{id}` | usuarios-service | Consultado por catalogo-service al publicar (con el token de la socia) |
| GET | `/api/productos` | catalogo-service | Catálogo y Mi Taller (sincronización) |
| POST | `/api/productos` | catalogo-service | Publicar prenda |
| PUT | `/api/productos/{id}` | catalogo-service | Editar prenda |
| DELETE | `/api/productos/{id}` | catalogo-service | Eliminar prenda |
| POST | `/api/productos/{id}/imagen` | catalogo-service | Subir la foto (multipart) |
| GET | `/api/productos/{id}/imagen` | catalogo-service | Mostrar la foto |

El backend expone además `PUT/DELETE /api/usuarios/{id}`, `GET /api/productos/socia/{id}`, `GET /api/productos/categorias` y búsqueda con `?category=&q=`. La documentación completa está en Swagger: `http://localhost:8080/swagger-ui.html`, y también en el [README del backend](backend/README.md).

### API externa

| Método | Endpoint | Uso |
|---|---|---|
| GET | `https://mindicador.cl/api` | Valor del dólar observado, euro y UF del día para calcular el precio de referencia de cada prenda en el detalle. Gratuita y sin API key. |

Se consume con una instancia de Retrofit separada (`MindicadorApi`) y un repositorio propio (`ExchangeRateRepository`). No escribe en Room ni toca los microservicios.

## 5. Pasos para ejecutar

### Requisitos

- **JDK 17 o superior** y **Maven 3.9+** (backend).
- **Android Studio** (versión reciente) con un emulador API 24 o superior.

### a) Levantar el backend

```bash
cd backend
mvn clean package
```

Luego, en **tres terminales** y en este orden:

```bash
java -jar usuarios-service/target/usuarios-service-0.0.1-SNAPSHOT.jar
```

```bash
java -jar catalogo-service/target/catalogo-service-0.0.1-SNAPSHOT.jar
```

```bash
java -jar gateway-service/target/gateway-service-0.0.1-SNAPSHOT.jar
```

Usan una base H2 en archivo, así que no hay que instalar ninguna base de datos. Al iniciar por primera vez se cargan las socias y prendas de ejemplo. Para usar MySQL, ver el [README del backend](backend/README.md).

### b) Ejecutar la app

1. Android Studio → **File › Open** → carpeta **`android`**.
2. Esperar el **Gradle Sync**.
3. Elegir un emulador y presionar **Run ▶ 'app'**.

La app apunta a `http://10.0.2.2:8080/` (el `localhost` del PC visto desde el emulador). Para un **celular físico** en la misma red Wi-Fi:

1. Agregar a `android/local.properties`: `api.base.url=http://<IP-del-PC>:8080/`.
2. Sincronizar Gradle. La IP queda permitida automáticamente: `network_security_config.xml` se **genera** al compilar a partir de esa URL (no hay que editarlo a mano).

**Cuenta de prueba (socia):** `valentina@textilcircular.cl` / `telar2026`.

### c) Instalar el APK firmado (sin Android Studio)

```bash
adb install android/release/TextilCircular-v2.0.0-release.apk
```

### d) Pruebas unitarias y cobertura

```bash
cd android
./gradlew testDebugUnitTest koverHtmlReportDebug koverVerifyDebug
```

- **137 tests** con **JUnit 4 + MockK + kotlinx-coroutines-test**, en ViewModels, repositorios, capa remota, mapeos y validaciones.
- Cobertura medida con **Kover**: **99,7 % de líneas** de la lógica. `koverVerifyDebug` hace fallar la compilación si baja de 80 %.
- Reporte HTML: `android/app/build/reports/kover/htmlDebug/index.html`.
- **Migraciones de Room:** el esquema de cada versión se exporta a `android/app/schemas/` (se versiona en el repo) y `MigrationTest` (instrumentado) prueba la migración contra SQLite real: `./gradlew connectedDebugAndroidTest` con un emulador abierto.
- La cobertura excluye las pantallas Compose, el tema, la navegación y las clases que dependen del sistema Android (base de datos Room generada, DataStore, cámara, notificaciones). La lista está en `android/app/build.gradle.kts`.

| Archivo de tests | Qué prueba |
|---|---|
| `ProductRepositoryTest` | Sincronización, publicar con y sin foto, editar, eliminar, errores del servidor y sin conexión |
| `AuthRepositoryTest` | Registro (éxito, RUT/correo duplicado, campos inválidos), login, sesión |
| `LocalRepositoriesTest` | Carrito, anuncios, mensajes, pedidos y API externa (incluye caché) |
| `RemoteLayerTest` | Manejo de respuestas HTTP y errores, mapeos JSON → entidades |
| `CatalogViewModelTest`, `ProductDetailViewModelTest`, `WorkshopViewModelTest`, `AuthViewModelTest`, `LocalViewModelsTest` | Estados de pantalla, formularios, CRUD y mensajes de error |
| `FormValidatorsTest`, `ValidationRulesTest` | Reglas de cada formulario (RUT, correo, celular, precio…) |

Backend: `mvn test` en `backend/` (45 tests con JUnit 5 + Mockito: services, reglas de dueña, token, datos de ejemplo, validación de fotos, búsqueda y migraciones).

## 6. APK firmado y llave (.jks)

| Archivo | Ubicación |
|---|---|
| APK firmado | [`android/release/TextilCircular-v2.0.0-release.apk`](android/release) |
| Llave | [`android/keystore/textilcircular-release.jks`](android/keystore) (alias `textilcircular`, RSA 2048, validez 10.000 días) |
| Contraseñas de la llave | `android/keystore/keystore.properties` |
| Configuración de firma | `signingConfigs.release` en [`android/app/build.gradle.kts`](android/app/build.gradle.kts) |

El APK de release apunta por defecto al API Gateway en la EC2 (`http://44.199.152.90:8080/`, constante `AWS_GATEWAY_URL` en `android/app/build.gradle.kts`). Si la IP de la EC2 cambia, se actualiza esa constante o se sobrescribe en `android/local.properties` (o con la variable de entorno `API_BASE_URL_RELEASE`):

```properties
api.base.url.release=http://<IP-o-DNS-del-gateway-en-AWS>:8080/
```

```bash
cd android
./gradlew assembleRelease
```

El APK queda en `android/app/build/outputs/apk/release/app-release.apk`.

| Build | URL del backend | HTTP sin cifrar permitido hacia |
|---|---|---|
| debug | `api.base.url` (por defecto `http://10.0.2.2:8080/`) | emulador/PC local + el host de esa URL |
| release | `api.base.url.release` (por defecto la EC2: `http://44.199.152.90:8080/`) | **solo** el host del gateway en AWS |

> El tráfico a AWS va por **HTTP sin cifrar** (la contraseña del login viaja en texto plano). Es aceptable para la evaluación; para uso real se debe pasar a HTTPS (dominio + Load Balancer con certificado de ACM) y cambiar la URL a `https://…`, con lo que la excepción de HTTP desaparece sola.

Verificación de la firma (`apksigner verify --print-certs`):

```
Verifies
Verified using v2 scheme (APK Signature Scheme v2): true
Signer #1 certificate DN: CN=Fundacion Textil Circular, OU=DSY1105 Desarrollo de Aplicaciones Moviles, O=Duoc UC, L=Santiago, ST=Region Metropolitana, C=CL
Signer #1 certificate SHA-256 digest: 30f20d515abcf5fe331c74942dc86d0c275619c29fc5b3be75562e596beaee33
```

**Captura del APK firmado y .jks** (salida real de `keytool` y `apksigner`):

![APK firmado y llave .jks](docs/capturas/06-apk-firmado-jks.png)

La huella SHA-256 del certificado guardado en el `.jks` (`30:F2:0D:…:EE:33`) es la misma del firmante del APK. Eso comprueba que el APK está firmado con esa llave.

> ⚠️ La llave y sus contraseñas se incluyen en el repositorio solo porque la evaluación lo exige. En una app real publicada, nunca se suben al control de versiones.

## Capturas

| Catálogo (catalogo-service) | Detalle + API externa | Mi Taller (login con usuarios-service) |
|---|---|---|
| ![Catálogo](docs/capturas/01-catalogo-desde-microservicio.png) | ![Detalle](docs/capturas/02-detalle-api-externa-mindicador.png) | ![Mi Taller](docs/capturas/03-login-mi-taller.png) |

| Eliminar prenda | Prenda publicada con foto |
|---|---|
| ![Eliminar](docs/capturas/04-eliminar-prenda.png) | ![Publicada](docs/capturas/05-prenda-publicada-con-foto.png) |

## Tecnologías

**App:** Kotlin · Jetpack Compose · Material 3 · Navigation Compose · ViewModel + StateFlow · Retrofit + Gson + OkHttp · Room · DataStore · KSP · JUnit 4 · MockK · kotlinx-coroutines-test · Kover.

**Backend:** Java 17 · Spring Boot 4 · Spring Cloud Gateway · Spring Data JPA · Bean Validation · H2 / MySQL · BCrypt · springdoc-openapi (Swagger) · JUnit 5 + Mockito.

**Seguridad:** las contraseñas se guardan en `usuarios-service` con hash **BCrypt** (nunca en texto plano ni en el teléfono). La app solo guarda el id de la socia en DataStore. El tráfico HTTP sin cifrar se permite solo hacia el PC de desarrollo (`network_security_config.xml`). La API externa usa HTTPS.
