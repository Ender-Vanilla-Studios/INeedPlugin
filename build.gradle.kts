import org.gradle.api.attributes.java.TargetJvmVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    kotlin("jvm") version "2.5.0"
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-velocity") version "3.1.0"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://jitpack.io")
}

// velocity-api 3.5 требует JVM 21, поэтому атрибут classpath поднимаем до 21,
// а байткод самого плагина остаётся Java 8 (jvmTarget 1.8).
configurations.configureEach {
    if (isCanBeResolved) {
        attributes {
            attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 21)
        }
    }
}

dependencies {
    // Только для компиляции, в итоговый jar не попадает.
    compileOnly("com.velocitypowered:velocity-api:3.5.0-SNAPSHOT")
    // API 1.8.8 - самый старый, поэтому работает и на 1.8.8, и на 1.21.x.
    compileOnly("org.spigotmc:spigot-api:1.8.8-R0.1-SNAPSHOT")
    implementation("com.google.code.gson:gson:2.11.0")
    // MirikAPI - как в whitelist-ultra: только для компиляции, в jar не попадает.
    compileOnly("com.github.Mirik9724:MirikAPI:v0.1.5.10")
    testImplementation(kotlin("test"))
    testImplementation("org.yaml:snakeyaml:2.2")
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        // Байткод Java 8 + запрет на Java 9+ API.
        jvmTarget.set(JvmTarget.JVM_1_8)
        freeCompilerArgs.add("-Xjdk-release=1.8")
    }
}

tasks {
    build {
        dependsOn(shadowJar)
    }

    runVelocity {
        velocityVersion("3.5.0-SNAPSHOT")
    }

    processResources {
        filteringCharset = "UTF-8"
        val props = mapOf("version" to project.version.toString())
        filesMatching(listOf("velocity-plugin.json", "plugin.yml")) {
            expand(props)
        }
    }

    test {
        useJUnitPlatform()
    }
}

// Java-часть тоже собирается под Java 8, но classpath-таргет остаётся 21,
// иначе Gradle не подберёт velocity-api (он требует JVM 21).
tasks.withType<JavaCompile>().configureEach {
    options.release.set(8)
}

tasks.shadowJar {
    relocate("com.google.gson", "net.Mirik9724.iNeedPlugin.lib.gson")
}
