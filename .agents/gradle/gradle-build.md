---
name: Gradle Build
description: Build configuration, commands, tests and the verification rule for MCPass.
tags:
  - agents/domain
  - area/gradle
related:
  - "[[module-layout]]"
  - "[[release-workflows]]"
  - "[[0001-adopt-mcengine-convention-plugin]]"
source-paths:
  - build.gradle
  - settings.gradle
  - api/build.gradle
  - common/build.gradle
  - bukkit/build.gradle
  - tools/build.gradle
updated: 2026-12-22
---

# Gradle Build

## Commands

| Purpose | Command |
|---|---|
| Full build, tests included | `./gradlew build` |
| One module | `./gradlew :common:test` |
| The distributed jar | `./gradlew :platforms:engine:shadowJar` |

The jar is `platforms/engine/build/libs/MCPass-{version}.jar`. Use the bundled wrapper; it provisions its own JDK 25 toolchain through the foojay resolver.

## Configuration

`build.gradle` applies `io.github.mcengine.build-logic` 0.3.0 from the Gradle Plugin Portal and sets `mcengineBuild.pluginName`. The plugin supplies group and version, the toolchain, UTF-8, the repositories, the server APIs, JUnit, the `plugin.yml` expansion, the jar names, publishing and the shaded engine jar. `publishedModules` adds `tools`, which is not published by default. `packageRepositories` names the GitHub Packages the build reads; they need `GITHUB_ACTOR` and `GITHUB_TOKEN` (a token with `read:packages`) in the environment.

A module's build file holds only the dependencies it adds. `platforms/engine` adds none and has no build file.

## Tests

| Module | Covers |
|---|---|
| `common` | Backend selection, the provider, the SQLite backend, its accounts, failing calls on every kind of backend, the editor page cache, level purchases. |
| `tools` | The AI tools and their permission nodes. |
| `bukkit` | The MCEconomy bridge, activating and giving a pass head, storing an item page. |
| `platforms/engine` | `plugin.yml` against the code: main class, dependencies, permission nodes. |

## Rules and Invariants

- `./gradlew build` passes before every commit that changes code, resources or a build file.
- The configuration cache is on in `gradle.properties`, so a build script change must stay safe for it.
