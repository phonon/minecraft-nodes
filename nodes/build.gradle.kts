/*
 * Build script for Phonon Nodes server plugin.
 *
 * Target Minecraft version is selected via Gradle property, e.g.:
 *   ./gradlew build -P 1.21          (default: 1.21)
 *   ./gradlew build -P mcVersion=1.21.4 -P paperVersion=1.21.4-R0.1-SNAPSHOT
 *   ./gradlew build -P mcVersion=26.2 -P paperVersion=26.2-R0.1-SNAPSHOT
 *
 * Paper API is resolved from repo.papermc.io. Any Paper version can be
 * targeted — there is no version whitelist.
 */

import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

// disable default versioning
version = ""

// custom versioning flag
val VERSION = "0.0.10"

// jvm target (Paper 1.21+ requires Java 21)
val JVM = 21

// base of output jar name
val OUTPUT_JAR_NAME = "nodes"

// Minecraft version target (default 1.21)
val MC_VERSION = project.findProperty("mcVersion")?.toString() ?: "1.21"

// Paper API version (overridable; default derived from MC_VERSION)
val PAPER_VERSION = project.findProperty("paperVersion")?.toString() ?: when (MC_VERSION) {
    "1.12" -> "1.12.2-R0.1-SNAPSHOT"
    "1.16" -> "1.16.5-R0.1-SNAPSHOT"
    "1.18" -> "1.18.1-R0.1-SNAPSHOT"
    "1.21" -> "1.21.4-R0.1-SNAPSHOT"
    else -> "${MC_VERSION}-R0.1-SNAPSHOT"
}

// Paper repository group depends on version
val PAPER_GROUP = if (MC_VERSION in setOf("1.12", "1.16")) {
    "com.destroystokyo.paper"
} else {
    "io.papermc.paper"
}

plugins {
    // Apply the Kotlin JVM plugin to add support for Kotlin.
    id("org.jetbrains.kotlin.jvm") version "1.9.23"
    id("com.github.johnrengelman.shadow") version "7.0.0"

    // Apply the application plugin to add support for a CLI application.
    application
}

repositories {
    // mavenCentral for standard libraries
    mavenCentral()

    // paper (repo.papermc.io; papermc.io returns 403 for SNAPSHOT metadata)
    maven {
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
    // protocol lib (nametag packets)
    maven {
        url = uri("https://repo.dmulloy2.net/nexus/repository/public/")
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(JVM))
    }
}

configurations {
    create("resolvableImplementation") {
        isCanBeResolved = true
        isCanBeConsumed = true
    }
}

dependencies {
    // Align versions of all Kotlin components
    compileOnly(platform("org.jetbrains.kotlin:kotlin-bom"))

    // Use the Kotlin JDK 8 standard library.
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
    if (project.hasProperty("no-kotlin") == false) { // shadow kotlin unless "no-kotlin" flag
        configurations["resolvableImplementation"]("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
    }

    // google json
    compileOnly("com.google.code.gson:gson:2.8.6")
    configurations["resolvableImplementation"]("com.google.code.gson:gson:2.8.6")

    // put spigot/paper on path otherwise kotlin vs code plugin screeches
    api("${PAPER_GROUP}:paper-api:${PAPER_VERSION}")

    // protocol lib (nametag packets)
    compileOnly("com.comphenix.protocol:ProtocolLib:4.5.0")

    // Use the Kotlin test library.
    testImplementation("org.jetbrains.kotlin:kotlin-test")

    // Use the Kotlin JUnit integration.
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit")
}

application {
    // Define the main class for the application.
    mainClassName = "phonon.nodes.NodesPluginKt"
}

tasks.withType<KotlinCompile> {
    // Emit Java 17 bytecode so the Shadow plugin's bundled ASM can process the classes
    // (Paper 1.21+ runs on Java 21, but Java 17 bytecode is fully compatible there).
    kotlinOptions.jvmTarget = "17"
    kotlinOptions.freeCompilerArgs = listOf("-Xallow-result-return-type")
}

tasks {
    named<ShadowJar>("shadowJar") {
        classifier = ""
        configurations = mutableListOf(project.configurations.named("resolvableImplementation").get())
        relocate("com.google", "nodes.shadow.gson")
    }

    build {
        dependsOn(shadowJar)
    }

    test {
        testLogging.showStandardStreams = true
    }
}

// filter plugin.yml so api-version matches the build target
tasks.named<ProcessResources>("processResources") {
    filesMatching("plugin.yml") {
        filter { line: String -> line.replace("@api-version@", MC_VERSION) }
    }
}

gradle.taskGraph.whenReady {
    tasks {
        named<ShadowJar>("shadowJar") {
            // output a stable nodes.jar so dependent modules (e.g. ports) can resolve it
            baseName = OUTPUT_JAR_NAME
            minimize() // FOR PRODUCTION USE MINIMIZE
        }
    }
}
