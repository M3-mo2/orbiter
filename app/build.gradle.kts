plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.orbiter.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.orbiter.app"
        minSdk = 21
        targetSdk = 34
        // Overridden by the release workflow from the tag, which is the only place that knows
        // the version. A constant versionCode makes Android refuse to install a newer release
        // over an older one — "app not installed", with nothing explaining why — so the workflow
        // passes -PorbiterVersionCode and -PorbiterVersionName. These are the local-build
        // fallback.
        versionCode = (findProperty("orbiterVersionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (findProperty("orbiterVersionName") as String?) ?: "0.1.0"

        // Old devices have no built-in support for vector drawables.
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        // kotlinx.coroutines, Room and java.time call Java 8 APIs that API 21 lacks;
        // desugaring rewrites them at build time so the same APK runs on API 21..35.
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true

            all {
                // Robolectric starts a real Android runtime per test class. Left to its own
                // devices it opens a pool of forks, and this host caps pids at 2000 with four
                // agents already running, so the failure is `unable to create native thread`
                // rather than a heap exhaustion. One fork, reused, is enough for this suite.
                it.maxParallelForks = 1
                it.forkEvery = 0
                it.maxHeapSize = "1g"
            }
        }
    }

    buildFeatures {
        compose = true
        // The Settings screen reports the version, and the version is only true at build time:
        // it comes from the tag through -PorbiterVersionName. Reading it from a constant is what
        // let twelve releases claim to be 0.1.0.
        buildConfig = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:media"))
    implementation(project(":core:ui"))
    implementation(project(":feature:home"))
    implementation(project(":feature:editor"))
    implementation(project(":feature:export"))
    implementation(project(":feature:assets"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.animation)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.hilt.android)
    kapt(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.navigation.compose)
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.room.testing)

}
