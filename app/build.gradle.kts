plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.chhsiching.glmquotanotify"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.chhsiching.glmquotanotify"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    // The debug application id carries the .debug suffix so a debug build stands
    // beside the release build on a phone.
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // The scenario folder at the repository root serves twice, so one file drives
    // the JVM unit tests and the on-device runner of the debug build:
    //   - test resources: the unit tests read /normal.json from the classpath;
    //   - debug assets: SeamActivity reads file:///android_asset/normal.json.
    sourceSets {
        getByName("test") {
            resources.srcDir(rootDir.resolve("scenarios"))
        }
        getByName("debug") {
            assets.srcDir(rootDir.resolve("scenarios"))
        }
    }

    testOptions {
        unitTests {
            // Robolectric and the Compose UI test need the packaged resources.
            isIncludeAndroidResources = true
        }
    }
}

// KGP 2.4 removed the kotlinOptions DSL; compiler options go through compilerOptions.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// The shared machine keeps the test heap bounded (see gradle.properties).
tasks.withType<Test>().configureEach {
    maxHeapSize = "1536m"
}
