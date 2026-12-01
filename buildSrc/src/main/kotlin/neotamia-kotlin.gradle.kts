plugins {
    // `kotlin("jvm")` is applied before the Java convention on purpose: `java.withSourcesJar()`
    // must be configured after the Kotlin plugin. When the `java` plugin is configured first, the
    // sources JAR is built from `main/re/...` instead of `re/...`, every file shows up twice in the
    // `sourcesElements` variant and the resources are dropped.
    kotlin("jvm")
    id("neotamia-java")
}

// Production Kotlin needs the stdlib at runtime, so it is declared as `implementation` and ends up
// as a runtime dependency in the POM: the template is also used for applications, and the metadata
// must tell the truth. Libraries running inside an environment that already provides the stdlib
// (Fabric, NeoForge, a Paper plugin embedding it, ...) can opt out with
// `-Pneotamia.kotlin.stdlib=provided`, which keeps the stdlib off the published classpath and out of
// the POM. Using that flag for a plain application makes the consumer fail with
// `NoClassDefFoundError: kotlin/jvm/internal/Intrinsics` unless it provides the stdlib itself.
// `-Pneotamia.kotlin.stdlib=provided`, or `-Dneotamia.kotlin.stdlib=provided` for symmetry with
// the other `-D` switches of this build.
val stdlibMode = providers.gradleProperty(KOTLIN_STDLIB_PROPERTY).orNull
    ?: providers.systemProperty(KOTLIN_STDLIB_PROPERTY).orNull
val stdlibProvided = stdlibMode == "provided"

dependencies {
    if (stdlibProvided) {
        compileOnly(kotlin("stdlib"))
        testImplementation(kotlin("stdlib"))
    } else {
        implementation(kotlin("stdlib"))
    }

    testImplementation(kotlin("test"))
}
