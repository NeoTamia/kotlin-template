import com.diffplug.spotless.LineEnding
import org.gradle.api.tasks.testing.logging.TestLogEvent
import org.gradle.internal.extensions.stdlib.capitalized

plugins {
    // `kotlin("jvm")` must be applied before `java-library` (and therefore before
    // `java.withSourcesJar()`): when the `java` plugin is configured first, the sources JAR
    // is built from `main/re/...` instead of `re/...`, every file shows up twice in the
    // `sourcesElements` variant and the resources are dropped.
    kotlin("jvm")
    idea
    jacoco
    `maven-publish`
    // Plain library: no shaded / fat JAR and no `shadowRuntimeElements` variant. Embedding
    // and relocating dependencies is the responsibility of the final consumer.
    `java-library`
    id("com.diffplug.spotless")
    id("io.github.ben-manes.versions")
}

val baseGroup = "re.neotamia.kotlintemplate"
group = when {
    project.path.startsWith(":modules:core") -> "$baseGroup.core"
    else -> baseGroup
}
version = findProperty("version")!!

val moduleName = project.path.removePrefix(":modules").replace(":", "-")
val baseName = if (moduleName == "-" || moduleName.isEmpty()) "kotlin-template" else "kotlin-template$moduleName"
base {
    archivesName.set(baseName)
}

repositories {
    mavenCentral()
    mavenLocal()
    maven("https://jitpack.io") {
        name = "jitpack"
    }
    maven("https://repo.neotamia.re/releases") {
        name = "neotamiaReleases"
    }
    maven("https://repo.neotamia.re/snapshots") {
        name = "neotamiaSnapshots"
    }
    maven("https://repo.neotamia.re/private") {
        name = "neotamiaPrivate"
    }
}

// `kotlin.stdlib.default.dependency=false` (see gradle.properties) keeps the Kotlin plugin from
// adding the stdlib everywhere. A module that ships Kotlin in `main` must declare the stdlib as
// an `implementation` dependency so it is published in the POM / module metadata as a runtime
// dependency; a Java-only module, or a module with Kotlin in tests only, must not expose it on
// the `main` classpath.
val hasKotlinMainSources = listOf("src/main/kotlin", "src/main/java").any { sourceRoot ->
    layout.projectDirectory
        .dir(sourceRoot)
        .asFileTree
        .matching { include("**/*.kt") }
        .files
        .isNotEmpty()
}

dependencies {
    if (hasKotlinMainSources) {
        implementation(kotlin("stdlib"))
    }

    testImplementation(kotlin("test"))
}

java {
    withSourcesJar()
    withJavadocJar()
}

kotlin {
    jvmToolchain(21)
}

spotless {
    isEnforceCheck = findProperty("spotless.enforceCheck")?.toString()?.toBoolean() ?: true
    lineEndings = LineEnding.UNIX

    java {
        toggleOffOn()
        targetExclude("**/src/test/**")

        removeUnusedImports()
        // Cleanthat will refactor your code, but it may break your style: apply it before your formatter
        cleanthat()
        formatAnnotations()
    }

    kotlin {
        toggleOffOn()
        targetExclude("**/src/test/**")

        ktlint()
    }

    kotlinGradle {
        toggleOffOn()
        target("*.gradle.kts")
        ktlint()
    }
}

val copyJars = tasks.register<Copy>("copyJars") {
    group = "publishing"
    description = "Copies the published library JAR to a local directory."
    from(tasks.jar)
    enabled = false
}

project.afterEvaluate {
    if (project.extra.has("localJarRepo")) {
        copyJars.configure {
            into(rootProject.layout.buildDirectory.dir("repo"))
            enabled = true
        }
    }
}

tasks.build {
    finalizedBy(copyJars)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()

    testLogging {
        events(
            TestLogEvent.FAILED,
            TestLogEvent.PASSED,
            TestLogEvent.SKIPPED
        )
    }
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

project.afterEvaluate {
    if (project.extra.has("publish")) {
        publishing {
            repositories {
                mavenLocal()
                maven {
                    val repository = System.getProperty("repository.name", "snapshots")
                    name = "neotamia${repository.capitalized()}"
                    url = uri("https://repo.neotamia.re/$repository")
                    credentials(PasswordCredentials::class) {
                        username = (findProperty("${name}Username") ?: System.getenv("MAVEN_USERNAME")) as String?
                        password = (findProperty("${name}Password") ?: System.getenv("MAVEN_PASSWORD")) as String?
                    }
                }
            }
        }

        publishing {
            publications {
                create<MavenPublication>("mavenJava") {
                    val kebabName = baseName.replace(Regex("(?<=[a-z])(?=[A-Z])"), "-").lowercase()
                    artifactId = kebabName
                    pom {
                        name = "KotlinTemplate ${project.name}"
                        description = "Kotlin Template, ${project.name} module."
                        url = "https://github.com/NeoTamia/kotlin-template"
                        developers {
                            developer {
                                id = "NeoTamia"
                                url = "https://github.com/NeoTamia"
                            }
                        }
                        scm {
                            connection = "scm:git:https://github.com/NeoTamia/kotlin-template.git"
                            developerConnection = "scm:git:ssh://git@github.com:NeoTamia/kotlin-template.git"
                            url = "https://github.com/NeoTamia/kotlin-template"
                        }
                    }
                    // javadoc & sources jars already added with `components["java"]`
                    from(components["java"])
                }
            }
        }
    }
}
