---
name: Project Status
description: Current state of the MCPass repository, including implemented capabilities, build and test health, and versions, as last verified.
tags:
  - agents/state
updated: 2027-01-02
---

# Project Status

> [!abstract] Snapshot
> MCPass is at `project-version=0.25.0`. Shared code comes from the MCLibs plugin. Passes, levels bought with MCEconomy currency, MCAgents tools (reading and changing passes) and the shared `accounts` foreign key are implemented. `MCPassProvider` is the whole API and is registered with Bukkit's services manager.

## Implemented Capabilities

- Skills for developers of other plugins in `skills/`, and repository skills that stand alone: complete.
- One API file, `MCPassProvider`: complete, see [[0008-one-api-file]].
- Passes owned by the player account, many per account with one active: complete, see [[account-model]].
- Storage backends `sqlite`, `mysql`, `postgresql`, `mongodb`, `central`: complete, see [[plugin-descriptors#Settings]]. `central` needs `MCEngine/server-axum` 1.17.0 or newer, see [[0009-central-routes-under-api-mcpass]].
- Shared `accounts` table with a foreign key from `mcpass_accounts`: complete, see [[0005-reference-shared-accounts-table]].
- Pass levels bought in a per-pass MCEconomy currency (`/mcpass level`, `/mcpass unlock`, `/mcpass currency`): complete, see [[host-bridges#MCEconomy]].
- MCAgents tools with permission nodes: complete, see [[host-bridges#MCAgents]].
- Rewards with costs, tasks and seasons (`/mcpass rewards`, `/mcpass cost`, AI tools): complete, see [[0012-rewards-with-costs]].
- Universal jar for SpigotMC, PaperMC and Folia: complete, see [[module-layout]].
- Tradable pass keys (`/mcpass give`, `mcpass_give_key`), used up by whoever claims the pass: complete.
- `/mcpass version check` and one check after every server start, through `PluginVersions` of MCLibs.
- `/mcpass ask` and `/mcpass chat`, and settings in the database of MCLibs: complete, see [[0011-settings-from-mclibs]]
- `/mcpass log`, and every change in the event and audit log of MCLibs: complete, see [[2026-12-28-event-and-audit-log]]

## Build and Test Health

| Check | Command | Last Result | Verified |
|---|---|---|---|
| Build and unit tests | `./gradlew build` | passed | 2026-12-28 |

## Versions and Environment

- `project-version=0.25.0` in `gradle.properties`.
- Convention plugin `io.github.mcengine.build-logic` 0.5.1 in `build.gradle`; the Java 25 toolchain, JUnit and the server API (`spigot-api` 26.4) come from it.
- MCLibs `mclibs-*` 0.21.0 and `mceconomy-common` 3.5.0, both `compileOnly`.
- Database drivers come from MCLibs at run time, and Gson from the server; tests use `sqlite-jdbc 3.55.0.0`, Mockito `5.25.0`.

## Last Change

- [[2027-01-02-reward-items|Reward Items by Name]]
- [[2027-01-02-pass-alerts|Pass Alerts and Player Lookup]]
