import org.gradle.internal.extensions.stdlib.capitalized

plugins {
    // Publishing is opt-in: a module gets a publication only when it applies this plugin. Projects
    // that are not meant to be distributed never publish anything by accident, and `publish` fails
    // loudly instead of succeeding without publishing, see the check in the root build script.
    `maven-publish`
}

// `components["java"]` only exists once the Java plugin is applied, so the publication is created
// from that callback. The coordinates are *not* read from `base.archivesName`: the Java convention
// sets the archive name in its own body, which runs after this callback when `-publish` is listed
// before `-java`/`-kotlin` in the `plugins {}` block, which used to publish the project under its
// bare project name (`core`). `mavenArtifactId` always derives the same name from the project path.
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
                artifactId = mavenArtifactId(TEMPLATE_NAME, project.path, project.name)
                pom {
                    name = "$TEMPLATE_DISPLAY_NAME ${project.name}"
                    description = "$TEMPLATE_TITLE, ${project.name} module."
                    url = "https://github.com/$TEMPLATE_REPO"
                    developers {
                        developer {
                            id = TEMPLATE_OWNER
                            url = "https://github.com/$TEMPLATE_OWNER"
                        }
                    }
                    scm {
                        connection = "scm:git:https://github.com/$TEMPLATE_REPO.git"
                        developerConnection = "scm:git:ssh://git@github.com:$TEMPLATE_REPO.git"
                        url = "https://github.com/$TEMPLATE_REPO"
                    }
                }
                // javadoc & sources jars already added with `components["java"]`
                from(components["java"])
            }
        }
    }
}
