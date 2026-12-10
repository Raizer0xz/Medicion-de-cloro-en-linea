import java.util.Locale
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val apiUrl = providers.gradleProperty("CLORO_API_URL").orNull?.trimEnd('/')?.plus('/')
val demoLocal = providers.gradleProperty("CLORO_DEMO_LOCAL").map(String::toBoolean).orElse(false)
val archivoFirma = providers.environmentVariable("CLORO_SIGNING_STORE_FILE").orNull
val claveFirma = providers.environmentVariable("CLORO_SIGNING_PASSWORD").orNull
val aliasFirma = providers.environmentVariable("CLORO_SIGNING_ALIAS").orElse("cloro-eft").get()
require((archivoFirma == null) == (claveFirma == null)) {
    "Configura el archivo y la contraseña de firma juntos."
}
if (apiUrl != null) {
    val uri = URI(apiUrl)
    require(uri.scheme == "https" && uri.host != null && uri.rawUserInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null && '"' !in apiUrl && '\\' !in apiUrl
    ) { "CLORO_API_URL debe ser una URL HTTPS sin credenciales, consulta ni fragmento." }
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
        buildConfigField("boolean", "CLORO_DEMO_LOCAL", demoLocal.get().toString())
        buildConfigField("String", "CLORO_API_URL", "\"${apiUrl.orEmpty()}\"")
    }

    val firmaEntrega = archivoFirma?.let { ruta ->
        signingConfigs.create("entrega") {
            storeFile = file(ruta)
            storePassword = claveFirma
            keyAlias = aliasFirma
            keyPassword = claveFirma
            storeType = "JKS"
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
            buildConfigField("String", "CLORO_API_URL", "\"${apiUrl ?: "http://10.0.2.2:8080/"}\"")
        }
        release {
            firmaEntrega?.let { signingConfig = it }
            optimization {
                enable = false
            }
        }
        create("entregaUsb") {
            initWith(getByName("release"))
            applicationIdSuffix = ".usb"
            matchingFallbacks += "release"
            buildConfigField("String", "CLORO_API_URL", "\"http://127.0.0.1:8080/\"")
            buildConfigField("boolean", "CLORO_DEMO_LOCAL", "false")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

tasks.register("verificarCoberturaLogica") {
    val informeCoberturaUnitario = layout.buildDirectory.file("reports/coverage/test/debug/report.xml")
    group = "verification"
    description = "Exige 80 % de cobertura de líneas en dominio, ViewModels y repositorios."
    dependsOn("createDebugUnitTestCoverageReport")
    inputs.file(informeCoberturaUnitario)

    doLast {
        val parser = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        }.newDocumentBuilder()
        val packages = parser.parse(informeCoberturaUnitario.get().asFile)
            .getElementsByTagName("package")
        val logicalPackages = setOf("domain", "ui/viewmodels", "data/repository")
        val namespacePath = "com/example/medicindecloroenlnea/"
        var covered = 0
        var missed = 0

        for (index in 0 until packages.length) {
            val pkg = packages.item(index) as Element
            val path = pkg.getAttribute("name").removePrefix(namespacePath)
            if (logicalPackages.none { path == it || path.startsWith("$it/") }) continue
            val counters = pkg.childNodes
            for (counterIndex in 0 until counters.length) {
                val counter = counters.item(counterIndex) as? Element ?: continue
                if (counter.tagName != "counter" || counter.getAttribute("type") != "LINE") continue
                covered += counter.getAttribute("covered").toInt()
                missed += counter.getAttribute("missed").toInt()
            }
        }

        val total = covered + missed
        check(total > 0) { "El informe no contiene líneas de los paquetes de lógica." }
        val percentage = "%.2f".format(Locale.ROOT, 100.0 * covered / total)
        logger.lifecycle("Cobertura de lógica Android: $percentage % ($covered de $total líneas).")
        check(covered.toLong() * 100 >= total.toLong() * 80) {
            "La cobertura de lógica Android debe alcanzar al menos el 80 %."
        }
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
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("org.mockito:mockito-core:5.20.0")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
