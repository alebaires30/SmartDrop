import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Datos de firma del release en keystore.properties (raíz del proyecto, fuera de Git).
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

android {
    namespace = "com.example.smartdrop"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    val apiHost = providers.gradleProperty("smartdropApiHost").orElse("10.0.2.2").get()
    // Dominio público del servidor (solo el nombre: sin https://, puerto ni "/").
    // Sin valor por defecto: si falta, el build falla en vez de apuntar a un dominio ajeno.
    val releaseApiHost = providers.gradleProperty("smartdropReleaseApiHost").orNull?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: throw GradleException(
            "Falta smartdropReleaseApiHost en gradle.properties: el dominio del servidor (p. ej. smartdrop-ugb.duckdns.org)."
        )
    signingConfigs {
        if (keystoreProps.containsKey("storeFile")) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        debug {
            buildConfigField("String", "API_HOST", "\"$apiHost\"")
            // HTTP sin cifrar solo en debug (servidor local en la LAN, puerto 8000).
            manifestPlaceholders["usesCleartextTraffic"] = "true"
        }
        release {
            buildConfigField("String", "API_HOST", "\"$releaseApiHost\"")
            // El APK publicado solo habla HTTPS/WSS con el servidor: se bloquea cualquier HTTP plano.
            manifestPlaceholders["usesCleartextTraffic"] = "false"
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    defaultConfig {
        applicationId = "com.example.smartdrop"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "1.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation ("com.squareup.retrofit2:converter-gson:2.9.0")
    // converter-gson trae Gson 2.8.5 (CVE-2022-25647); se fuerza una versión corregida.
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.github.PhilJay:MPAndroidChart:v3.1.0")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.work:work-runtime:2.9.1")


}