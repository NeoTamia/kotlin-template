plugins {
    id("neotamia-java")
    alias(libs.plugins.openRewrite)
}

extra["localJarRepo"] = true

dependencies {
    // The recipes that modernise the sources; test only as well, they never reach the runtime
    // classpath.
    rewrite(libs.openRewriteMigrateJavaRecipe)
}

// The modernisation no formatter and no inspection can decide alone: `rewriteDryRun` writes what
// `UpgradeToJava21` would rewrite -- a cast replaced by a pattern variable, `get(0)` by `getFirst()`,
// an `instanceof` chain by a `switch` -- and `check` fails while that patch is not applied.
// `rewriteRun` applies it, before `spotlessApply` for the layout. `CommonStaticAnalysis` stays out on
// purpose: its `NeedBraces` puts a brace around every one-line `if` the formatter keeps on one line.
rewrite {
    activeRecipe("org.openrewrite.java.migrate.UpgradeToJava21")
    failOnDryRunResults = true
}

tasks.named("check") {
    dependsOn(tasks.named("rewriteDryRun"))
}

// The OpenRewrite plugin reads the project while it runs, which the configuration cache cannot
// replay. The engine also needs a JDK its parser knows: 25 works, the 21 of the toolchain fails on
// `NoClassDefFoundError: com/sun/tools/javac/file/JavacFileManager` and a 27 on
// `Unable to construct Java25Parser`, so the build runs on the JDK that launches the daemon.
tasks.named("rewriteDryRun") {
    notCompatibleWithConfigurationCache("the extension reads the project at execution time")
}
