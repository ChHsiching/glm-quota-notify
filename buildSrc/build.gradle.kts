// Build logic of the project: the release version derived from the pushed tag.
// Compiled before the app module, so app/build.gradle.kts can call it at
// configuration time, and unit-tested like any other code.
plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
}

dependencies {
    // The house test style (see app/build.gradle.kts): JUnit 4 + Truth.
    testImplementation("junit:junit:4.13.2")
    testImplementation("com.google.truth:truth:1.4.4")
}

tasks.withType<Test>().configureEach {
    // The shared machine keeps the heaps bounded (see gradle.properties).
    maxHeapSize = "512m"
}
