import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * Fails when the Kotlin stdlib would reach the consumers of a module that declares it `compileOnly`.
 *
 * `<prefix>-kotlin-provided` promises that the environment provides the Kotlin runtime. That promise
 * is a declaration, not a guarantee: `compileOnly` is easy to lose to an `implementation(...)` added
 * later, and `compileOnlyApi` reaches the POM and the `.module` without ever appearing on
 * `runtimeClasspath`.
 *
 * `apiElements` and `runtimeElements` are the two configurations the POM and the `.module` are built
 * from, so they catch a wrong declaration; the generated POM and `.module` catch whatever the
 * publication actually emits. Both are task inputs, which keeps the task configuration-cache
 * compatible: nothing here touches the project at execution time.
 */
abstract class CheckNoKotlinRuntimeTask : DefaultTask() {
    /** Coordinates of the checked module, e.g. `re.neotamia.javatemplate.core:java-template-core`. */
    @get:Input
    abstract val moduleCoordinates: Property<String>

    /** Id of the convention applied by this module, e.g. `neotamia-kotlin-provided`. */
    @get:Input
    abstract val providedPluginId: Property<String>

    /** Id of the convention that does ship the runtime, e.g. `neotamia-kotlin`. */
    @get:Input
    abstract val runtimePluginId: Property<String>

    /** `org.jetbrains.kotlin:kotlin-stdlib*` declarations of `apiElements`. */
    @get:Input
    abstract val apiElementsDependencies: ListProperty<String>

    /** `org.jetbrains.kotlin:kotlin-stdlib*` declarations of `runtimeElements`. */
    @get:Input
    abstract val runtimeElementsDependencies: ListProperty<String>

    /** POM and `.module` of the module, only present when it applies a publication plugin. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val metadataFiles: ConfigurableFileCollection

    init {
        group = "verification"
        description = "Fails when the Kotlin stdlib would be published by this module."
    }

    @TaskAction
    fun check() {
        val leaks =
            buildList {
                apiElementsDependencies
                    .get()
                    .sorted()
                    .forEach { add("apiElements -> $it (compile scope in the POM)") }
                runtimeElementsDependencies.get().sorted().forEach { add("runtimeElements -> $it") }
                metadataFiles.files.sortedBy { it.name }.forEach { file ->
                    when {
                        file.name.endsWith(".module") -> addAll(moduleMetadataLeaks(file))
                        file.name.endsWith(".xml") -> addAll(pomLeaks(file))
                    }
                }
            }.distinct()

        if (leaks.isEmpty()) return

        throw GradleException(
            buildString {
                appendLine("${moduleCoordinates.get()} would expose the Kotlin runtime to its consumers:")
                leaks.forEach { appendLine("  - $it") }
                appendLine()
                appendLine("This module applies `${providedPluginId.get()}`, so the Kotlin stdlib is declared")
                appendLine("`compileOnly`: the environment is supposed to provide it. Keep it out of `api`,")
                appendLine("`compileOnlyApi`, `implementation` and `runtimeOnly`; a `testImplementation` is fine.")
                appendLine("Apply `${runtimePluginId.get()}` instead if this module is meant to ship the runtime.")
            }
        )
    }

    private fun pomLeaks(pom: File): List<String> {
        val document =
            DocumentBuilderFactory
                .newInstance()
                .apply {
                    isNamespaceAware = false
                    setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
                }.newDocumentBuilder()
                .parse(pom)

        val dependencies = document.getElementsByTagName("dependency")
        return (0 until dependencies.length).mapNotNull { index ->
            val children = dependencies.item(index).childNodes
            var group: String? = null
            var artifact: String? = null
            for (childIndex in 0 until children.length) {
                val node = children.item(childIndex)
                when (node.nodeName) {
                    "groupId" -> group = node.textContent.trim()
                    "artifactId" -> artifact = node.textContent.trim()
                }
            }
            if (group == KOTLIN_STDLIB_GROUP && artifact?.startsWith(KOTLIN_STDLIB_PREFIX) == true) {
                "${pom.name} -> $group:$artifact"
            } else {
                null
            }
        }
    }

    private fun moduleMetadataLeaks(metadata: File): List<String> =
        MODULE_DEPENDENCY
            .findAll(metadata.readText())
            .map { it.groupValues[1] to it.groupValues[2] }
            .filter { (group, module) -> group == KOTLIN_STDLIB_GROUP && module.startsWith(KOTLIN_STDLIB_PREFIX) }
            .map { (group, module) -> "${metadata.name} -> $group:$module" }
            .toList()

    private companion object {
        const val KOTLIN_STDLIB_GROUP = "org.jetbrains.kotlin"
        const val KOTLIN_STDLIB_PREFIX = "kotlin-stdlib"

        /** `{ "group": "…", "module": "…" }` entries of the Gradle module metadata. */
        val MODULE_DEPENDENCY = Regex("\"group\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"module\"\\s*:\\s*\"([^\"]+)\"")
    }
}
