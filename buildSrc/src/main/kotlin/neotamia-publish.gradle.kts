import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar
import org.gradle.api.publish.maven.tasks.AbstractPublishToMaven
import org.gradle.internal.extensions.stdlib.capitalized

plugins {
    // Publishing is opt-in: a module gets a publication only when it applies this plugin. Projects
    // that are not meant to be distributed never publish anything by accident; and with no opt-in
    // there is no `publish` task at all, so Gradle fails with `Task 'publish' not found`.
    //
    // `com.vanniktech.maven.publish` applies `maven-publish` itself and adds the Maven Central
    // target and the POM on top of it, so `maven-publish` is not listed here.
    id("com.vanniktech.maven.publish")
}

// No module may publish while another one leaks the Kotlin runtime, so every publication waits for
// the aggregator of the root build script, which depends on every `checkNoKotlinRuntime` of the
// build. It is registered there precisely because no single module can see the others.
//
// `matching {}` and not `named()`/`findByName()`: the collection is resolved when the task graph is
// built, so a root script that forces this project to evaluate first (`evaluationDependsOn`) no
// longer loses the gate, and a generated repository that replaced the root build script does not
// turn a missing task into a configuration failure. When the aggregator is absent the collection is
// simply empty and the module keeps its own gate (`neotamia-kotlin-provided` makes its own
// publications wait for its own check); CONTRIBUTING.md asks generated repositories which replace the
// root build script to keep the aggregator for the same reason.
val buildWideKotlinRuntimeCheck =
    rootProject.tasks.matching { task -> task.name == "checkNoKotlinRuntime" }

tasks.withType<AbstractPublishToMaven>().configureEach {
    dependsOn(buildWideKotlinRuntimeCheck)
}

// The Central upload is not an `AbstractPublishToMaven` alone: the artifacts are staged into
// `build/publishing/mavenCentral` by the `...ToMavenCentralRepository` tasks (gated above), and
// `prepareMavenCentralPublishing` collects them while `enableAutomaticMavenCentralPublishing`
// releases the deployment at the end of the build. Both are gated by name, and so are the two
// lifecycle tasks that call them, so no path to Central skips the check.
// `matching {}` and not `named()`: those tasks only exist when the project publishes to Central.
tasks.matching { task ->
    task.name == "prepareMavenCentralPublishing" ||
        task.name == "enableAutomaticMavenCentralPublishing" ||
        task.name == "publishToMavenCentral" ||
        task.name == "publishAndReleaseToMavenCentral"
}.configureEach {
    dependsOn(buildWideKotlinRuntimeCheck)
}

// Maven Central is an extra target next to `repo.neotamia.re`, and it is registered only when the
// project asks for it: `-PmavenCentral=true` (CI sets it from the `MAVEN_CENTRAL` repository
// variable) or a Central user token in `mavenCentralUsername` (CI exports the org secrets as
// `ORG_GRADLE_PROJECT_*`). Registering it unconditionally would put its upload in the `publish` task
// graph, where every project that publishes to `repo.neotamia.re` only would then fail with
// `mavenCentralUsername not found`.
//
// The plugin's own `mavenCentralPublishing` property registers the same repository, so it wins when
// set: calling `publishToMavenCentral` as well would declare the repository twice.
val mavenCentralPublishing = providers.gradleProperty("mavenCentralPublishing").map { it.toBoolean() }
val mavenCentral =
    !mavenCentralPublishing.getOrElse(false) &&
        (
            providers.gradleProperty("mavenCentral").map { it.toBoolean() }.getOrElse(false) ||
                providers.gradleProperty("mavenCentralUsername").isPresent
        )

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
    }

    mavenPublishing {
        // Same artifactId as before, and independent of the plugin order for the reason above.
        coordinates(artifactId = mavenArtifactId(TEMPLATE_NAME, project.path, project.name))

        if (mavenCentral) {
            // The new Central Portal, and no manual step: the deployment is released at the end of
            // the build once its validation succeeds.
            publishToMavenCentral(automaticRelease = true)
        }

        // The sources and javadoc JARs are already published by `components["java"]`:
        // `<prefix>-java` calls `withSourcesJar()`/`withJavadocJar()`, and the Java component
        // carries both. Asking the plugin for them here would add a second artifact with the same
        // classifier, so both are disabled and the component stays the only source.
        configureBasedOnAppliedPlugins(
            javadocJar = JavadocJar.None(),
            sourcesJar = SourcesJar.None(),
        )

        pom {
            name = "$TEMPLATE_DISPLAY_NAME ${project.name}"
            description = "$TEMPLATE_TITLE, ${project.name} module."
            url = "https://github.com/$TEMPLATE_REPO"
            licenses {
                license {
                    name = TEMPLATE_LICENSE_NAME
                    url = TEMPLATE_LICENSE_URL
                }
            }
            developers {
                developer {
                    id = TEMPLATE_OWNER
                    name = TEMPLATE_OWNER
                    url = "https://github.com/$TEMPLATE_OWNER"
                }
            }
            scm {
                connection = "scm:git:https://github.com/$TEMPLATE_REPO.git"
                developerConnection = "scm:git:ssh://git@github.com:$TEMPLATE_REPO.git"
                url = "https://github.com/$TEMPLATE_REPO"
            }
        }
    }

    // Signing is what Central requires, and it is configured only when a key is available: a
    // `publishToMavenLocal` (or a `publish` to `repo.neotamia.re`) without credentials still works.
    // CI provides the key as `ORG_GRADLE_PROJECT_signingInMemoryKey` and its passphrase as
    // `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword`.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) {
        mavenPublishing {
            signAllPublications()
        }
    }
}
