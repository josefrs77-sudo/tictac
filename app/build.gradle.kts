import java.io.File
import java.util.Base64
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Llave de firma fija, si esta. Sin ella cada compilacion sale firmada con una
// llave distinta y Android pide desinstalar antes de instalar. Los archivos no
// viven en el repositorio: la compilacion los baja de los secretos y los deja
// aqui solo mientras dura.
val propiedadesFirma = rootProject.file("firma/llave.properties")
val archivoLlave = rootProject.file("firma/llave.jks")

// Los dos sonidos del reloj (el bip Casio y el cucu) son grabaciones libres que
// viajan en el repositorio como texto codificado, para no meter binarios en el
// control de versiones. Aqui se convierten en recursos de verdad antes de
// compilar.
val carpetaSonidos = layout.buildDirectory.dir("sonidos").get().asFile
val decodificarSonidos = tasks.register("decodificarSonidos") {
    val origen = fileTree("sonidos") { include("*.b64") }
    val destino = carpetaSonidos
    inputs.files(origen)
    outputs.dir(destino)
    doLast {
        val raw = File(destino, "raw")
        raw.mkdirs()
        origen.forEach { archivo ->
            val bytes = Base64.getMimeDecoder().decode(archivo.readText())
            File(raw, archivo.nameWithoutExtension + ".ogg").writeBytes(bytes)
        }
    }
}

android {
    namespace = "com.joseflores.reloj"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.joseflores.reloj"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "0.5.0"

        // Las pruebas de interfaz corren en un emulador de Android (GitHub Actions).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (propiedadesFirma.exists() && archivoLlave.exists()) {
            create("fija") {
                storeFile = archivoLlave
                storeType = "PKCS12"
                val datos = Properties()
                propiedadesFirma.inputStream().use { datos.load(it) }
                storePassword = datos.getProperty("storePassword")
                keyAlias = datos.getProperty("keyAlias")
                keyPassword = datos.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.findByName("fija")
        }
        release {
            // Sin minify en esta primera: R8 se prueba aparte, no en la entrega.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("fija")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    sourceSets["main"].res.srcDir(carpetaSonidos)
}

// Los recursos generados tienen que existir antes de juntar los recursos.
tasks.matching { it.name.startsWith("merge") && it.name.endsWith("Resources") }.configureEach {
    dependsOn(decodificarSonidos)
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.08.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Pruebas que corren en el ordenador, sin telefono.
    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-test-manifest")

    // Pruebas de interfaz: necesitan un emulador de verdad.
    androidTestImplementation(composeBom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
