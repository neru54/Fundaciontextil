import java.net.URI
import java.util.Properties
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("androidx.room")
    // Reporte de cobertura de los tests unitarios
    id("org.jetbrains.kotlinx.kover")
}

// Firma del APK de release: keystore/keystore.properties (storeFile, storePassword, keyAlias, keyPassword)
val keystorePropertiesFile = rootProject.file("keystore/keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use { load(it) }
}

// URL del API Gateway, una por tipo de build (en local.properties o como variable de entorno):
//  - debug:   api.base.url            (por defecto http://10.0.2.2:8080/ = localhost del PC desde el emulador;
//                                       para un celular físico: http://<IP-del-PC>:8080/)
//  - release: api.base.url.release    (o API_BASE_URL_RELEASE) = el gateway en AWS, ej: http://<IP-o-DNS-EC2>:8080/
// La configuración de red (network_security_config) se genera a partir de estas URLs: ver más abajo.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val debugApiBaseUrl: String = localProperties.getProperty("api.base.url") ?: "http://10.0.2.2:8080/"
val releaseApiBaseUrl: String? = (localProperties.getProperty("api.base.url.release")
    ?: System.getenv("API_BASE_URL_RELEASE"))?.trim()?.takeIf { it.isNotEmpty() }

/** Retrofit exige que la URL base termine en "/"; además se valida que sea http(s) con host. */
fun validarUrlBase(url: String, origen: String): String {
    val uri = runCatching { URI(url) }.getOrNull()
    require(uri != null && uri.scheme in setOf("http", "https") && !uri.host.isNullOrBlank() && url.endsWith("/")) {
        "$origen debe ser una URL http(s) completa que termine en '/', ej: http://54.12.34.56:8080/ (valor: '$url')"
    }
    return url
}

/** Hosts a los que la app puede hablar por HTTP sin cifrar (los https no necesitan excepción). */
fun hostsSinCifrar(url: String?, extras: List<String> = emptyList()): List<String> {
    val uri = url?.let { URI(it) }
    val propio = if (uri?.scheme == "http") listOfNotNull(uri.host) else emptyList()
    return (extras + propio).distinct()
}

android {
    namespace = "com.example"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.textilcircular"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        buildConfigField("String", "MINDICADOR_BASE_URL", "\"https://mindicador.cl/\"")
    }

    signingConfigs {
        create("release") {
            if (keystorePropertiesFile.exists()) {
                storeFile = rootProject.file("keystore/" + keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            val url = validarUrlBase(debugApiBaseUrl, "api.base.url")
            buildConfigField("String", "API_BASE_URL", "\"$url\"")
        }
        release {
            // Si falta la URL de AWS, el APK de release no se genera (ver la tarea preReleaseBuild abajo)
            val url = releaseApiBaseUrl?.let { validarUrlBase(it, "api.base.url.release") } ?: ""
            buildConfigField("String", "API_BASE_URL", "\"$url\"")
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        // Métodos de android.* devuelven valores por defecto en los tests JVM
        unitTests.isReturnDefaultValues = true
    }
}

/**
 * Genera res/xml/network_security_config.xml. Android bloquea el HTTP sin cifrar por defecto,
 * así que se permite SOLO hacia los hosts del backend de cada variante:
 *  - debug:   emulador/PC local + el host de api.base.url
 *  - release: solo el host de api.base.url.release (si es http; con https no hace falta excepción)
 */
abstract class GenerarConfigRed : DefaultTask() {
    @get:Input abstract val hosts: ListProperty<String>
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generar() {
        val dominios = hosts.get().joinToString("\n") {
            """        <domain includeSubdomains="false">$it</domain>"""
        }
        val excepcion = if (hosts.get().isEmpty()) "" else """
    <domain-config cleartextTrafficPermitted="true">
$dominios
    </domain-config>"""
        val archivo = outputDir.file("xml/network_security_config.xml").get().asFile
        archivo.parentFile.mkdirs()
        archivo.writeText(
            """<?xml version="1.0" encoding="utf-8"?>
<!-- GENERADO por app/build.gradle.kts a partir de api.base.url / api.base.url.release. No editar a mano. -->
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />$excepcion
</network-security-config>
"""
        )
    }
}

androidComponents {
    onVariants { variant ->
        val hosts = when (variant.buildType) {
            "release" -> hostsSinCifrar(releaseApiBaseUrl)
            else -> hostsSinCifrar(debugApiBaseUrl, extras = listOf("10.0.2.2", "localhost", "127.0.0.1"))
        }
        val nombre = variant.name.replaceFirstChar { it.uppercase() }
        val tarea = tasks.register<GenerarConfigRed>("generar${nombre}ConfigRed") {
            this.hosts.set(hosts)
        }
        variant.sources.res?.addGeneratedSourceDirectory(tarea, GenerarConfigRed::outputDir)
    }
}

// Un APK de release sin la URL de AWS apuntaría a "" y fallaría en el celular: mejor no generarlo.
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst {
        if (releaseApiBaseUrl == null) {
            throw GradleException(
                "Falta la URL del backend para release. Agrega en android/local.properties:\n" +
                    "  api.base.url.release=http://<IP-o-DNS-del-gateway-en-AWS>:8080/\n" +
                    "o define la variable de entorno API_BASE_URL_RELEASE."
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Esquema de Room exportado en JSON por versión (app/schemas/.../N.json): se sube al repositorio y
// MigrationTestHelper lo usa en los tests instrumentados para probar cada migración.
room {
    schemaDirectory("$projectDir/schemas")
}

// La cobertura mide la lógica (ViewModels, repositorios, validaciones, mapeos).
// Se excluye lo que es solo interfaz o depende del sistema Android (no testeable en JVM).
kover {
    reports {
        filters {
            excludes {
                packages(
                    "com.example.ui.screens",
                    "com.example.ui.screens.auth",
                    "com.example.ui.components",
                    "com.example.ui.theme",
                    "com.example.ui.navigation",
                    "com.example.ui.permissions",
                    "com.example.di",
                    "com.example.data.local.dao",
                    "com.example.domain.util"
                )
                classes(
                    "com.example.MainActivity*",
                    "com.example.TextilCircularApp*",
                    "com.example.BuildConfig",
                    "com.example.ComposableSingletons*",
                    "com.example.data.local.AppDatabase*",
                    "com.example.data.local.SessionDataStore*",
                    "com.example.data.local.SessionDataStoreKt*",
                    "com.example.data.local.ImageStorage*",
                    "com.example.data.remote.ApiClient*",
                    "com.example.ui.viewmodel.AppViewModelProvider*",
                    "*_Impl*"
                )
            }
        }
        verify {
            rule("Cobertura mínima de la lógica") {
                minBound(80)
            }
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Arquitectura MVVM: ViewModel + estado observable desde Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Carga de fotos del catálogo: caché en memoria y disco, reducción al tamaño de la tarjeta y cancelación
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Lectura de la orientación de las fotos de la cámara (EXIF)
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // Navegación entre pantallas con rutas
    implementation("androidx.navigation:navigation-compose:2.8.4")

    // Persistencia local: Room (caché de los microservicios + carrito, mensajes, anuncios)
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")

    // Persistencia local: DataStore (preferencias de sesión)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Consumo de APIs REST: microservicios propios (vía API Gateway) y API externa mindicador.cl
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Tests unitarios: JUnit 4 + MockK + corrutinas de prueba
    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.13.13")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")

    // Tests instrumentados (emulador): migraciones de Room
    androidTestImplementation("androidx.room:room-testing:2.7.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
