// Template-specific values. Everything else in `buildSrc` is shared verbatim with the other
// NeoTamia templates, so keep this file to literals and leave the convention scripts untouched.

/** Archive base name, and prefix of every module archive. */
const val TEMPLATE_NAME = "kotlin-template"

/** Root package of the template, and Maven group of the root project. */
const val TEMPLATE_GROUP = "re.neotamia.kotlintemplate"

/** POM `<name>` prefix. */
const val TEMPLATE_DISPLAY_NAME = "KotlinTemplate"

/** POM `<description>` prefix. */
const val TEMPLATE_TITLE = "Kotlin Template"

/** GitHub repository used by the POM url and scm sections. */
const val TEMPLATE_REPO = "NeoTamia/kotlin-template"

/** Developer id of the POM. */
const val TEMPLATE_OWNER = "NeoTamia"

/**
 * Build-wide Gradle property that switches the Kotlin stdlib of `neotamia-kotlin` from
 * `implementation` to `compileOnly` + `testImplementation`:
 * `-Pneotamia.kotlin.stdlib=provided`. Build-wide because Gradle only reads the root
 * `gradle.properties`, so it applies to every module and cannot be set per module.
 */
const val KOTLIN_STDLIB_PROPERTY = "neotamia.kotlin.stdlib"
