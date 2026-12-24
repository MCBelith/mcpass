---
name: Plugin Descriptors
description: The plugin.yml and config.yml that the universal MCPass jar ships.
tags:
  - agents/domain
  - area/platforms
related:
  - "[[module-layout]]"
  - "[[host-bridges]]"
source-paths:
  - platforms/engine/src/main/resources/
updated: 2026-12-24
---

# Plugin Descriptors

The only `plugin.yml` and `config.yml` are in `platforms/engine/src/main/resources/`.

## plugin.yml

- `name` and `version` are expanded from `${name}` and `${version}` by the build.
- `main` is `io.github.mcbelith.mcpass.bukkit.MCPassPlugin`.
- `depend: [MCLibs]` and `softdepend: [MCAgents, MCEconomy, MCMultiverse, MCRealm]`.
- Command `mcpass` with `aliases: [pass]`.
- There is no `libraries:` block: MCLibs provides the database drivers, and the server Gson.
- `permissions:` declares `mcpass.admin`, `mcpass.editor` and `mcpass.create` (default `op`) and one `mcpass.tool.<tool name>` node per AI tool under `mcpass.tool.*`.

## config.yml

Keys: `enable` (default `false`), `pass.success_points`, `GUI.in_memory_count_down`, `database.type` (`sqlite` default, `mysql`, `postgresql`, `mongodb`, `central`) with one block per backend, and `central_server.url`, `central_server.token`, `central_server.timeout_seconds`. The token is the `MCCENTRAL_SERVER_API_KEY` of `MCEngine/server-axum` 1.0.0 or newer.

## Rules and Invariants

- Never put a real token or password in a `config.yml`; the shipped values are placeholders.
