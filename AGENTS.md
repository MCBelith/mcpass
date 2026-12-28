---
name: Agent Entry File
description: Entry point for AI agents working in the MCPass repository. Summarizes the repository and links to detailed docs, skills, current state, and history.
tags:
  - agents/entry
updated: 2026-12-24
---

# Agent Entry File

> [!info] Audience
> This file and everything under `.agents/` are written for AI agents working in this repository. Human-facing documentation lives in `README.md`, `DESIGN.md` and `wiki/`.

MCPass is a pass plugin for SpigotMC, PaperMC and Folia, shipped as one universal jar. Players own passes with points, one active pass, and levels bought with MCEconomy currency. Every pass belongs to an account in the shared `accounts` table. The `api`, `common`, `tools` and `bukkit` modules are also published as libraries.

## Tech Stack

- Java 25 toolchain, Gradle wrapper, convention plugin `io.github.mcengine.build-logic` 0.5.1 (`build.gradle`, `settings.gradle`).
- Spigot API 26.4; Shadow for the universal jar.
- Storage: SQLite, MySQL, PostgreSQL, MongoDB, or the MCEngine central server.
- MCLibs 0.14.0 (`mclibs-*`, `compileOnly`, from GitHub Packages): shared code, a hard dependency at runtime.
- JUnit Jupiter for unit tests, Mockito where a test needs a mock.

## Repository Map

| Path | Purpose |
|------|---------|
| `api/` | Pure Java contracts and models. Published. |
| `common/` | `MCPassProvider` (the one API file), levels, storage backends. Published. |
| `tools/` | Pure Java MCAgents AI tools. Published. |
| `bukkit/` | The plugin on every server: entry point, commands, menus, editor, host bridges. Published. Holds `plugin.yml` and `settings.yml`, and builds the server jar. |
| `.github/workflows/` | Publish and Release workflows. |
| `wiki/` | Human docs and changelogs (`wiki/logs/`). |
| `.devcontainer/` | Java 25 dev container. |
| `skills/` | Skills for developers of other plugins, published on the website. |

## Key Boundaries

- `MCPassProvider` in `common` is the whole API and holds no logic; everything else calls it. See [Decision 0008](.agents/decisions/0008-one-api-file.md).
- `MCPassPlugin` holds only what the server calls and hands it to `MCPassLifecycle`. Put API in `MCPassProvider`, never in the plugin class.
- `api`, `common` and `tools` never import a platform or host plugin type; see [Module Layout](.agents/architecture/module-layout.md).
- Shared code comes from MCLibs and is never copied or shaded; see [Module Layout](.agents/architecture/module-layout.md).
- MCAgents and MCEconomy are optional; see [Host Bridges](.agents/bukkit/host-bridges.md).
- Pass data is keyed by `(account_type, account_uuid)`; see [Account Model](.agents/common/account-model.md).
- Never change `project-version` or any other version carrier without the owner's approval; see [Release Workflows](.agents/ci/release-workflows.md).
- Every change is written to the log of MCLibs: `PassLogEntries` says what a call of `IMCPassDB` changed. Give a new storage function that changes something a case there, with a test, and never log a secret, chat text, a place or an item.

## External Integrations

- MCLibs (`MCEngine/mclibs`), required: see [Decision 0006](.agents/decisions/0006-shared-code-from-mclibs.md).
- MCAgents and MCEconomy, optional: see [Host Bridges](.agents/bukkit/host-bridges.md) and [Decision 0007](.agents/decisions/0007-compile-against-mceconomy.md).
- MCMultiverse and MCRealm: shared `accounts` table and `softdepend`, see [Account Model](.agents/common/account-model.md).
- The central server (`MCEngine/server-axum`, 1.0.0 or newer), under `/api/mcpass`: see [Decision 0009](.agents/decisions/0009-central-routes-under-api-mcpass.md).
- `MCEngine/gradle-plugin` and `MCEngine/actions`: build logic and reusable workflows, see [Gradle Build](.agents/gradle/gradle-build.md) and [Release Workflows](.agents/ci/release-workflows.md).

## Documentation

- [Module Layout](.agents/architecture/module-layout.md): modules, packages and import boundaries.
- [Gradle Build](.agents/gradle/gradle-build.md): build configuration, tests and the verification rule.
- [Release Workflows](.agents/ci/release-workflows.md): Publish and Release workflows and version carriers.
- [Account Model](.agents/common/account-model.md): pass ownership and the tables MCPass uses.
- [Host Bridges](.agents/bukkit/host-bridges.md): MCAgents and MCEconomy bridges.
- [Plugin Descriptors](.agents/platforms/plugin-descriptors.md): `plugin.yml` and `settings.yml` of the universal jar.
- [Wiki Sync Rules](.agents/wiki/wiki-sync-rules.md): which `wiki/` page or `README.md` section a change updates.

## Skills

### For Changing This Repository

- [Add a Provider Function](.agents/skills/add-provider-function/SKILL.md): a new function of `MCPassProvider`.
- [Build and Test](.agents/skills/build-and-test/SKILL.md): verify any change.
- [Add a Pass Subcommand](.agents/skills/add-subcommand/SKILL.md): `/mcpass` gains a subcommand.
- [Add a Database Backend](.agents/skills/add-database-backend/SKILL.md): a new `database.type`.
- [Add an AI Tool](.agents/skills/add-ai-tool/SKILL.md): a new MCAgents tool.
- [Cut a Release](.agents/skills/cut-a-release/SKILL.md): an approved version ships.
- [Maintain Agent Docs](.agents/skills/maintain-agent-docs/SKILL.md): keep `.agents/` current.

### For Plugins That Use MCPass

- [Read Passes](skills/mcpass-read-passes/SKILL.md): passes of a player.
- [Give a Pass](skills/mcpass-give-pass/SKILL.md): grant ownership.
- [Activate a Pass](skills/mcpass-activate-pass/SKILL.md): switch or clear the active pass.
- [Change Points](skills/mcpass-change-points/SKILL.md): add, take or set points.
- [Set Expiry](skills/mcpass-set-expiry/SKILL.md): when a pass ends.
- [Buy a Level](skills/mcpass-buy-level/SKILL.md): price and sell the next level.
- [Set a Level](skills/mcpass-set-level/SKILL.md): change a level for free.
- [Define a Pass](skills/mcpass-define-pass/SKILL.md): create and list definitions.
- [Set a Level Price](skills/mcpass-set-level-price/SKILL.md): currency, cost and cap.
- [Edit Pass Items](skills/mcpass-edit-pass-items/SKILL.md): read and write item pages.

## State and History

- [Project Status](.agents/state/project-status.md): current state of the repository
- [Open Work](.agents/state/open-work.md): in-progress and planned work
- [Known Issues](.agents/state/known-issues.md): known bugs and limitations
- [History Index](.agents/history/history-index.md): chronological record of changes
- [Decisions Index](.agents/decisions/decisions-index.md): significant technical decisions

## Working Rules

- Before starting a task, read Project Status and Open Work.
- After changing the repository, update the affected `.agents/` files and add a history entry, as described in [Maintain Agent Docs](.agents/skills/maintain-agent-docs/SKILL.md).
- `.agents/plans/` is local scratch and is never committed.
