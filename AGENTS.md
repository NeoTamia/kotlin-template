# AI Agent Guidelines

All AI agents (Claude, Gemini, Codex, Junie, etc.) working on this project must follow these rules:

## Technical Context
- **Stack**: Kotlin 2.4 and Java 21, Gradle, Multi-module project.
- **Project Structure**: 
  - Modules are located in the `modules/` directory. A new project starts with two example modules,
    `modules/core` (Kotlin) and `modules/core-java` (Java): keep the one you use and delete the
    other, directory included, since `settings.gradle.kts` includes every directory under
    `modules/` that has a `build.gradle.kts`.
  - Build logic lives in `buildSrc` as one convention plugin per concern, chosen by each module in
    its `plugins {}` block:
    - `neotamia-java` - plain Java module (the shared base: coordinates, repositories, test setup,
      `spotless`, `copyJars`);
    - `neotamia-kotlin` - module with production Kotlin that ships its runtime. Applies
      `kotlin("jvm")` *before* `neotamia-java` and declares the Kotlin stdlib as `implementation`,
      so it reaches the POM as a runtime dependency;
    - `neotamia-kotlin-provided` - module with production Kotlin whose consumers provide the
      stdlib. Same order as `neotamia-kotlin`, but the stdlib is `compileOnly` +
      `testImplementation`, and a `checkNoKotlinRuntime` task fails `check` and every `publish*`
      task of the module when `kotlin-stdlib` would still be published, and through the
      `checkNoKotlinRuntime` aggregator of the root build script every `publish*` task of the
      build;
    - `neotamia-kotlin-tests` - module whose tests are Kotlin. Everything else stays Java, which a
      `checkNoKotlinInMain` task enforces;
    - `neotamia-application` - runnable module, on top of a language convention. Applies the
      `application` plugin and Shadow, names the fat JAR `-all` and makes `copyJars` copy it next to
      the thin JAR. It compiles nothing itself, so it fails the build after evaluation when no
      `neotamia-java`/`neotamia-kotlin` is applied, and when `neotamia-kotlin-provided` is, whose
      `compileOnly` stdlib would be missing from the fat JAR;
    - `neotamia-publish` - opt-in Maven publication.
  - Kotlin is never autodetected: the language support comes from the plugin a module applies.
    `neotamia-java` and `neotamia-kotlin-tests` fail `check` when `src/main` contains a `.kt` file,
    because such a file would either be ignored by `compileJava` or need a stdlib the convention
    does not provide.
- **Tooling**:
  - Uses Gradle toolchains for JDK 21.
  - Modules are published as plain libraries: `tasks.jar` plus the `sources` and `javadoc` JARs
    produced by `withSourcesJar()` / `withJavadocJar()`, and `copyJars` copies the plain JAR to
    `build/repo` for the CI. A library never shades: embedding or relocating dependencies is the
    responsibility of the final consumer (application, mod, plugin). Only `neotamia-application`
    builds a fat JAR, and it keeps it out of the publication: the `shadowRuntimeElements` variant
    never reaches the `java` component, so a published application ships its thin JAR like a
    library.
  - Nothing is published by default. A module publishes only when it applies `neotamia-publish`;
    running a `publish` task while no module applies it fails with an explicit message.
  - Spotless, on Unix line endings, with the steps that are actually configured: Java gets
    `removeUnusedImports`, then `cleanthat`, `formatAnnotations` and `palantirJavaFormat`;
    Kotlin and the Gradle scripts (`*.gradle.kts`) get `ktlint`.

## Module Conventions

The convention a module applies decides what it compiles and what it publishes. There is no
autodetection and no build-wide switch.

| Module | Plugin |
| --- | --- |
| Plain Java | `neotamia-java` |
| Java with tests in Kotlin | `neotamia-kotlin-tests` |
| Kotlin application, or a JVM library that ships its runtime | `neotamia-kotlin` |
| Kotlin extensions, or a Kotlin library for an environment that provides the stdlib | `neotamia-kotlin-provided` |
| Runnable module, on top of a language convention | `neotamia-application` |
| Any module that must be published | `neotamia-publish` |

`neotamia-kotlin` publishes the Kotlin stdlib as a runtime dependency. `neotamia-kotlin-provided`
declares it `compileOnly` + `testImplementation` for a module whose environment already provides it
(Fabric, NeoForge, the extensions of a Java library): a `checkNoKotlinRuntime` task fails `check`
and every `publish*` task as soon as an `org.jetbrains.kotlin` artifact would reach the exposed
declarations, the generated POM or module metadata, or the resolved `runtimeClasspath` (a project on
`neotamia-kotlin`, a library built against Kotlin), so a later `implementation(kotlin("stdlib"))`
cannot republish the runtime silently. There are two gates: the module's own, which holds whatever
the rest of the build does, and the aggregator of the root build script, which makes one publication
wait for the check of every module. A generated repository that replaces the root build script loses
that aggregator: what remains is the module's own gate, so keep the aggregator in the replacement.
Never apply the convention to an application or a standalone library: consumers then fail with
`NoClassDefFoundError: kotlin/jvm/internal/Intrinsics`. `neotamia-application` refuses it for that
reason.

## Development Rules
1. **Code Style**: 
   - Strictly follow the styles enforced by Spotless (`removeUnusedImports`, `cleanthat`,
     `formatAnnotations` and `palantirJavaFormat` for Java, `ktlint` for Kotlin and
     `*.gradle.kts`).
   - Always run `./gradlew spotlessApply` after any code modification.
   - Use Unix (LF) line endings.
2. **Language Best Practices**:
   - Java: `final` variables whenever possible, Javadoc on every public API.
   - Kotlin: `val` instead of `var` whenever possible, KDoc on every public API.
   - Use Type-safe project accessors when referencing modules.
3. **Testing**:
   - Use JUnit Platform for all tests.
   - Place tests in the appropriate `src/test/java` or `src/test/kotlin` directory.
   - Verify changes by running `./gradlew build` or `./gradlew test` before finalizing tasks.
4. **Project Integrity**:
   - Do not bypass Spotless checks unless explicitly instructed.
   - Ensure all new dependencies are added to `gradle/libs.versions.toml`.
