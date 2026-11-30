# AI Agent Guidelines

All AI agents (Claude, Gemini, Codex, Junie, etc.) working on this project must follow these rules:

## Technical Context
- **Stack**: Kotlin 2.3, Gradle, Multi-module project.
- **Project Structure**: 
  - Modules are located in the `modules/` directory.
  - Core logic resides in `modules/core`.
  - Build logic and common configurations are in `buildSrc` (using the `neotamia-build` convention plugin).
- **Tooling**:
  - Uses Gradle toolchains for JDK 21.
  - Modules are published as plain libraries: the JAR produced by `tasks.jar` is the only
    artifact, and `copyJars` copies it to `build/repo` for the CI. There is no shaded / fat JAR
    and no `shadowRuntimeElements` variant: embedding or relocating dependencies is the
    responsibility of the final consumer (application, mod, plugin).
  - The Kotlin stdlib is declared as `implementation` by the convention plugin for every module
    that ships Kotlin in `main`, so it is published as a runtime dependency and consumers do not
    inherit a hidden requirement. A Java-only module does not get it on its `main` classpath.
  - Spotless for code formatting and linting.

## Development Rules
1. **Code Style**: 
   - Strictly follow the styles enforced by Spotless (ktlint for Kotlin, Cleanthat for Java).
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
