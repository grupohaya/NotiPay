import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Firma de NotiPay. El keystore y sus contrasenas no van al repositorio (ver .gitignore): las contrasenas se leen
// de keystore.properties (storePassword, keyPassword) en la raiz del proyecto o de las variables KEYSTORE_PASSWORD
// y KEY_PASSWORD. Sin keystore, debug firma con la llave de debug de Android y release sale sin firmar.
val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val notipayKeystore = rootProject.file("notipay.keystore")
val notipayStorePassword: String? = System.getenv("KEYSTORE_PASSWORD") ?: keystoreProps.getProperty("storePassword")
val notipayKeyPassword: String? = System.getenv("KEY_PASSWORD") ?: keystoreProps.getProperty("keyPassword")
val hasNotipayKeystore = notipayKeystore.exists() && notipayStorePassword != null && notipayKeyPassword != null

android {
    namespace = "pe.notipay.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "pe.notipay.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (hasNotipayKeystore) {
            create("release") {
                storeFile = notipayKeystore
                storePassword = notipayStorePassword
                keyAlias = "notipay"
                keyPassword = notipayKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            // Con el keystore de NotiPay, debug firma igual que release para instalarse encima sin desinstalar
            if (hasNotipayKeystore) signingConfig = signingConfigs.getByName("release")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasNotipayKeystore) signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    kotlin {
        jvmToolchain(21)
    }
    // La guia "Como implementarlo" muestra los mismos archivos de docs/integracion (contrato, ejemplos, prompt)
    sourceSets {
        getByName("main") {
            assets.srcDir("../docs/integracion")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // AndroidX dependencies
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.cardview)
    implementation(libs.androidx.work.runtime)

    // Test dependencies
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}
