plugins {
    // Kotlin 2.5.0 is used only for this host smoke test so it can run on the
    // installed JDK 25 / Gradle 9.x. It is independent of the future Android build.
    kotlin("jvm") version "2.5.0"
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("net.java.dev.jna:jna:5.15.0")
}

// Use the JDK that Gradle is already running on (no toolchain auto-download).
// Target an LTS-compatible bytecode level so the smoke test does not require
// a specific JDK version to be installed.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

application {
    mainClass.set("SmokeKt")
}

// Include generated UniFFI Kotlin binding from rust-core (read-only source)
sourceSets {
    main {
        kotlin.srcDir("../../rust-core/bindings/kotlin")
    }
}

tasks.register<JavaExec>("runSmoke") {
    group = "verification"
    description = "Runs host JVM smoke test against generated UniFFI binding"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("SmokeKt")
    val dllDir = project.file("../../rust-core/target/debug").absolutePath
    jvmArgs("-Djna.library.path=$dllDir", "--enable-native-access=ALL-UNNAMED")
    environment("PATH", dllDir + File.pathSeparator + (System.getenv("PATH") ?: ""))
}
