plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    api(project(":game-core"))
    api(project(":mechanics-grid"))
    api(project(":mechanics-drop"))
    api(project(":mechanics-merge"))
    api(project(":mechanics-transport"))
    testImplementation(libs.junit)
}
