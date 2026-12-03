import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The version of the build comes from the pushed tag (VersionFromTag in
// buildSrc, unit-tested there): a tag v1.2.3 gives versionName 1.2.3 and
// versionCode 10203. Without a tag — a branch — the version is 0.0.0; only
// the release workflow releases, and it refuses off a tag. The fallback code
// is 1, not 0, because AGP refuses a non-positive versionCode; a branch build
// is marked by its versionName alone. A reference that names a tag but does
// not parse fails the build loudly: a release must never ship with the
// fallback version by accident.
val releaseTag: String? =
    providers.environmentVariable("GITHUB_REF").orNull
        ?.takeIf { it.startsWith("refs/tags/") }
        ?: io.github.chhsiching.glmquotanotify.versioning.HeadTag.of(rootProject.projectDir)
val releaseVersion = io.github.chhsiching.glmquotanotify.versioning.VersionFromTag.fromTag(releaseTag)
if (releaseTag != null && releaseVersion == null) {
    throw GradleException(
        "Cannot derive the release version from the tag '$releaseTag': expected " +
            "vMAJOR.MINOR.PATCH, each part 0..99, for example v1.2.3."
    )
}

// Release signing. Sources, highest precedence first:
//   1. RELEASE_KEYSTORE / RELEASE_KEYSTORE_PASSWORD / RELEASE_KEY_ALIAS /
//      RELEASE_KEY_PASSWORD environment variables (GitHub Actions, where the
//      first holds the keystore as a base64 string the workflow writes to a
//      file first).
//   2. signing.properties in the repository root, gitignored (local builds):
//      keystore.file / keystore.password / key.alias / key.password.
// With none of the four set, assembleRelease produces an unsigned APK and says
// so; with some set, the build fails naming the ones missing.
val signingKeys: List<Pair<String, String>> = listOf(
    "RELEASE_KEYSTORE" to "keystore.file",
    "RELEASE_KEYSTORE_PASSWORD" to "keystore.password",
    "RELEASE_KEY_ALIAS" to "key.alias",
    "RELEASE_KEY_PASSWORD" to "key.password",
)
val releaseSigning: List<Pair<String, String>?> = run {
    val props = Properties()
    val propsFile = rootProject.file("signing.properties")
    if (propsFile.exists()) propsFile.inputStream().use { props.load(it) }
    signingKeys.map { (envVar, propKey) ->
        providers.environmentVariable(envVar).orNull?.takeIf { it.isNotBlank() }
            ?.let { envVar to it }
            ?: props.getProperty(propKey)?.takeIf { it.isNotBlank() }?.let { envVar to it }
    }
}
val missingSigning = signingKeys
    .mapIndexed { i, (envVar, propKey) -> if (releaseSigning[i] == null) "$envVar (signing.properties: $propKey)" else null }
    .filterNotNull()
when (releaseSigning.count { it == null }) {
    4 -> {} // no credentials configured: the release APK builds unsigned
    0 -> require(file(releaseSigning[0]!!.second).isFile) {
        "Release signing: the keystore file is not found: ${releaseSigning[0]!!.second}"
    }
    else -> throw GradleException(
        "Release signing is partially configured. Missing: " +
            missingSigning.joinToString("; ") +
            ". Set all four, or none to build unsigned."
    )
}

android {
    namespace = "io.github.chhsiching.glmquotanotify"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.chhsiching.glmquotanotify"
        minSdk = 29
        targetSdk = 36
        versionCode = releaseVersion?.code ?: 1
        versionName = releaseVersion?.name ?: "0.0.0"
    }

    signingConfigs {
        if (releaseSigning[0] != null) {
            create("release") {
                storeFile = file(releaseSigning[0]!!.second)
                storePassword = releaseSigning[1]!!.second
                keyAlias = releaseSigning[2]!!.second
                keyPassword = releaseSigning[3]!!.second
            }
        }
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
            if (releaseSigning[0] != null) {
                signingConfig = signingConfigs.getByName("release")
            }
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

// The unsigned path says so: with no credentials configured, assembleRelease
// prints what it produced, so an unsigned APK is never mistaken for signed.
if (releaseSigning[0] == null) {
    tasks.matching { it.name == "assembleRelease" }.configureEach {
        doLast {
            logger.lifecycle(
                "Release signing: none of the four credentials is set, so the release " +
                    "APK is UNSIGNED (app/build/outputs/apk/release/app-release-unsigned.apk)."
            )
        }
    }
}
