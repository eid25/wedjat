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
        versionCode = 14
        versionName = "0.6.2"
        // The emulator that runs the UI checks is x86_64; a release stays arm64 only.
        val ciAbi = providers.gradleProperty("ciAbi").orNull == "true"
        ndk { abiFilters += if (ciAbi) listOf("arm64-v8a", "x86_64") else listOf("arm64-v8a") }
    }


    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.systemProperty("robolectric.graphicsMode", "NATIVE") }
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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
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
    implementation("com.google.zxing:core:3.5.3")

    testImplementation(libs.junit)

    // android.jar ships stubs for org.json, and the reader's extraction JSON needs
    // the real parser on the unit-test classpath.
    testImplementation(libs.json)
}

// Fail loudly instead of silently producing an unsigned release APK when
// keys/keystore.properties or the referenced keystore file is missing.
gradle.taskGraph.whenReady {
    val buildingRelease = allTasks.any { task ->
        task.project.path == project.path && (
            task.name.equals("assembleRelease", ignoreCase = true) ||
                task.name.equals("bundleRelease", ignoreCase = true) ||
                task.name.equals("packageRelease", ignoreCase = true) ||
                task.name.equals("signReleaseBundle", ignoreCase = true)
            )
    }
    if (!buildingRelease) return@whenReady
    val requiredKeys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val missing = requiredKeys.filter { keystoreProps.getProperty(it).isNullOrBlank() }
    if (!keystorePropsFile.exists() || missing.isNotEmpty()) {
        throw GradleException(
            "Release build requires keys/keystore.properties with storeFile, storePassword, keyAlias, and keyPassword.",
        )
    }
    val ksFile = rootProject.file(keystoreProps.getProperty("storeFile"))
    if (!ksFile.exists()) {
        throw GradleException("Release keystore file not found: ${ksFile.path}")
    }
}
