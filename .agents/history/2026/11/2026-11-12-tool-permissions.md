---
name: 2026-11-12 Tool Permissions
description: Task record for giving every MCPass AI tool a permission node that MCAgents 6.9.0 filters a player's tool list by, released as 0.7.0.
tags:
  - agents/history
  - area/release
date: 2026-11-12
---

# 2026-11-12 Tool Permissions

**Status:** done

*Opened on project version 0.6.0; closed on 0.7.0.*

## Goal

A player never spends tokens on MCPass tool definitions they cannot use. MCAgents 6.9.0
offers a player only the tools they are OP for or hold the node of, and checks the node
again when a tool runs; this plugin names the node of each of its tools.

## Objective

* `PluginTool#getPermission()` exists, defaulting to `mcpass.tool.<tool_name>`, and the
  MCAgents adapter answers `getPermission` with it.
* Tools that already guard their action with a node return that node instead.
* Every node is declared in the engine, spigotmc, papermc and foliamc `plugin.yml`.
* Older MCAgents versions keep working: they never ask for the node.
* `./gradlew build` passes; Publish and Release are green on 0.7.0.

## Nodes

| Tool | Node | Default |
|---|---|---|
| `mcpass_list_passes` | `mcpass.tool.mcpass_list_passes` | `true` |
| `mcpass_get_my_passes` | `mcpass.tool.mcpass_get_my_passes` | `true` |
| `mcpass_get_my_active_pass` | `mcpass.tool.mcpass_get_my_active_pass` | `true` |

## Decisions taken while the owner was away

| Question | Choice |
|---|---|
| Node names | `mcpass.tool.<tool_name>` for tools every player may use; an existing node for a tool that already had one. |
| Version | `0.7.0`: new nodes and a new default method, nothing breaks. |

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Record the plan | `plan/tool-permissions` | #14 |
| 2 | Name a permission node for every tool | `feat/tool-permissions` | #15 |
| 3 | Release 0.7.0 | `release/0.7.0` | #16 |

## Progress

### Task 1 — plan/tool-permissions

Record opened. Nothing built yet.

### Task 2 — feat/tool-permissions

* `PluginTool#getPermission()` defaults to `mcpass.tool.<tool_name>`; the MCAgents adapter
  answers `getPermission` with it.
* No tool had a node of its own; every tool uses the default node.
* All four `plugin.yml` declare the nodes in the table above.
* `wiki/ai-tools.md` documents the nodes.

### Task 3 — release/0.7.0

`project-version` 0.7.0, `wiki/logs/0/7/0/CHANGELOG.md`, record closed.
