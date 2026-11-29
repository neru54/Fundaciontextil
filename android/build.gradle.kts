// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.android") version "2.2.10" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
    // KSP: procesador de anotaciones usado por Room para generar los DAOs
    id("com.google.devtools.ksp") version "2.2.10-2.0.2" apply false
    // Room: exporta el esquema de la base (app/schemas) para versionarlo y probar migraciones
    id("androidx.room") version "2.7.2" apply false
    // Kover: reporte de cobertura de tests unitarios
    id("org.jetbrains.kotlinx.kover") version "0.9.3" apply false
}
