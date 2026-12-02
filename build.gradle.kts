// Two build-wide rules live here, because no single module can enforce them.
//
// 1. Every module that applies `neotamia-kotlin-provided` registers a `checkNoKotlinRuntime` task.
//    This aggregator collects them, so that one publication waits for all of them: a module must not
//    publish while another one still leaks the Kotlin runtime.
//
// 2. Publishing is opt-in: a module becomes publishable by applying `neotamia-publish`. With no
//    opt-in at all there is no `publish` task to run, so Gradle already fails on its own with
//    "Task 'publish' not found"; that guard is not what makes the build fail, it is what makes it
//    fail legibly, explaining the convention instead of leaving a missing-task error in the CI log.

// `<prefix>-publish` makes every publish task depend on this aggregator, which depends on the check
// of every module: the task collection is live, so a module configured later is still picked up.
// The aggregator carries neither `group` nor `description` on purpose: `CheckNoKotlinRuntimeTask`
// already declares them, and this task exists only as a dependency target.
tasks.register("checkNoKotlinRuntime") {
    dependsOn(subprojects.map { it.tasks.withType(CheckNoKotlinRuntimeTask::class.java) })
}

val publishPluginId = "neotamia-publish"

gradle.projectsEvaluated {
    val requested = gradle.startParameter.taskNames
        .filter { it.substringAfterLast(':').startsWith("publish") }
    if (requested.isEmpty() || subprojects.any { it.plugins.hasPlugin(publishPluginId) }) {
        return@projectsEvaluated
    }

    throw GradleException(
        buildString {
            appendLine("Cannot run ${requested.joinToString(", ")}: no module applies the `$publishPluginId` plugin.")
            appendLine()
            appendLine("Publishing is opt-in so that modules which are not meant to be distributed never publish")
            appendLine("by accident. To make a module publishable, apply the plugin next to its language convention:")
            appendLine()
            appendLine("    plugins {")
            appendLine("        id(\"neotamia-java\")   // or id(\"neotamia-kotlin\")")
            appendLine("        id(\"$publishPluginId\")")
            appendLine("    }")
            appendLine()
            appendLine("Then run `./gradlew publish -Drepository.name=snapshots`.")
        }
    )
}
