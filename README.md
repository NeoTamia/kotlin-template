<!-- Improved compatibility of back to top link: See: https://github.com/othneildrew/Best-README-Template/pull/73 -->
<a name="readme-top"></a>
<!--
*** Thanks for checking out the Best-README-Template. If you have a suggestion
*** that would make this better, please fork the repo and create a pull request
*** or simply open an issue with the tag "enhancement".
*** Don't forget to give the project a star!
*** Thanks again! Now go create something AMAZING! :D
-->



<!-- PROJECT SHIELDS -->
<!--
*** I'm using markdown "reference style" links for readability.
*** Reference links are enclosed in brackets [ ] instead of parentheses ( ).
*** See the bottom of this document for the declaration of the reference variables
*** for contributors-url, forks-url, etc. This is an optional, concise syntax you may use.
*** https://www.markdownguide.org/basic-syntax/#reference-style-links
-->

<!-- PROJECT LOGO -->
<br />
<div align="center">
  <a href="https://github.com/NeoTamia/kotlin-template">
    <img src="https://avatars.githubusercontent.com/u/210235009?s=200&v=4" alt="Logo" width="80" height="80">
  </a>

<h3 align="center">kotlin-template</h3>

  <p align="center">
    A template for Kotlin, Java and mixed JVM projects. <br />
    <br />
    <a href="https://github.com/NeoTamia/kotlin-template/issues">Report Bug</a>
    ·
    <a href="https://github.com/NeoTamia/kotlin-template/issues">Request Feature</a>
  </p>
</div>

<!-- TABLE OF CONTENTS -->
<details>
  <summary>Table of Contents</summary>
  <ol>
    <li>
      <a href="#about-the-project">About The Project</a>
      <ul>
        <li><a href="#uses">Uses</a></li>
      </ul>
    </li>
    <li>
      <a href="#getting-started">Getting Started</a>
      <ul>
        <li><a href="#prerequisites">Prerequisites</a></li>
        <li><a href="#installation">Installation</a></li>
      </ul>
    </li>
    <li>
        <a href="#example-modules">Example Modules</a>
        <ul>
            <li><a href="#removing-an-example-module">Removing an example module</a></li>
            <li><a href="#adding-a-module">Adding a module</a></li>
        </ul>
    </li>
    <li>
        <a href="#build">Build</a>
        <ul>
            <li><a href="#choosing-a-convention">Choosing a convention</a></li>
            <li><a href="#publishing">Publishing</a></li>
        </ul>
    </li>
    <li>
        <a href="#migrating">Migrating</a>
        <ul>
            <li><a href="#from-an-older-generated-project">From an older generated project</a></li>
        </ul>
    </li>
    <li><a href="#contributing">Contributing</a></li>
    <li><a href="#license">License</a></li>
    <li><a href="#authors">Authors</a></li>
  </ol>
</details>

<!-- ABOUT THE PROJECT -->
## About The Project

This project is a template for JVM projects, pre-configured with common tools and best practices.
The same template serves plain Java projects, Kotlin projects and the projects that mix both: the
language support comes from the Gradle convention a module applies, not from the template.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

### Uses

* [![kotlin][kotlin]][kotlin-url]
* [![java][java]][java-url]
* [![gradle][gradle]][gradle-url]
* [![ktlint][ktlint]][ktlint-url]
* [![spotless][spotless]][spotless-url]
* [![git][git]][git-url]

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- GETTING STARTED -->
## Getting Started

### Prerequisites

You will need to install some tools to run the project.

