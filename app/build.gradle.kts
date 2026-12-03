import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

// Leer configuración local y credenciales de firma Release desde local.properties (excluido de Git)
val localProps = Properties().apply {
    val lpFile = rootProject.file("local.properties")
    if (lpFile.exists()) {
        lpFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.blockpuzzle.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.blockpuzzle.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 3
        versionName = "1.1.1"

        // Repositorio público de GitHub para auto-actualizaciones desde el teléfono
        buildConfigField("String", "GITHUB_OWNER", "\"refaccionariaguerrero-star\"")
        buildConfigField("String", "GITHUB_REPO", "\"block-puzzle\"")
    }

    signingConfigs {
        create("release") {
            val storePath = localProps.getProperty("BLOCKPUZZLE_STORE_FILE", "")
            if (storePath.isNotBlank()) {
                storeFile = rootProject.file(storePath)
                storePassword = localProps.getProperty("BLOCKPUZZLE_STORE_PASSWORD", "")
                keyAlias = localProps.getProperty("BLOCKPUZZLE_KEY_ALIAS", "blockpuzzle")
                keyPassword = localProps.getProperty("BLOCKPUZZLE_KEY_PASSWORD", "")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            val hasReleaseKey = localProps.getProperty("BLOCKPUZZLE_STORE_FILE", "").isNotBlank()
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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
        aidl = false
        buildConfig = true
        shaders = false
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")

    testImplementation(libs.junit)
}

