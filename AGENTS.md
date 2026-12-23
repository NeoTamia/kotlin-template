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
    - `neotamia-application` - runnable module, next to `neotamia-java` or `neotamia-kotlin`:
      `application` plugin plus a Shadow `-all` fat JAR copied by `copyJars`. Fails the build without
      a language convention or with `neotamia-kotlin-provided`;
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
    builds a fat JAR, and it is never published.
  - Nothing is published by default. A module publishes only when it applies `neotamia-publish`;
    with no opt-in, `publish` fails with `Task 'publish' not found`.
  - Spotless, on Unix line endings, with the steps that are actually configured: Java gets
    `removeUnusedImports`, then `cleanthat`, `formatAnnotations` and the Eclipse formatter;
    Kotlin and the Gradle scripts (`*.gradle.kts`) get `ktlint`.
    `eclipse()` reads `config/eclipse-formatter.xml`, a formatter profile carrying the values of
    `.editorconfig` Eclipse does not read by itself (160 columns for the code and the comments, a
    4-space indent, an 8-space continuation) and the wrapping of what the sources write on one
    line. The same file imports in an Eclipse IDE, and the editor does not fight it: `.editorconfig`
    turns its own Javadoc formatting off and sets its import thresholds to 999, so it never turns a
    list of imports into a wildcard that the check would then have to expand.
  - `check` is the gate, and it carries the modernisation too: it runs the format check of Spotless,
    `rewriteDryRun` and the tests. A red `rewriteDryRun` is a patch `UpgradeToJava21` would apply,
    written to `build/reports/rewrite/rewrite.patch` -- a cast replaced by a pattern variable,
    `get(0)` by `getFirst()`, an `instanceof` chain by a `switch`. Fix it with `./gradlew rewriteRun`,
    which writes the code, then `./gradlew spotlessApply`, which writes the layout `rewriteRun` leaves
    behind. Only `modules/core-java` carries the OpenRewrite plugin: a Kotlin module has no Java source
    to migrate.
  - The git hooks are a setting of the clone, not of the repository, so no build writes that setting:
    a fresh clone runs `./gradlew installGitHooks` once. Nothing else ever wires it. The task refuses
    a work tree whose root is not this build (a vendored copy, an `includeBuild`) and fails rather
    than replace another `core.hooksPath`, unless `-Pforce` is given. The value is relative on
    purpose, so each worktree runs the hook of its own branch instead of the one of the clone it
    borrows. `.githooks/pre-push` runs `./gradlew --quiet check`, the same gate as the build, so a
    push cannot slip past a red one.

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
`NoClassDefFoundError: kotlin/jvm/internal/Intrinsics`.

## Development Rules
1. **Code Style**: 
   - Strictly follow the styles enforced by Spotless (`removeUnusedImports`, `cleanthat`,
     `formatAnnotations` and the Eclipse profile of `config/eclipse-formatter.xml` for Java,
     `ktlint` for Kotlin and `*.gradle.kts`).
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
