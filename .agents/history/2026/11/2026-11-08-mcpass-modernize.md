---
name: 2026-11-08 MCPass Modernize
description: Task record for bringing MCPass up to the MCAgents layout, the MCEngine build and CI, MCAgents tools, and optional MCIdentity with account_type/account_uuid keys.
tags:
  - agents/history
  - area/release
date: 2026-11-08
---

# 2026-11-08 MCPass Modernize

Status: done

**Goal.** MCPass matches the other MCEngine-family plugins: the MCAgents project
layout and versions, the shared MCEngine build logic and release workflows, AI tools
for MCAgents, and MCIdentity as an optional dependency.

**Objective.** On master: the build applies `io.github.mcengine.build-logic`
0.1.0 and compiles against Minecraft 26.3; Publish and Release call
`MCEngine/actions`; a `tools` module registers MCAgents tools by reflection when
MCAgents is installed; passes are keyed by `(account_type, account_uuid)`, with
`identity` accounts when MCIdentity is bound and `player` accounts without it, and
existing rows migrated in place; the release ships as `v0.6.0` with green Publish
and Release runs.

**Detail.** Pure-Java `api`/`common`/`tools` never import a platform type.
MCAgents and MCIdentity stay off the compile classpath. Existing SQL and MongoDB
data must survive the upgrade. The central client keeps its `/v1/passes` paths
(server-expressjs serves no MCPass routes yet) and adds the account type.

## Tasks

| # | Title | Scope | Branch | Files / areas | PR |
|---|---|---|---|---|---|
| 1 | Plan record | This file | `plan/mcpass-modernize` | `.agents/memory/tasks/`, `.gitignore` | #7 |
| 2 | Shared build logic | Convention plugin 0.1.0, Minecraft 26.3, no shadow version | `build/gradle-plugin` | `settings.gradle`, `build.gradle`, `*/build.gradle` | #8 |
| 3 | Release workflows | Publish + Release callers of `MCEngine/actions` | `ci/release-workflows` | `.github/workflows/` | #9 |
| 4 | Account keys and optional MCIdentity | `Account` model, `(account_type, account_uuid)` keys, in-place migration, softdepend | `feat/account-keys` | `api`, `common/db`, `common/central`, `bukkit`, `plugin.yml` | #10 |
| 5 | MCAgents tools | `tools` module, reflective adapter, softdepend | `feat/mcagents-tools` | `tools/`, `bukkit`, engine build, `plugin.yml` | #11 |
| 6 | Release | Version, changelog, record close | `release/0.6.0` | `gradle.properties`, `wiki/logs/0/6/0/` | #12 |

Task 4 comes before task 5 (the user listed them the other way round) because the
tools read passes by account and need the account model first.

## Decisions

- Version `0.6.0`: the `api` contract changes (UUID parameters become `Account`), which
  is a minor bump below 1.0.0.
- MCIdentity installed but unbindable: pass features stay off and a warning is
  logged (MCEconomy's behaviour), rather than MCStory's player fallback, so new
  player passes never hide an identity's existing ones. Changed from the first
  draft of this plan during task 4.
- Tools are read-only and caller-own-data, per the MCAgents tools convention.

### Task 1 — plan/mcpass-modernize

Created this record and ignored `.agents/plans/`. Nothing else changed.

### Task 2 — build/gradle-plugin

The root build is now `io.github.mcengine.build-logic` 0.1.0 with only the POM
values that differ (`pomUrl`, `mcbelith` developer); `settings.gradle` resolves the
plugin from `MCEngine/gradle-plugin`. Shadow lost its version in every module.
Every platform compiles against Minecraft 26.3 (`spigot-api 26.3-R0.1-SNAPSHOT`,
`paper-api 26.3.build.+`, `folia-api 26.3.build.5-alpha`), as MCAgents does.
Published artifactIds become `mcpass-api`, `mcpass-common`, `mcpass-bukkit`.
`./gradlew build` passes. Docs updated: requirements, environment, README, INDEX.

### Task 3 — ci/release-workflows

Added `.github/workflows/publish.yml` and `release.yml`, thin callers of
`MCEngine/actions/.github/workflows/{publish,release}.yml@master`, copied from
MCAgents. Publish runs only when a `release/{version}` pull request merges into
master (or by hand on master); Release follows it and attaches `MCPass-{version}.jar`.
INDEX and the environment page describe them.

### Task 4 — feat/account-keys

- `api`: `Account(type, uuid)` and `AccountTypes` (`player`, `identity`, any
  lower-case snake_case type up to 50 characters); `PassProvider`, `IMCPassDB` and
  `MCPass` take and return `Account` instead of an identity UUID (breaking).
- `common`: every backend keys `mcpass_accounts` by `(account_type, account_uuid,
  mcpass_id)`. 0.5.x tables (`identity_uuid`) are migrated in place on start —
  SQLite rebuild in one transaction, PostgreSQL ALTERs in one transaction,
  MySQL repeat-safe ALTERs, MongoDB pipeline update + old index drop. Verified
  against SQLite (unit test), PostgreSQL 16 and MariaDB 10.11 (local servers, test
  not committed); MongoDB not run (no server here).
- `common/account`: `AccountResolver` (players / identities / unavailable),
  `AccountLookup`, `IdentitySource`.
- Central client: passes moved to `/v1/accounts/{type}/{uuid}/passes[...]`; no
  server serves MCPass routes yet (server-expressjs has none), so nothing breaks.
- `bukkit`: `AccountBinding` picks the resolver; `MCIdentityBridge` implements
  `IdentitySource`; commands, menus and activation use the resolver. Heads tagged
  `identity` or `player` activate for the clicker's own account.
- `plugin.yml`: `depend: [MCIdentity]` → `softdepend: [MCIdentity]`.
- AGENTS.md "Identity binding" rule rewritten as "Account binding" — the user's
  Task 3 replaces it.

### Task 5 — feat/mcagents-tools

- New pure-Java `tools` module (published as `mcpass-tools`, `compileOnly` api):
  `PluginTool`, `ToolCaller`, `MCAgentsToolAdapter` (copied from MCStory's
  convention), `PassToolPort`, `PassTools`, and three read-only tools —
  `mcpass_get_my_passes`, `mcpass_get_my_active_pass` (online player callers
  only, own account via the same resolver as the plugin) and
  `mcpass_list_passes` (definition ids only). Category `mcpass`.
- `bukkit/agents`: `MCAgentsBridge` registers them through MCAgents'
  `getProvider().registerTool` by reflection; `BukkitPassToolPort` reads players,
  accounts and passes. `bukkit` takes `compileOnly project(':tools')`, the engine
  `implementation` (shaded), platform modules `testImplementation`.
- `plugin.yml`: `softdepend: [MCIdentity, MCAgents]`. New page `wiki/ai-tools.md`.

### Task 6 — release/0.6.0

`project-version` 0.5.0 → 0.6.0 and `wiki/logs/0/6/0/CHANGELOG.md`. PR numbers
filled in above. Record closed.
