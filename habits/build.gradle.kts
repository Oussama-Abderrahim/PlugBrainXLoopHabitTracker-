import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The habits that unlock distractive apps. Plain Kotlin, like :blocking, so the rules are tested
// without a device.
plugins {
    alias(libs.plugins.kotlin.jvm)
    // Lets Android Lint check this module when app runs lint with checkDependencies.
    alias(libs.plugins.android.lint)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.kover)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(kotlin("test"))
}
