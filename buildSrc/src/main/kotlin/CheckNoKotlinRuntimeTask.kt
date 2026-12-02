import groovy.json.JsonSlurper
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
 * Fails when the Kotlin runtime would reach the consumers of a module that declares it `compileOnly`.
 *
 * `<prefix>-kotlin-provided` promises that the environment provides the Kotlin runtime. That promise
 * is a declaration, not a guarantee: `compileOnly` is easy to lose to an `implementation(...)` added
 * later, `compileOnlyApi` reaches the POM and the module metadata without ever appearing on
 * `runtimeClasspath`, and a dependency of the module can drag the stdlib in transitively.
 *
 * Four inputs, each one covering a different mistake:
 *  - `apiElements` and `runtimeElements`, the two configurations the POM and the module metadata are
 *    built from, catch a wrong declaration;
 *  - the generated POM and module metadata catch whatever the publication actually emits;
 *  - the resolved `runtimeClasspath` catches what the module's own declarations never mention: a
 *    project that applies `<prefix>-kotlin`, or a library built against Kotlin.
 *
 * Everything is read from task inputs, so the task never touches the project at execution time and
 * stays configuration-cache compatible.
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

    /** `org.jetbrains.kotlin` declarations of `apiElements`, e.g. `kotlin-stdlib` or `kotlin-reflect`. */
    @get:Input
    abstract val apiElementsDependencies: ListProperty<String>

    /** `org.jetbrains.kotlin` declarations of `runtimeElements`. */
    @get:Input
    abstract val runtimeElementsDependencies: ListProperty<String>

    /** Dependency paths of `runtimeClasspath` that end on the Kotlin stdlib. */
    @get:Input
    abstract val runtimeClasspathLeaks: ListProperty<String>

    /** POM and module metadata of the module, only present when it applies a publication plugin. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val metadataFiles: ConfigurableFileCollection

    init {
        group = "verification"
        description = "Fails when the Kotlin runtime would be published by this module."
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
                runtimeClasspathLeaks.get().sorted().forEach { add("runtimeClasspath -> $it") }
                metadataFiles.files.sortedBy { it.name }.forEach { file ->
                    when {
                        file.name == "module.json" || file.name.endsWith(".module") -> addAll(moduleMetadataLeaks(file))
                        file.name.endsWith(".pom") || file.name.endsWith(".xml") -> addAll(pomLeaks(file))
                    }
                }
            }.distinct()

        if (leaks.isEmpty()) return

        throw GradleException(
            buildString {
                appendLine("${moduleCoordinates.get()} would expose the Kotlin runtime to its consumers:")
                leaks.forEach { appendLine("  - $it") }
                appendLine()
                appendLine("This module applies `${providedPluginId.get()}`, so the Kotlin runtime is `compileOnly`:")
                appendLine("the environment is supposed to provide it. Keep it out of `api`, `compileOnlyApi`,")
                appendLine("`implementation` and `runtimeOnly`; a `testImplementation` is fine, and a dependency that")
                appendLine("brings the stdlib transitively has to be excluded or replaced.")
                appendLine("Apply `${runtimePluginId.get()}` instead if this module is meant to ship the runtime.")
            }
        )
    }

    /**
     * Reads `/project/dependencies/dependency` only: `<dependencyManagement>`, where a
     * `constraints { … }` entry lands, is not published as a dependency of the consumer.
     */
    private fun pomLeaks(pom: File): List<String> {
        val document =
            DocumentBuilderFactory
                .newInstance()
                .apply {
                    isNamespaceAware = false
                    setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
                }.newDocumentBuilder()
                .parse(pom)

        val project = document.documentElement
        val dependencies = (0 until project.childNodes.length)
            .map { project.childNodes.item(it) }
            .firstOrNull { it.nodeName == "dependencies" }
            ?: return emptyList()

        return (0 until dependencies.childNodes.length).mapNotNull { index ->
            val dependency = dependencies.childNodes.item(index)
            if (dependency.nodeName != "dependency") return@mapNotNull null

            val children = dependency.childNodes
            var group: String? = null
            var artifact: String? = null
            for (childIndex in 0 until children.length) {
                val node = children.item(childIndex)
                when (node.nodeName) {
                    "groupId" -> group = node.textContent.trim()
                    "artifactId" -> artifact = node.textContent.trim()
                }
            }
            if (group == KOTLIN_GROUP && artifact != null) "${pom.name} -> $group:$artifact" else null
        }
    }

    /**
     * Reads the `dependencies` arrays of the variants only. A `dependencies` block also carries
     * `excludes` (with a `group` and a `module`) and the variants carry `dependencyConstraints`, which
     * name the Kotlin stdlib without ever publishing it to the consumer.
     */
    private fun moduleMetadataLeaks(metadata: File): List<String> {
        val root = JsonSlurper().parse(metadata) as? Map<*, *> ?: return emptyList()
        val variants = root["variants"] as? List<*> ?: return emptyList()

        return variants.filterIsInstance<Map<*, *>>().flatMap { variant ->
            val variantName = variant["name"] as? String ?: "?"
            val dependencies = variant["dependencies"] as? List<*> ?: return@flatMap emptyList()
            dependencies.filterIsInstance<Map<*, *>>().mapNotNull { dependency ->
                val group = dependency["group"] as? String
                val module = dependency["module"] as? String
                if (group == KOTLIN_GROUP && module != null) {
                    "${metadata.name} ($variantName) -> $group:$module"
                } else {
                    null
                }
            }
        }
    }

    private companion object {
        const val KOTLIN_GROUP = "org.jetbrains.kotlin"
    }
}
