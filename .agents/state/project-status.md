---
name: Project Status
description: Current state of the MCPass repository, including implemented capabilities, build and test health, and versions, as last verified.
tags:
  - agents/state
updated: 2026-12-04
---

# Project Status

> [!abstract] Snapshot
> MCPass is at `project-version=0.10.0` on `master`. Passes, levels bought with MCEconomy currency, read-only MCAgents tools and the shared `accounts` foreign key are implemented. No open feature branch is recorded.

## Implemented Capabilities

- Passes owned by the player account, many per account with one active: complete, see [[account-model]].
- Storage backends `sqlite`, `mysql`, `postgresql`, `mongodb`, `central`: complete, see [[plugin-descriptors#config.yml]].
- Shared `accounts` table with a foreign key from `mcpass_accounts`: complete, see [[0005-reference-shared-accounts-table]].
- Pass levels bought in a per-pass MCEconomy currency (`/mcpass level`, `/mcpass unlock`, `/mcpass currency`): complete, see [[host-bridges#MCEconomy]].
- Read-only MCAgents tools with permission nodes: complete, see [[host-bridges#MCAgents]].
- Universal jar for SpigotMC, PaperMC and Folia: complete, see [[module-layout]].

## Build and Test Health

| Check | Command | Last Result | Verified |
|---|---|---|---|
| Build and unit tests | `./gradlew build` | not run (the Java 25 toolchain could not be downloaded in this environment) | 2026-12-04 |

## Versions and Environment

- `project-version=0.10.0` in `gradle.properties`.
- Convention plugin `io.github.mcengine.build-logic` `0.1.0` in `build.gradle`; Java 25 toolchain from it.
- Minecraft API 26.3: `spigot-api 26.3-R0.1-SNAPSHOT`, `paper-api 26.3.build.+`, `folia-api 26.3.build.5-alpha` in the module `build.gradle` files.
- Drivers: `postgresql 42.7.11`, `mongodb-driver-sync 5.7.0`, `gson 2.13.1` (runtime via `plugin.yml` `libraries:`); tests use `sqlite-jdbc 3.50.3.0`, JUnit `6.1.0`, Mockito `5.23.0`.

## Last Change

- [[2026-12-04-update-agent-docs|2026-12-04 Update Agent Docs]]
