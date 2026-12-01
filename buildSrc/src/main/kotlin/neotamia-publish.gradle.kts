import org.gradle.internal.extensions.stdlib.capitalized

plugins {
    // Publishing is opt-in: a module gets a publication only when it applies this plugin. Projects
    // that are not meant to be distributed never publish anything by accident, and `publish` fails
    // loudly instead of succeeding without publishing, see the check in the root build script.
    `maven-publish`
}

// Configure once the Java plugin is there, so that applying this plugin before `neotamia-java`
// (or `neotamia-kotlin`) cannot capture an incomplete component.
plugins.withId("java") {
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

        publications {
            create<MavenPublication>("mavenJava") {
                // `base` is not applied by `maven-publish`, hence the explicit lookup. The archive
                // name keeps the template's casing, the artifact coordinate is kebab-case.
                artifactId = extensions.getByType<BasePluginExtension>().archivesName.get()
                    .replace(Regex("(?<=[a-z])(?=[A-Z])"), "-")
                    .lowercase()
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
