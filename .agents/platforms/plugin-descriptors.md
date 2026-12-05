---
name: Plugin Descriptors
description: The plugin.yml and config.yml files that each MCPass platform module ships, and what must stay identical across them.
tags:
  - agents/domain
  - area/platforms
related:
  - "[[module-layout]]"
  - "[[host-bridges]]"
source-paths:
  - platforms/engine/src/main/resources/
  - platforms/spigotmc/src/main/resources/
  - platforms/papermc/src/main/resources/
  - platforms/foliamc/src/main/resources/
updated: 2026-12-04
---

# Plugin Descriptors

Four modules each ship a `plugin.yml` and a `config.yml` under `src/main/resources/`: `platforms/engine`, `platforms/spigotmc`, `platforms/papermc` and `platforms/foliamc`. Only the engine's `plugin.yml` ends up in the distributed jar.

## plugin.yml

- `version` is expanded from `${version}` by `processResources`.
- `softdepend: [MCAgents, MCEconomy, MCMultiverse, MCRealm]`.
- Command `mcpass` with `aliases: [pass]`.
- `libraries:` lists the runtime-downloaded drivers (Gson, PostgreSQL, MongoDB).
- `permissions:` declares `mcpass.admin`, `mcpass.editor` and `mcpass.create` (default `op`) and one `mcpass.tool.<tool name>` node per AI tool under `mcpass.tool.*`.

## config.yml

Keys: `enable` (default `false`), `pass.success_points`, `GUI.in_memory_count_down`, `database.type` (`sqlite` default, `mysql`, `postgresql`, `mongodb`, `central`) with one block per backend, and `central_server.url`, `central_server.token`, `central_server.timeout_seconds`.

## Rules and Invariants

- A change to commands, permissions, dependencies, libraries or config keys is made in all four `plugin.yml` or all four `config.yml` files. ^four-descriptors
- Never put a real token or password in a `config.yml`; the shipped values are placeholders.
