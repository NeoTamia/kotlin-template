import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.MavenPublishBaseExtension
import com.vanniktech.maven.publish.SourcesJar
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.tasks.AbstractPublishToMaven
import org.gradle.internal.extensions.stdlib.capitalized

// Publishing is opt-in: a module gets a publication only when it applies this plugin. Projects that
// are not meant to be distributed never publish anything by accident; and with no opt-in there is no
// `publish` task at all, so Gradle fails with `Task 'publish' not found`.
//
// `com.vanniktech.maven.publish` applies `maven-publish` itself and adds the Maven Central target and
// the POM on top of it, so `maven-publish` is not listed anywhere. It is applied from the `java`
// callback below and not from a `plugins {}` block on purpose: on its own it configures a publication
// for the platform it detects in its own `afterEvaluate` (`java-platform` is one of them), so a module
// that applies this plugin without Java would publish with the default coordinates and no POM.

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
// project asks for it with `-PmavenCentral=true`: the tag-only Central step of the publish workflow
// is the only place that passes it.
//
// Credentials never enable it. A developer who keeps a Central token in `~/.gradle/gradle.properties`
// must still reach `repo.neotamia.re` only, and CI exports the org secrets as
// `ORG_GRADLE_PROJECT_*` to every step, including the snapshot ones. Registering the target
// unconditionally would also put its upload in the `publish` task graph, where every project that
// publishes to `repo.neotamia.re` only would then fail with `mavenCentralUsername not found`.
//
// The plugin's own `mavenCentralPublishing` property registers the same repository, so it wins when
// set: calling `publishToMavenCentral` as well would declare the repository twice.
val mavenCentralPublishing = providers.gradleProperty("mavenCentralPublishing").map { it.toBoolean() }
val mavenCentral = providers.gradleProperty("mavenCentral").map { it.toBoolean() }.getOrElse(false)

// Central only accepts releases, and the plugin would quietly send a snapshot to the Central snapshot
// repository instead, so a snapshot build that asks for Central fails here, with the version.
if (mavenCentral || mavenCentralPublishing.getOrElse(false)) {
    check(!project.version.toString().endsWith("-SNAPSHOT")) {
        "${project.path} is version ${project.version}: Maven Central never receives a snapshot. " +
            "Drop -PmavenCentral=true (and mavenCentralPublishing) from the snapshot build."
    }
}

// Signing is what Central requires, and it is configured only when a key is available: a
// `publishToMavenLocal` (or a `publish` to `repo.neotamia.re`) without credentials still works.
// CI provides the key as `ORG_GRADLE_PROJECT_signingInMemoryKey` and its passphrase as
// `ORG_GRADLE_PROJECT_signingInMemoryKeyPassword`.
//
// The key also has to have content: an unset CI secret is exported as an empty
// `ORG_GRADLE_PROJECT_signingInMemoryKey`, which Gradle reports as a present but blank property, and
// the in-memory PGP keys of the plugin then fail with `Could not read PGP secret key`.
val signingInMemoryKey = providers.gradleProperty("signingInMemoryKey").map { it.trim() }.getOrElse("")

// The plugin signs on its own when `RELEASE_SIGNING_ENABLED` or `signAllPublications` is set, and
// finalizes its `signing` property while doing so, so a second `signAllPublications()` from here
// fails with `The value for this property is final`.
val signingEnabledByPlugin =
    providers.gradleProperty("signAllPublications").map { it.toBoolean() }.getOrElse(false) ||
        providers.gradleProperty("RELEASE_SIGNING_ENABLED").map { it.toBoolean() }.getOrElse(false)

// `components["java"]` only exists once the Java plugin is applied, so the publication is created
// from that callback: a module that applies this plugin without Java (`java-platform`, an aggregator)
// publishes nothing, exactly as before the Maven Central work. The plugin is applied here too, so
// that its own platform detection never runs for such a module; `maven-publish` comes with it.
//
// The coordinates are *not* read from `base.archivesName`: the Java convention sets the archive name
// in its own body, which runs after this callback when `-publish` is listed before `-java`/`-kotlin`
// in the `plugins {}` block, which used to publish the project under its bare project name (`core`).
// `mavenArtifactId` always derives the same name from the project path.
plugins.withId("java") {
    plugins.apply("com.vanniktech.maven.publish")

    extensions.configure<PublishingExtension> {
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

    extensions.configure<MavenPublishBaseExtension> {
        // Same artifactId as before, and independent of the plugin order for the reason above.
        coordinates(artifactId = mavenArtifactId(TEMPLATE_NAME, project.path, project.name))

        if (mavenCentral && !mavenCentralPublishing.getOrElse(false)) {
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

    // Signing is what Central requires, and it is configured only when a real key is available, and
    // only when the plugin did not enable it already for the reason above.
    if (signingInMemoryKey.isNotEmpty() && !signingEnabledByPlugin) {
        extensions.configure<MavenPublishBaseExtension> {
            signAllPublications()
        }
    }
}
