// Publishing is opt-in: a module becomes publishable by applying `neotamia-publish`. Without it
// Gradle would happily run `publish` while publishing nothing, and the CI would report a
// successful release that never happened. Fail loudly instead.
//
// This only triggers on publish tasks, so `./gradlew build` is never affected.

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
