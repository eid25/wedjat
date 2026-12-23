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

android {
    namespace = "com.eid.wedjat"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.eid.wedjat"
        minSdk = 31
        targetSdk = 35
        versionCode = 12
        versionName = "0.5.0"
        // The emulator that runs the UI checks is x86_64; a release stays arm64 only.
        val ciAbi = providers.gradleProperty("ciAbi").orNull == "true"
        ndk { abiFilters += if (ciAbi) listOf("arm64-v8a", "x86_64") else listOf("arm64-v8a") }
    }


    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                // The accessibility scan reads the UI sources; it needs to find them.
                it.systemProperty("wedjat.projectDir", rootProject.projectDir.absolutePath)
            }
        }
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
    // Only for the CI emulator: an x86_64 GeckoView next to the arm64 one.
    if (providers.gradleProperty("ciAbi").orNull == "true") {
        implementation("org.mozilla.geckoview:geckoview-x86_64:${libs.versions.geckoview.get()}")
    }
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.coroutines.android)
    implementation(libs.mlkit.translate)

    testImplementation(libs.junit)

    // android.jar ships stubs for org.json, and the reader's extraction JSON needs
    // the real parser on the unit-test classpath.
    testImplementation(libs.json)
}
