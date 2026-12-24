---
name: build-and-test
description: Build MCPass and run its tests. Use after any change to code, resources or a build file, before the commit.
metadata:
  tags: agents/skill area/gradle
  related: "gradle-build"
  updated: "2026-12-24"
---

# Build and Test

Outcome: `./gradlew build` passes and `platforms/engine/build/libs/MCPass-{version}.jar` holds the change.

## Steps

1. While working, run the module you changed: `./gradlew :common:test`.
2. Before the commit, run `./gradlew build`. It needs `GITHUB_ACTOR` and `GITHUB_TOKEN` (a token with `read:packages`) in the environment for the GitHub Packages libraries.
3. For a change to resources or shading, check the jar: `unzip -l platforms/engine/build/libs/MCPass-*.jar`. It holds one `plugin.yml`, one `config.yml`, and only `io/github/mcbelith/mcpass` classes.

## Troubleshooting

> [!failure] No Java 25 toolchain
> The foojay resolver downloads one. Without network access, install JDK 25 and pass `-Dorg.gradle.java.installations.paths={path}`.

## Related

- [[gradle-build|Gradle Build]]