- You need [JDK 21](https://adoptium.net/temurin/releases/?version=21) or higher.
- You will need to install [Git][git-url] to clone the project.

### Installation

Clone the project and build it.

#### Clone & build

```sh
git clone git@github.com:NeoTamia/kotlin-template.git
cd kotlin-template
./gradlew build
```

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- EXAMPLE MODULES -->
## Example Modules

The template ships two working modules, so `./gradlew build` exercises the Java and the Kotlin
toolchain out of the box:

| Module | Language | Plugin |
| --- | --- | --- |
| `modules/core` | Kotlin | `neotamia-kotlin` |
| `modules/core-java` | Java | `neotamia-java` |

Both are examples, not the project: keep the one you use and delete the other. There is no setup
switch and no autodetection to disable.

### Removing an example module

Delete the module directory, for example `modules/core-java`, and its package directory goes with
it. `settings.gradle.kts` includes every directory under `modules/` that has a `build.gradle.kts`, so there
is no line to remove; if you added an explicit `include(":modules:…")` for a module of your own, remove that line
too.

Nothing else references the module: the conventions derive the archive name, the Maven
coordinates and the POM from the project path.

### Adding a module

Create `modules/<name>/build.gradle.kts`, apply the convention that matches what the module
compiles, and let the directory layout say which language the sources are in:

```kotlin
plugins {
    id("neotamia-kotlin") // or neotamia-java, neotamia-kotlin-provided, neotamia-kotlin-tests
    // id("neotamia-application") // runnable module: `run` and a fat JAR
    // id("neotamia-publish") // only if this module must be published
}

extra["localJarRepo"] = true
```

- Java sources go to `src/main/java`, Kotlin sources to `src/main/kotlin`. A mixed module has both.
- Tests go to `src/test/java` or `src/test/kotlin`; `neotamia-kotlin-tests` is for a module whose
  production code is Java and whose tests are Kotlin.
- `neotamia-java` fails `check` when `src/main` contains a `.kt` file, because `compileJava` would
  ignore it silently. Apply `neotamia-kotlin` (or `neotamia-kotlin-provided`) to compile Kotlin.
- A runnable module adds `neotamia-application` next to its language convention and sets
  `application { mainClass.set("…") }`: `./gradlew run` starts it and `build/libs` gets a
  `-all.jar` with every runtime dependency inside.

For example, to make `modules/core` runnable:

```kotlin
plugins {
    id("neotamia-kotlin")
    id("neotamia-application")
}

application {
    // A top-level `fun main()` in `Main.kt` compiles to the class `MainKt`, not `Main`.
    // For a Java module, give the class that declares `main`, e.g. "re.neotamia.kotlintemplate.corejava.Main".
    mainClass.set("re.neotamia.kotlintemplate.core.MainKt")
}

extra["localJarRepo"] = true
```

Then `./gradlew :modules:core:run` starts it, and `./gradlew :modules:core:shadowJar` writes
`modules/core/build/libs/kotlin-template-core-<version>-all.jar`, which runs with `java -jar`.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- Build -->
## Build

If you need to build the project, run:

```bash
./gradlew build
```

The artifacts will be available in the `build/libs` and `modules/*/build/libs` directories.

### Choosing a convention

Every module picks its convention in its own `plugins {}` block: there is no autodetection and no
build-wide switch, the plugin decides what the module compiles and what it publishes.

| Module | Plugin |
| --- | --- |
| Plain Java | `neotamia-java` |
| Java with tests in Kotlin | `neotamia-kotlin-tests` |
| Kotlin application, or a JVM library that ships its runtime | `neotamia-kotlin` |
| Kotlin extensions, or a Kotlin library for an environment that provides the stdlib | `neotamia-kotlin-provided` |
| Runnable module, on top of one of the conventions above | `neotamia-application` |
| Any module that must be published | `neotamia-publish` |

`neotamia-kotlin` declares the Kotlin stdlib as `implementation`, so it lands in the POM as a
runtime dependency. `neotamia-kotlin-provided` declares it `compileOnly` + `testImplementation`
instead: it is for the extensions of a Java library, or for a Kotlin library running inside a
loader that already ships Kotlin (Fabric, NeoForge). Used where nothing provides the stdlib, a
consumer then fails with `NoClassDefFoundError: kotlin/jvm/internal/Intrinsics`, so the module
cannot publish it by accident: `checkNoKotlinRuntime` fails `check` and every `publish*` task of the
module when the stdlib would still reach the POM or the `.module`, and, through the aggregator of
the root build script, every `publish*` task of the build.

`neotamia-application` is the only convention that builds a fat JAR, and it never publishes it. It
refuses `neotamia-kotlin-provided`, whose `compileOnly` stdlib would be missing from the fat JAR.

### Publishing

Nothing is published by default. Apply `neotamia-publish` to the modules that must be, see
[CONTRIBUTING.md](CONTRIBUTING.md).

A publishable module reaches `repo.neotamia.re`, and Maven Central (new Central Portal) once the
build passes `-PmavenCentral=true`, which CI does in its tag-only Central step only. Central refuses
snapshots and needs the `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_PASSWORD`, `SIGNING_KEY` and
`SIGNING_PASSWORD` secrets; the POM license comes from `TEMPLATE_LICENSE_NAME`/`TEMPLATE_LICENSE_URL`
in [`TemplateCoordinates.kt`](buildSrc/src/main/kotlin/TemplateCoordinates.kt).

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- MIGRATING -->
## Migrating

### From an older generated project

`template-sync` only updates the build logic: `modules/**` is excluded, so three things stay manual.

1. Replace `id("<slug>-build")` with the convention that matches the module. The old convention
   declared the stdlib as `compileOnly`: a published Kotlin library keeps its behaviour with
   `<slug>-kotlin-provided`; an application, or a module that ships the runtime, uses
   `<slug>-kotlin`; `<slug>-java` for plain Java and `<slug>-kotlin-tests` if only the tests are
   Kotlin. A runnable module adds `<slug>-application` next to it for `run` and the fat JAR.
2. Remove `extra["publish"] = true`: the flag is no longer read.
3. Apply `<slug>-publish` to the modules that must be published; nothing is published otherwise.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<!-- CONTRIBUTING -->
## Contributing

Contributions are what make the open source community such an amazing place to learn, inspire, and create. Any contributions you make are **greatly appreciated**.

Read the [contributing guide][contributing-url] to learn how to contribute to the project.

<p align="right">(<a href="#readme-top">back to top</a>)</p>


<!-- LICENSE -->
## License

Distributed under the GNU General Public License v3.0. See [LICENSE][license-url] for more information.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

## Authors

<table>
    <tbody>
        <tr>
            <td align="center"><a href="https://github.com/alwyn974/"><img src="https://avatars.githubusercontent.com/u/47529956?v=4?s=100" width="100px;" alt="Alwyn974"/><br /><sub><b>Alwyn974</b></sub></a><br /></td>
        </tr>
    </tbody>
</table>


<!-- MARKDOWN LINKS & IMAGES -->
<!-- https://www.markdownguide.org/basic-syntax/#reference-style-links -->
[contributors-shield]: https://img.shields.io/github/contributors/NeoTamia/kotlin-template.svg?style=for-the-badge
[contributors-url]: https://github.com/NeoTamia/kotlin-template/graphs/contributors
[forks-shield]: https://img.shields.io/github/forks/NeoTamia/kotlin-template.svg?style=for-the-badge
[forks-url]: https://github.com/NeoTamia/kotlin-template/network/members
[stars-shield]: https://img.shields.io/github/stars/NeoTamia/kotlin-template.svg?style=for-the-badge
[stars-url]: https://github.com/NeoTamia/kotlin-template/stargazers
[issues-shield]: https://img.shields.io/github/issues/NeoTamia/kotlin-template.svg?style=for-the-badge
[issues-url]: https://github.com/NeoTamia/kotlin-template/issues
[license-shield]: https://img.shields.io/github/license/NeoTamia/kotlin-template.svg?style=for-the-badge
[license-url]: https://github.com/NeoTamia/kotlin-template/blob/master/LICENSE
[product-screenshot]: https://avatars.githubusercontent.com/u/116024069?s=200&v=4
[contributing-url]: CONTRIBUTING.md

[kotlin]: https://img.shields.io/badge/kotlin-%237F52FF.svg?style=for-the-badge&logo=kotlin&logoColor=white
[kotlin-url]: https://kotlinlang.org/
[java]: https://img.shields.io/badge/java-%23ED8B00.svg?style=for-the-badge&logo=openjdk&logoColor=white
[java-url]: https://openjdk.org/
[gradle]: https://img.shields.io/badge/gradle-%2302303A.svg?style=for-the-badge&logo=gradle&logoColor=white
[gradle-url]: https://gradle.org/
[ktlint]: https://img.shields.io/badge/ktlint-%23FF4081.svg?style=for-the-badge&logo=kotlin&logoColor=white
[ktlint-url]: https://pinterest.github.io/ktlint/
[spotless]: https://img.shields.io/badge/spotless-%23000000.svg?style=for-the-badge&logo=gradle&logoColor=white
[spotless-url]: https://github.com/diffplug/spotless
[git]: https://img.shields.io/badge/git-%23F05032.svg?style=for-the-badge&logo=git&logoColor=white
[git-url]: https://git-scm.com/
