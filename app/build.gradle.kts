plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

/**
 * Lee la clave real desde el archivo local api_key.xml (que no se versiona).
 * En el repositorio se conserva el marcador TU_API_KEY_AQUI.
 *
 * Se inyecta como resValue en lugar de generar otro archivo de recursos para
 * evitar el error "Duplicate resources" contra strings.xml.
 */
fun leerApiKeyLocal(): String {
    val archivo = file("src/main/res/values/api_key.xml")
    if (!archivo.exists()) return "TU_API_KEY_AQUI"

    val coincidencia = Regex(
        """<string\b[^>]*\bname\s*=\s*"api_key"[^>]*>([^<]*)</string>""",
        RegexOption.IGNORE_CASE
    ).find(archivo.readText())

    val clave = coincidencia?.groupValues?.get(1)?.trim().orEmpty()
    return clave.ifEmpty { "TU_API_KEY_AQUI" }
}

val apiKeyLocal = leerApiKeyLocal()

android {
    namespace = "com.example.appreporte"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.appreporte"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Valor por defecto versionado: el mapa queda deshabilitado sin clave local.
        resValue("string", "api_key", "TU_API_KEY_AQUI")
    }

    buildTypes {
        debug {
            // En debug se usa la clave real si existe api_key.xml local (ignorado por git).
            resValue("string", "api_key", apiKeyLocal)
        }
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        resValues = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)

    // Red SOAP + Asincronía + Persistencia local (Inciso A)
    implementation(libs.okhttp)
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.org.json)
    testImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    // Mapas y ubicación GPS
    implementation("com.google.android.gms:play-services-maps:18.2.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
}
