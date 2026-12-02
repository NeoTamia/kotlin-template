import org.gradle.api.publish.maven.tasks.AbstractPublishToMaven
import org.gradle.internal.extensions.stdlib.capitalized

plugins {
    // Publishing is opt-in: a module gets a publication only when it applies this plugin. Projects
    // that are not meant to be distributed never publish anything by accident; and with no opt-in
    // there is no `publish` task at all, so Gradle fails on its own, see the guard in the root build
    // script which only makes that failure legible.
    `maven-publish`
}

// No module may publish while another one leaks the Kotlin runtime, so every publication waits for
// the aggregator of the root build script, which depends on every `checkNoKotlinRuntime` of the
// build. It is registered there precisely because no single module can see the others.
//
// The lookup is tolerant on purpose: a generated repository may replace the root build script, and
// `tasks.named()` would then fail at configuration time, before anything is published, with a
// missing-task error that has nothing to do with the problem. When the aggregator is absent the
// module keeps its own gate (`neotamia-kotlin-provided` makes its own publications wait for its own
// check) and the build is told once, per module, why the check is not build-wide.
val buildWideKotlinRuntimeCheck = rootProject.tasks.findByName("checkNoKotlinRuntime")

if (buildWideKotlinRuntimeCheck == null) {
    logger.warn(
        "{} applies {} but the root build script registers no `checkNoKotlinRuntime` aggregator: " +
            "the Kotlin runtime check of this module still guards its own publications, but not the " +
            "publications of the other modules of the build.",
        project.path,
        "neotamia-publish",
    )
} else {
    tasks.withType<AbstractPublishToMaven>().configureEach {
        dependsOn(buildWideKotlinRuntimeCheck)
    }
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
