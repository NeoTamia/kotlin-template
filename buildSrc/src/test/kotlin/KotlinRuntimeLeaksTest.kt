import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The cases the leak detection of `<prefix>-kotlin-provided` has to separate: what a consumer really
 * receives, and what only looks like a dependency.
 */
class KotlinRuntimeLeaksTest {
    @Test
    fun `a BOM is not a runtime dependency`() {
        assertTrue(KotlinRuntimeLeaks.isBom("kotlin-bom", null))
        assertTrue(KotlinRuntimeLeaks.isBom("some-bom", null))
        assertTrue(KotlinRuntimeLeaks.isBom("kotlin-stdlib", "platform"))
        assertTrue(KotlinRuntimeLeaks.isBom("kotlin-stdlib", "enforced-platform"))

        assertFalse(KotlinRuntimeLeaks.isRuntimeArtifact("org.jetbrains.kotlin", "kotlin-bom", null))
        assertFalse(KotlinRuntimeLeaks.isRuntimeArtifact("org.jetbrains.kotlin", "kotlin-bom", "platform"))
    }

    @Test
    fun `the whole Kotlin group counts, not only the stdlib`() {
        assertTrue(KotlinRuntimeLeaks.isRuntimeArtifact("org.jetbrains.kotlin", "kotlin-stdlib", null))
        assertTrue(KotlinRuntimeLeaks.isRuntimeArtifact("org.jetbrains.kotlin", "kotlin-reflect", null))
        assertFalse(KotlinRuntimeLeaks.isRuntimeArtifact("org.jetbrains.kotlinx", "kotlinx-coroutines-core", null))
        assertFalse(KotlinRuntimeLeaks.isRuntimeArtifact("org.junit.jupiter", "junit-jupiter", null))
    }

    @Test
    fun `the POM check ignores dependencyManagement`() {
        val pom =
            tempFile(
                "pom-default.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <groupId>re.neotamia.kotlintemplate.core</groupId>
                  <artifactId>kotlin-template-core</artifactId>
                  <dependencyManagement>
                    <dependencies>
                      <dependency>
                        <groupId>org.jetbrains.kotlin</groupId>
                        <artifactId>kotlin-stdlib</artifactId>
                        <version>2.4.21</version>
                      </dependency>
                    </dependencies>
                  </dependencyManagement>
                </project>
                """,
            )

        assertEquals(emptyList(), KotlinRuntimeLeaks.pomLeaks(pom))
    }

    @Test
    fun `the POM check reports a published dependency`() {
        val pom =
            tempFile(
                "pom-default.xml",
                """
                <?xml version="1.0" encoding="UTF-8"?>
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <dependencies>
                    <dependency>
                      <groupId>org.jetbrains.kotlin</groupId>
                      <artifactId>kotlin-stdlib</artifactId>
                      <scope>runtime</scope>
                    </dependency>
                    <dependency>
                      <groupId>org.junit.jupiter</groupId>
                      <artifactId>junit-jupiter</artifactId>
                    </dependency>
                  </dependencies>
                </project>
                """,
            )

        assertEquals(listOf("pom-default.xml -> org.jetbrains.kotlin:kotlin-stdlib"), KotlinRuntimeLeaks.pomLeaks(pom))
    }

    @Test
    fun `the module metadata check ignores excludes, constraints and platforms`() {
        val metadata =
            tempFile(
                "module.json",
                """
                {
                  "variants": [
                    {
                      "name": "runtimeElements",
                      "dependencies": [
                        {
                          "group": "org.jetbrains.kotlinx",
                          "module": "kotlinx-coroutines-core",
                          "excludes": [{ "group": "org.jetbrains.kotlin", "module": "kotlin-stdlib" }]
                        },
                        {
                          "group": "org.jetbrains.kotlin",
                          "module": "kotlin-bom",
                          "attributes": { "org.gradle.category": "platform" }
                        }
                      ],
                      "dependencyConstraints": [
                        { "group": "org.jetbrains.kotlin", "module": "kotlin-stdlib", "version": { "requires": "2.4.21" } }
                      ]
                    }
                  ]
                }
                """,
            )

        assertEquals(emptyList(), KotlinRuntimeLeaks.moduleMetadataLeaks(metadata))
    }

    @Test
    fun `the module metadata check reports a published dependency`() {
        val metadata =
            tempFile(
                "module.json",
                """
                {
                  "variants": [
                    {
                      "name": "runtimeElements",
                      "dependencies": [
                        { "group": "org.jetbrains.kotlin", "module": "kotlin-stdlib", "version": { "requires": "2.4.21" } }
                      ]
                    }
                  ]
                }
                """,
            )

        assertEquals(
            listOf("module.json (runtimeElements) -> org.jetbrains.kotlin:kotlin-stdlib"),
            KotlinRuntimeLeaks.moduleMetadataLeaks(metadata),
        )
    }

    /** The file keeps its real name: the readers report it in the failure message. */
    private fun tempFile(
        name: String,
        content: String,
    ): File =
        kotlin.io.path
            .createTempDirectory("leaks-")
            .resolve(name)
            .toFile()
            .apply { writeText(content.trimIndent()) }
}
