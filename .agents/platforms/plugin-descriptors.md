---
name: Plugin Descriptors
description: The plugin.yml that the universal MCPass jar ships, and the setting defaults.
tags:
  - agents/domain
  - area/platforms
related:
  - "[[module-layout]]"
  - "[[host-bridges]]"
source-paths:
  - bukkit/src/main/resources/
updated: 2026-12-26
---

# Plugin Descriptors

The only `plugin.yml` is in `bukkit/src/main/resources/`, and the only setting defaults are in `DefaultSettings` in `bukkit`.

## plugin.yml

- `name` and `version` are expanded from `${name}` and `${version}` by the build.
- `main` is `io.github.mcbelith.mcpass.bukkit.MCPassPlugin`.
- `depend: [MCLibs]` and `softdepend: [MCAgents, MCEconomy, MCMultiverse, MCRealm]`.
- Command `mcpass` with `aliases: [pass]`. Its `permission:` lists every command node, because any one of them is enough, and its `usage` names no subcommand, because the server prints it to everyone.
- There is no `libraries:` block: MCLibs provides the database drivers, and the server Gson.
- `permissions:` declares `mcpass.gui`, `mcpass.get`, `mcpass.list`, `mcpass.active`, `mcpass.level`, `mcpass.unlock` and `mcpass.all` (default `true`), `mcpass.grant`, `mcpass.points`, `mcpass.rename`, `mcpass.admin`, `mcpass.get.any`, `mcpass.editor`, `mcpass.create` and `mcpass.version` (default `op`) and one `mcpass.tool.<tool name>` node per AI tool (the ones every player may use under `mcpass.tool.*`).

## Settings

Keys: `pass.success_points`, `GUI.in_memory_count_down`, `database.type` (`sqlite` default, `mysql`, `postgresql`, `mongodb`, `central`) with one block per backend (`ssl` in `mysql` and `postgresql` also checks the certificate), and `central_server.url`, `central_server.token`, `central_server.timeout_seconds`. The token is an issued key with the scope `mcpass`, or the `MCCENTRAL_SERVER_API_KEY`, of `MCEngine/server-axum` 1.0.0 or newer.

## Rules and Invariants

- Never put a real token or password in `DefaultSettings`; the shipped values are placeholders.
