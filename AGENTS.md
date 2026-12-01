# AI Agent Guidelines

All AI agents (Claude, Gemini, Codex, Junie, etc.) working on this project must follow these rules:

## Technical Context
- **Stack**: Kotlin 2.4, Gradle, Multi-module project.
- **Project Structure**: 
  - Modules are located in the `modules/` directory.
  - Core logic resides in `modules/core`.
  - Build logic lives in `buildSrc` as one convention plugin per concern, chosen by each module in
    its `plugins {}` block:
    - `neotamia-java` - plain Java module (the shared base: coordinates, repositories, test setup,
      `spotless`, `copyJars`);
    - `neotamia-kotlin` - module with production Kotlin. Applies `kotlin("jvm")` *before*
      `neotamia-java` and declares the Kotlin stdlib as `implementation`, so it reaches the POM as a
      runtime dependency;
    - `neotamia-kotlin-tests` - module whose tests are Kotlin. Everything else stays Java, which a
      `checkNoKotlinInMain` task enforces;
  - **Kotlin stdlib**: `neotamia-kotlin` declares the stdlib as `implementation`, so it is
    published as a runtime dependency and consumers need nothing extra. A library whose runtime
    already provides it (Fabric, NeoForge, a plugin that embeds it) can opt out with
    `-Pneotamia.kotlin.stdlib=provided`: the stdlib then becomes `compileOnly` +
    `testImplementation` and disappears from the POM. It is a build-wide Gradle property: Gradle
    only reads the root `gradle.properties` (and the one in `GRADLE_USER_HOME`), so a
    `gradle.properties` placed in a module is ignored and there is no per-module switch. Never
    use it for an application or a standalone library: consumers then fail with
    `NoClassDefFoundError: kotlin/jvm/internal/Intrinsics` unless they add the stdlib themselves.
  - `neotamia-publish` - opt-in Maven publication.
  - Kotlin is never autodetected: the language support comes from the plugin a module applies.
    `neotamia-java` and `neotamia-kotlin-tests` fail `check` when `src/main` contains a `.kt` file,
    because such a file would either be ignored by `compileJava` or need a stdlib the convention
    does not provide.
- **Tooling**:
  - Uses Gradle toolchains for JDK 21.
  - Modules are published as plain libraries: `tasks.jar` plus the `sources` and `javadoc` JARs
    produced by `withSourcesJar()` / `withJavadocJar()`, and `copyJars` copies the plain JAR to
    `build/repo` for the CI. There is no shaded / fat JAR and no `shadowRuntimeElements` variant:
    embedding or relocating dependencies is the responsibility of the final consumer (application,
    mod, plugin).
  - Nothing is published by default. A module publishes only when it applies `neotamia-publish`;
    running a `publish` task while no module applies it fails with an explicit message.
  - Spotless, on Unix line endings, with the steps that are actually configured: Java gets
    `removeUnusedImports`, then `cleanthat`, `formatAnnotations` and `palantirJavaFormat`;
    Kotlin and the Gradle scripts (`*.gradle.kts`) get `ktlint`.

## Development Rules
1. **Code Style**: 
   - Strictly follow the styles enforced by Spotless (`removeUnusedImports`, `cleanthat`,
     `formatAnnotations` and `palantirJavaFormat` for Java, `ktlint` for Kotlin and
     `*.gradle.kts`).
   - Always run `./gradlew spotlessApply` after any code modification.
   - Use Unix (LF) line endings.
2. **Kotlin Best Practices**:
   - Use `val` instead of `var` whenever possible.
   - Provide KDoc for all public APIs.
   - Use Type-safe project accessors when referencing modules.
3. **Testing**:
   - Use JUnit Platform for all tests.
   - Place tests in the appropriate `src/test/kotlin` or `src/test/java` directories.
   - Verify changes by running `./gradlew build` or `./gradlew test` before finalizing tasks.
4. **Project Integrity**:
   - Do not bypass Spotless checks unless explicitly instructed.
   - Ensure all new dependencies are added to `gradle/libs.versions.toml`.
