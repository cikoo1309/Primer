plugins {
    kotlin("jvm") version "2.1.0"
    application
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("net.java.dev.jna:jna:5.15.0")
}

kotlin {
    jvmToolchain(21)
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
    jvmArgs("-Djna.library.path=$dllDir")
    environment("PATH", dllDir + File.pathSeparator + (System.getenv("PATH") ?: ""))
}
