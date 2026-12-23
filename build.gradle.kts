import org.gradle.api.attributes.java.TargetJvmVersion
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.zip.ZipFile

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

configurations.configureEach {
    resolutionStrategy {
        force("org.yaml:snakeyaml:1.33")
    }
    if (isCanBeResolved) {
        attributes {
            attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 21)
        }
    }
}

dependencies {
    compileOnly("com.velocitypowered:velocity-api:3.5.0-SNAPSHOT")
    compileOnly("org.spigotmc:spigot-api:1.8.8-R0.1-SNAPSHOT")
    compileOnly("com.github.Mirik9724:MirikAPI:v0.1.5.10")
    testImplementation("com.github.Mirik9724:MirikAPI:v0.1.5.10")
    testImplementation(kotlin("test"))
    testImplementation("org.yaml:snakeyaml:1.33")
}

kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
        freeCompilerArgs.add("-Xjdk-release=1.8")
    }
}

tasks {
    val verifyJarContents by registering {
        dependsOn(shadowJar)
        doLast {
            val archive = shadowJar.get().archiveFile.get().asFile
            val forbidden = listOf("com/google/gson", "net/Mirik9724/iNeedPlugin/lib", "org/yaml/snakeyaml")
            val offenders = ArrayList<String>()
            ZipFile(archive).use { zip ->
                val entries = zip.entries().toList()
                entries.map { it.name }
                    .filter { name -> forbidden.any { name.startsWith(it) } }
                    .forEach { name -> offenders.add("в jar есть $name") }
                entries.filter { it.name.endsWith(".class") }.forEach { entry ->
                    val text = String(zip.getInputStream(entry).use { it.readBytes() }, Charsets.ISO_8859_1)
                    forbidden.forEach { needle ->
                        if (text.contains(needle)) {
                            offenders.add(entry.name + " ссылается на " + needle)
                        }
                    }
                }
            }
            if (offenders.isNotEmpty()) {
                throw GradleException("Недопустимые зависимости в jar:\n" + offenders.joinToString("\n"))
            }
            logger.lifecycle("verifyJarContents: внешних библиотек в jar нет")
        }
    }

    build {
        dependsOn(verifyJarContents)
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

tasks.withType<JavaCompile>().configureEach {
    options.release.set(8)
}
