plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.redtica.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.redtica.tv"
        minSdk = 21
        targetSdk = 35
        versionCode = 44
        versionName = "3.14"
        // Panel de diagnóstico siempre encendido solo en la versión "diagnostico"
        buildConfigField("boolean", "DIAG_AUTO", "false")
        // Video de demostración cuando no hay conexión con el servidor (solo versión Play Store)
        buildConfigField("String", "DEMO_URL", "\"\"")
    }

    buildFeatures {
        buildConfig = true
    }

    flavorDimensions += "modo"
    productFlavors {
        // Para clientes de REDTICA: directo por la red, sin VPN ni claves.
        create("cliente") {
            dimension = "modo"
            applicationId = "com.redtica.tv.cliente"
            buildConfigField("String", "PLAYLIST_URL", "\"http://10.1.1.10:8000/playlist.m3u8?ts\"")
            buildConfigField("boolean", "USA_TUNEL", "false")
            buildConfigField("boolean", "USA_MULTICAST", "true")
        }
        // Igual que "cliente" (se instala encima), con el panel de diagnóstico siempre encendido
        create("diagnostico") {
            dimension = "modo"
            applicationId = "com.redtica.tv.cliente"
            versionNameSuffix = "-diagnostico"
            buildConfigField("String", "PLAYLIST_URL", "\"http://10.1.1.10:8000/playlist.m3u8?ts\"")
            buildConfigField("boolean", "USA_TUNEL", "false")
            buildConfigField("boolean", "USA_MULTICAST", "true")
            buildConfigField("boolean", "DIAG_AUTO", "true")
        }
        // Prueba fuera de la red: túnel WireGuard embebido (src/prueba/assets/redtica.conf).
        create("prueba") {
            dimension = "modo"
            applicationId = "com.redtica.tv"
            buildConfigField("String", "PLAYLIST_URL", "\"http://10.1.1.10:8000/playlist.m3u8?ts\"")
            buildConfigField("boolean", "USA_TUNEL", "true")
            buildConfigField("boolean", "USA_MULTICAST", "false")
        }
        // Versión para Google Play: sin VPN, solo canales autorizados (src/play/assets/permitidos.txt)
        // y modo demostración fuera de la red de REDTICA para la revisión de Google.
        create("play") {
            dimension = "modo"
            applicationId = "cr.redtica.tv"
            buildConfigField("String", "PLAYLIST_URL", "\"http://10.1.1.10:8000/playlist.m3u8?ts\"")
            buildConfigField("boolean", "USA_TUNEL", "false")
            buildConfigField("boolean", "USA_MULTICAST", "true")
            buildConfigField("String", "DEMO_URL", "\"https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_16x9/bipbop_16x9_variant.m3u8\"")
        }
        // Versión personal de Ezzard: directo por la red de REDTICA (sin túnel) y solo canales abiertos.
        create("ezzard") {
            dimension = "modo"
            applicationId = "com.redtica.tv.ezzard"
            buildConfigField("String", "PLAYLIST_URL", "\"http://10.1.1.10:8000/playlist.m3u8?ts\"")
            buildConfigField("boolean", "USA_TUNEL", "false")
            buildConfigField("boolean", "USA_MULTICAST", "true")
        }
    }

    // Llave de publicación: GitHub Actions la crea desde los secretos
    // RELEASE_KEYSTORE_B64 y RELEASE_KEYSTORE_PASSWORD. Sin ellos se firma con la llave debug.
    val releaseKeystore = file("release.jks")
    signingConfigs {
        create("release") {
            if (releaseKeystore.exists()) {
                storeFile = releaseKeystore
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
                keyAlias = "redtica"
                keyPassword = System.getenv("RELEASE_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (releaseKeystore.exists()) signingConfigs.getByName("release")
            else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true // requerido por la librería WireGuard
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("com.wireguard.android:tunnel:1.0.20230706")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.3")
}

// La versión Play Store no usa el túnel WireGuard: se quitan sus librerías nativas
// (además evita el requisito de páginas de 16 KB de Google Play para .so antiguos).
androidComponents {
    onVariants(selector().withFlavor("modo" to "play")) { variant ->
        variant.packaging.jniLibs.excludes.add("**/libwg*.so")
    }
}
