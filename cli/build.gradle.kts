plugins {
    kotlin("jvm") version "2.5.0"
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

kotlin {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
}

dependencies {
    testImplementation(kotlin("test"))
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.5.0")
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("mirror.cli.CliKt")
}

// Keep earlier application names out of incremental installations and archives.
tasks.startScripts {
    outputDir = layout.buildDirectory.dir("scripts-$applicationName").get().asFile
}

distributions {
    main {
        contents { from("../LICENSE", "../NOTICE") }
    }
}

providers.gradleProperty("canvas.installDir").orNull?.let { location ->
    tasks.installDist {
        into(location)
    }
}
