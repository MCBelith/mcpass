---
name: Agent Entry File
description: Entry point for AI agents working in the MCPass repository. Summarizes the repository and links to detailed docs, skills, current state, and history.
tags:
  - agents/entry
updated: 2026-12-04
---

# Agent Entry File

> [!info] Audience
> This file and everything under `.agents/` are written for AI agents working in this repository. Human-facing documentation lives in `README.md`, `DESIGN.md` and `wiki/`.

MCPass is a pass plugin for SpigotMC, PaperMC and Folia, shipped as one universal jar. Players own passes with points, one active pass, and levels bought with MCEconomy currency. Every pass belongs to an account in the shared `accounts` table. The `api`, `common`, `tools` and `bukkit` modules are also published as libraries.

## Tech Stack

- Java 25 toolchain, Gradle wrapper, convention plugin `io.github.mcengine.build-logic` `0.1.0` (`build.gradle`, `settings.gradle`).
- Bukkit, Paper and Folia APIs for Minecraft 26.3; Shadow for the universal jar.
- Storage: SQLite, MySQL, PostgreSQL, MongoDB, or the MCPass central REST server.
- JUnit Jupiter and Mockito for unit tests in `common` and `tools`.

## Repository Map

| Path | Purpose |
|------|---------|
| `api/` | Pure Java contracts and models. Published. |
| `common/` | `MCPassProvider`, accounts, levels, storage backends. Published. |
| `tools/` | Pure Java MCAgents AI tools. Published. |
| `bukkit/` | Plugin core: commands, GUIs, editor, schedulers, host bridges. Published. |
| `platforms/` | `spigotmc`, `papermc`, `foliamc` entry points and `engine`, the only distributed jar. |
| `.github/workflows/` | Publish and Release workflows. |
| `wiki/` | Human docs and changelogs (`wiki/logs/`). |
| `.devcontainer/` | Java 25 dev container. |

## Key Boundaries

- `api`, `common` and `tools` never import a platform or host plugin type; see [Module Layout](.agents/architecture/module-layout.md).
- MCAgents and MCEconomy are optional and bound by reflection; see [Host Bridges](.agents/bukkit/host-bridges.md).
- Pass data is keyed by `(account_type, account_uuid)`; see [Account Model](.agents/common/account-model.md).
- Never change `project-version` or any other version carrier without the owner's approval; see [Release Workflows](.agents/ci/release-workflows.md).

## External Integrations

- MCAgents and MCEconomy plugins: reflective bridges in `bukkit/`, see [Host Bridges](.agents/bukkit/host-bridges.md).
- MCMultiverse and MCRealm: shared `accounts` table and `softdepend`, see [Account Model](.agents/common/account-model.md).
- `MCEngine/gradle-plugin` and `MCEngine/actions`: build logic and reusable workflows, see [Gradle Build](.agents/build/gradle-build.md) and [Release Workflows](.agents/ci/release-workflows.md).

## Documentation

- [Module Layout](.agents/architecture/module-layout.md): modules, packages and import boundaries.
- [Gradle Build](.agents/build/gradle-build.md): build configuration, tests and the verification rule.
- [Release Workflows](.agents/ci/release-workflows.md): Publish and Release workflows and version carriers.
- [Account Model](.agents/common/account-model.md): pass ownership and the tables MCPass uses.
- [Host Bridges](.agents/bukkit/host-bridges.md): MCAgents and MCEconomy bridges.
- [Plugin Descriptors](.agents/platforms/plugin-descriptors.md): `plugin.yml` and `config.yml` in the four platform modules.
- [Wiki Sync Rules](.agents/wiki/wiki-sync-rules.md): which `wiki/` page or `README.md` section a change updates.

## Skills

- [Build and Test](.agents/skills/build/build-and-test.md): verify any change.
- [Add a Pass Subcommand](.agents/skills/commands/add-subcommand.md): `/mcpass` gains a subcommand.
- [Add a Database Backend](.agents/skills/storage/add-database-backend.md): a new `database.type`.
- [Add an AI Tool](.agents/skills/tools/add-ai-tool.md): a new MCAgents tool.
- [Cut a Release](.agents/skills/release/cut-a-release.md): an approved version ships.
- [Maintain Agent Docs](.agents/skills/agent-docs/maintain-agent-docs.md): keep `.agents/` current.

## State and History

- [Project Status](.agents/state/project-status.md): current state of the repository
- [Open Work](.agents/state/open-work.md): in-progress and planned work
- [Known Issues](.agents/state/known-issues.md): known bugs and limitations
- [History Index](.agents/history/history-index.md): chronological record of changes
- [Decisions Index](.agents/decisions/decisions-index.md): significant technical decisions

## Working Rules

- Before starting a task, read Project Status and Open Work.
- After changing the repository, update the affected `.agents/` files and add a history entry, as described in [Maintain Agent Docs](.agents/skills/agent-docs/maintain-agent-docs.md).
- `.agents/plans/` is local scratch and is never committed.
