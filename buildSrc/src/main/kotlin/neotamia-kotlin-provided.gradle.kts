import org.gradle.api.publish.maven.tasks.AbstractPublishToMaven
import org.gradle.api.publish.maven.tasks.GenerateMavenPom
import org.gradle.api.publish.tasks.GenerateModuleMetadata

plugins {
    // Same order as `neotamia-kotlin`: the Kotlin plugin has to be applied before the Java
    // convention, otherwise `withSourcesJar()` runs before the Kotlin source sets exist and the
    // sources JAR gets `main/`-prefixed paths without resources.
    kotlin("jvm")
    id("neotamia-java")
}

// Kotlin for a module whose consumers provide the stdlib themselves: the extensions of a Java
// library, or a Kotlin library for a loader that already ships Kotlin (Fabric, NeoForge, ...).
//
// `compileOnly` keeps the stdlib out of `apiElements` and `runtimeElements`, so it never reaches the
// POM nor the `.module` and the consumer resolves its own version. That is the whole point of the
// convention, and also its risk: a stray `implementation(kotlin("stdlib"))` would silently publish
// the runtime again, which is why `checkNoKotlinRuntime` below verifies the declarations *and* the
// generated metadata. Do not use this convention for an application or a standalone library, where
// nothing provides the stdlib: consumers then fail with
// `NoClassDefFoundError: kotlin/jvm/internal/Intrinsics`. Apply `neotamia-kotlin` instead.
dependencies {
    compileOnly(kotlin("stdlib"))

    // The tests do run the extensions, so the stdlib is a real test dependency.
    testImplementation(kotlin("stdlib"))
    testImplementation(kotlin("test"))
}

// Reads the declarations of the two publication configurations: what they expose is what ends up
// in the POM and the `.module`. The version may be absent (the Kotlin plugin aligns it), hence the
// conditional suffix.
fun kotlinStdlibDeclarations(configuration: String): List<String> =
    configurations.getByName(configuration).allDependencies
        .filter { it.group == "org.jetbrains.kotlin" && it.name.startsWith("kotlin-stdlib") }
        .map { "${it.group}:${it.name}" + (it.version?.let { version -> ":$version" } ?: "") }

val checkNoKotlinRuntime = tasks.register<CheckNoKotlinRuntimeTask>("checkNoKotlinRuntime") {
    group = "verification"
    description = "Fails when the Kotlin stdlib would be published by this module."

    providedPluginId.set("neotamia-kotlin-provided")
    runtimePluginId.set("neotamia-kotlin")

    metadataFiles.from(
        tasks.withType<GenerateMavenPom>(),
        tasks.withType<GenerateModuleMetadata>(),
    )
}

// The POM and the `.module` are inputs, so they are generated before this task runs whenever the
// module applies `neotamia-publish`. Reading them keeps the check honest: it sees what the
// publication really emits, not what this script believes it configured. A task collection is a
// live file collection, so a publication declared after this plugin is still picked up.

tasks.named("check") {
    dependsOn(checkNoKotlinRuntime)
}

// A manual `publish` / `publishToMavenLocal` must not be able to bypass the control.
tasks.withType<AbstractPublishToMaven>().configureEach {
    dependsOn(checkNoKotlinRuntime)
}

project.afterEvaluate {
    checkNoKotlinRuntime.configure {
        moduleCoordinates.set(
            "${project.group}:${mavenArtifactId(TEMPLATE_NAME, project.path, project.name)}",
        )
        apiElementsDependencies.set(kotlinStdlibDeclarations("apiElements"))
        runtimeElementsDependencies.set(kotlinStdlibDeclarations("runtimeElements"))
    }
}
