import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.ksp)
}

/**
 * Lee la clave real desde el archivo local api_key.xml (que no se versiona) y
 * genera un recurso api_key solo para la variante debug. En el repositorio,
 * strings.xml conserva el marcador TU_API_KEY_AQUI.
 */
abstract class GenerateLocalApiKeyTask : DefaultTask() {

    @get:InputFiles
    @get:Optional
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val apiKeyFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val outFile = outputDir.get().asFile.resolve("values/api_key.xml")
        val input = apiKeyFiles.files.firstOrNull { it.exists() }
        if (input == null) {
            if (outFile.exists()) outFile.delete()
            logger.lifecycle("No existe api_key.xml local; se usará el marcador de strings.xml.")
            return
        }

        val xml = input.readText()
        val match = Regex(
            """<string\b[^>]*\bname\s*=\s*"([^"]+)"[^>]*>([^<]*)</string>""",
            RegexOption.IGNORE_CASE
        ).find(xml)
        val key = match
            ?.let { m -> m.groupValues[2].trim().ifEmpty { m.groupValues[1].trim() } }
            ?.takeIf { it.isNotEmpty() && it != "TU_API_KEY_AQUI" }

        if (key == null) {
            if (outFile.exists()) outFile.delete()
            logger.lifecycle("api_key.xml no contiene una clave utilizable; se usará el marcador de strings.xml.")
            return
        }

        outFile.parentFile.mkdirs()
        outFile.writeText(
            """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="api_key" translatable="false">$key</string>
            </resources>
            """.trimIndent()
        )
        logger.lifecycle("Recurso api_key generado para debug desde api_key.xml local.")
    }
}

val localApiKeyTree = fileTree(layout.projectDirectory.dir("src/main/res/values")) {
    include("api_key.xml")
}
val generatedLocalApiKeyDir = layout.buildDirectory.dir("generated/res/localApiKey/debug")

val generateLocalApiKey = tasks.register<GenerateLocalApiKeyTask>("generateLocalApiKey") {
    description = "Genera el recurso api_key de debug a partir del api_key.xml local."
    apiKeyFiles.from(localApiKeyTree)
    outputDir.set(generatedLocalApiKeyDir)
}

androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(generateLocalApiKey) { it.outputDir }
    }
}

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
    }

    buildTypes {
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
