import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val keystorePropsFile = rootProject.file("keys/keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

/**
 * A release APK without a signature is not a release. If the keystore file is
 * missing, fail loudly instead of producing an unsigned APK that looks fine.
 */
val releaseSigningReady: () -> Boolean = {
    val store = keystoreProps.getProperty("storeFile")
    keystoreProps.isNotEmpty() && !store.isNullOrBlank() && rootProject.file(store).exists()
}
gradle.taskGraph.whenReady {
    val wantsRelease = allTasks.any {
        it.name == "assembleRelease" || it.name == "bundleRelease" || it.name == "packageRelease"
    }
    if (wantsRelease && !releaseSigningReady()) {
        throw GradleException(
            "Release build needs keys/keystore.properties and the keystore file it points at. " +
                "Refusing to produce an unsigned release APK.",
        )
    }
}

android {
    namespace = "com.eid.wedjat"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.eid.wedjat"
        minSdk = 31
        targetSdk = 35
        versionCode = 5
        versionName = "0.4.0"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // The default pattern drops every directory starting with "_", which would
    // silently strip uBlock Origin's _locales from the APK and break the extension.
    androidResources {
        ignoreAssetsPattern = "!.svn:!.git:!.ds_store:!*.scc:.*:!CVS:!thumbs.db:!picasa.ini:!*~"
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs { useLegacyPackaging = true }
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.geckoview)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.coroutines.android)
    implementation(libs.mlkit.translate)

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
