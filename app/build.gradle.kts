import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    id("jacoco")
}

val releaseSigningProperties = listOf(
    "RELEASE_STORE_FILE",
    "RELEASE_STORE_PASSWORD",
    "RELEASE_KEY_ALIAS",
    "RELEASE_KEY_PASSWORD"
).map { providers.gradleProperty(it).orNull }
val releaseSigningConfigured = releaseSigningProperties.all { !it.isNullOrBlank() }
require(releaseSigningConfigured || releaseSigningProperties.all { it.isNullOrBlank() }) {
    "Configura las cuatro propiedades de firma release o ninguna."
}
val debugApiUrl = providers.gradleProperty("API_BASE_URL").orElse("http://10.0.2.2:8080/").get()
val debugApplicationIdSuffix = providers.gradleProperty("QA_APPLICATION_ID_SUFFIX").orElse(".qa").get()
require(Regex("\\.qa(?:\\.[a-z][a-z0-9]*)*").matches(debugApplicationIdSuffix)) {
    "QA_APPLICATION_ID_SUFFIX debe ser .qa o un identificador debajo de .qa."
}
val releaseApiUrl = providers.gradleProperty("RELEASE_API_BASE_URL").orNull
    ?: debugApiUrl.takeIf { it.startsWith("https://") }.orEmpty()
val wifiCaResources = providers.gradleProperty("WIFI_CA_RESOURCE_DIR").orNull
if (releaseApiUrl.isNotEmpty()) {
    val uri = URI(releaseApiUrl)
    require(uri.scheme == "https" && uri.host != null && uri.rawUserInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null && releaseApiUrl.endsWith('/')) {
        "Configura RELEASE_API_BASE_URL con una URL HTTPS terminada en /."
    }
}
if (wifiCaResources != null) {
    require(releaseSigningConfigured && releaseApiUrl.isNotEmpty() &&
        file("$wifiCaResources/raw/cloro_wifi_ca.cer").isFile) {
        "Configura una firma propia, RELEASE_API_BASE_URL y la CA pública Wi-Fi para este APK."
    }
}

android {
    namespace = "com.example.medicindecloroenlnea"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.medicindecloroenlnea"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    if (releaseSigningConfigured) {
        signingConfigs {
            create("release") {
                storeFile = file(requireNotNull(releaseSigningProperties[0]))
                storePassword = requireNotNull(releaseSigningProperties[1])
                keyAlias = requireNotNull(releaseSigningProperties[2])
                keyPassword = requireNotNull(releaseSigningProperties[3])
            }
        }
    }
    buildTypes {
        debug {
            // QA se instala en paralelo y no desinstala la app que ya tenga datos en el emulador.
            applicationIdSuffix = debugApplicationIdSuffix
            buildConfigField("String", "API_BASE_URL", "\"$debugApiUrl\"")
            val demoMediciones = providers.gradleProperty("DEMO_MEDICIONES").getOrElse("false")
            buildConfigField("boolean", "DEMO_MEDICIONES", demoMediciones.toBoolean().toString())
            enableUnitTestCoverage = true
            enableAndroidTestCoverage = true
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiUrl\"")
            buildConfigField("boolean", "DEMO_MEDICIONES", "false")
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
            optimization {
                enable = false
            }
        }
        if (wifiCaResources != null) {
            create("wifi") {
                initWith(getByName("release"))
                matchingFallbacks += "release"
                applicationIdSuffix = ".omar.wifi"
            }
        }
    }
    if (wifiCaResources != null) {
        sourceSets.maybeCreate("wifi").res.srcDir(wifiCaResources)
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {

    // Navegación y MVVM (Guía 10)
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("androidx.work:work-runtime-ktx:2.11.1")

    // Tamaño de pantalla (Guía 9), la versión la maneja el BOM de Compose
    implementation("androidx.compose.material3:material3-window-size-class")
    //agregar solo la librería de íconos básicos
    implementation("androidx.compose.material:material-icons-core")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

tasks.register<org.gradle.testing.jacoco.tasks.JacocoReport>("jacocoDebugUnitTestReport") {
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    val kotlinClasses = layout.buildDirectory.dir(
        "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
    )
    val javaClasses = layout.buildDirectory.dir(
        "intermediates/javac/debug/compileDebugJavaWithJavac/classes"
    )
    classDirectories.setFrom(
        fileTree(kotlinClasses) {
            exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.*", "**/Manifest*.*")
        },
        fileTree(javaClasses) {
            exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.*", "**/Manifest*.*")
        }
    )
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
        }
    )
}

tasks.register<org.gradle.testing.jacoco.tasks.JacocoCoverageVerification>(
    "jacocoDomainRulesVerification"
) {
    dependsOn("testDebugUnitTest")

    val kotlinClasses = layout.buildDirectory.dir(
        "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
    )
    classDirectories.setFrom(
        fileTree(kotlinClasses) {
            include(
                "**/domain/model/ClimaKt.class",
                "**/domain/model/CoordenadasClima*.class",
                "**/domain/model/ModelosKt.class",
                "**/domain/model/RangoCloro.class",
                "**/domain/model/UsuarioErrores.class",
                "**/domain/model/ValidacionFormulario.class",
                "**/domain/model/ValidacionUsuario.class"
            )
        }
    )
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
        }
    )
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

tasks.named("check") {
    dependsOn("jacocoDomainRulesVerification")
}

tasks.register<org.gradle.testing.jacoco.tasks.JacocoReport>("jacocoDomainRulesReport") {
    dependsOn("testDebugUnitTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    val kotlinClasses = layout.buildDirectory.dir(
        "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
    )
    classDirectories.setFrom(
        fileTree(kotlinClasses) {
            include(
                "**/domain/model/ClimaKt.class",
                "**/domain/model/CoordenadasClima*.class",
                "**/domain/model/ModelosKt.class",
                "**/domain/model/RangoCloro.class",
                "**/domain/model/UsuarioErrores.class",
                "**/domain/model/ValidacionFormulario.class",
                "**/domain/model/ValidacionUsuario.class"
            )
        }
    )
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
        }
    )
}

tasks.register<org.gradle.testing.jacoco.tasks.JacocoReport>("jacocoAllTestsReport") {
    dependsOn("testDebugUnitTest", "connectedDebugAndroidTest")

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    val kotlinClasses = layout.buildDirectory.dir(
        "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
    )
    val javaClasses = layout.buildDirectory.dir(
        "intermediates/javac/debug/compileDebugJavaWithJavac/classes"
    )
    classDirectories.setFrom(
        fileTree(kotlinClasses) {
            exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.*", "**/Manifest*.*")
        },
        fileTree(javaClasses) {
            exclude("**/R.class", "**/R\$*.class", "**/BuildConfig.*", "**/Manifest*.*")
        }
    )
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include("outputs/unit_test_code_coverage/debugUnitTest/testDebugUnitTest.exec")
            include("outputs/code_coverage/debugAndroidTest/connected/**/*.ec")
        }
    )
}
