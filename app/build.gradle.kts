plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.atlascore.android"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.atlascore.android"
        minSdk = 29
        targetSdk = 35
        versionCode = 4300
        versionName = "4.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val releaseKeystorePath = System.getenv("ATLAS_RELEASE_KEYSTORE")
    val releaseStorePassword = System.getenv("ATLAS_RELEASE_STORE_PASSWORD")
    val releaseKeyAlias = System.getenv("ATLAS_RELEASE_KEY_ALIAS")
    val releaseKeyPassword = System.getenv("ATLAS_RELEASE_KEY_PASSWORD")
    val missingReleaseVars = buildList {
        if (releaseKeystorePath.isNullOrBlank() || !file(releaseKeystorePath).exists()) add("ATLAS_RELEASE_KEYSTORE")
        if (releaseStorePassword.isNullOrBlank()) add("ATLAS_RELEASE_STORE_PASSWORD")
        if (releaseKeyAlias.isNullOrBlank()) add("ATLAS_RELEASE_KEY_ALIAS")
        if (releaseKeyPassword.isNullOrBlank()) add("ATLAS_RELEASE_KEY_PASSWORD")
    }
    val hasReleaseSigning = missingReleaseVars.isEmpty()
    val isReleaseTaskRequested = gradle.startParameter.taskNames.any { task ->
        val t = task.lowercase()
        t.contains("release") && !t.contains("test") && !t.contains("lint")
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystorePath!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                signingConfig = null
                if (isReleaseTaskRequested) {
                    throw org.gradle.api.GradleException(
                        "Atlas Core: faltan variables de firma release (${missingReleaseVars.joinToString(", ")}). " +
                            "No se generará un APK release sin firmar."
                    )
                }
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.documentfile)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.dhizuku.api)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
