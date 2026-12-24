---
name: Project Status
description: Current state of the MCPass repository, including implemented capabilities, build and test health, and versions, as last verified.
tags:
  - agents/state
updated: 2026-12-24
---

# Project Status

> [!abstract] Snapshot
> MCPass is at `project-version=0.14.0`. Shared code comes from the MCLibs plugin. Passes, levels bought with MCEconomy currency, read-only MCAgents tools and the shared `accounts` foreign key are implemented. `MCPassProvider` is the whole API and is registered with Bukkit's services manager.

## Implemented Capabilities

- Skills for developers of other plugins in `skills/`, and repository skills that stand alone: complete.
- One API file, `MCPassProvider`: complete, see [[0008-one-api-file]].
- Passes owned by the player account, many per account with one active: complete, see [[account-model]].
- Storage backends `sqlite`, `mysql`, `postgresql`, `mongodb`, `central`: complete, see [[plugin-descriptors#config.yml]]. `central` needs `MCEngine/server-axum` 1.0.0 or newer, see [[0009-central-routes-under-api-mcpass]].
- Shared `accounts` table with a foreign key from `mcpass_accounts`: complete, see [[0005-reference-shared-accounts-table]].
- Pass levels bought in a per-pass MCEconomy currency (`/mcpass level`, `/mcpass unlock`, `/mcpass currency`): complete, see [[host-bridges#MCEconomy]].
- Read-only MCAgents tools with permission nodes: complete, see [[host-bridges#MCAgents]].
- Universal jar for SpigotMC, PaperMC and Folia: complete, see [[module-layout]].
- `/mcpass version check` and one check after every server start, through `PluginVersions` of MCLibs.

## Build and Test Health

| Check | Command | Last Result | Verified |
|---|---|---|---|
| Build and unit tests | `./gradlew build` | passes | 2026-12-24 |

## Versions and Environment

- `project-version=0.14.0` in `gradle.properties`.
- Convention plugin `io.github.mcengine.build-logic` 0.4.1 in `build.gradle`; the Java 25 toolchain, JUnit and the server APIs (`spigot-api` 26.4, `folia-api` 26.3) come from it.
- MCLibs `plugin-libs-*` 0.5.0 and `mceconomy-common` 3.0.0, both `compileOnly`.
- Database drivers come from MCLibs at run time, and Gson from the server; tests use `sqlite-jdbc 3.55.0.0`, Mockito `5.25.0`.

## Last Change

- [[2026-12-24-version-check|Plugin Class and Version Check]]
