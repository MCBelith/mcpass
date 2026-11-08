---
name: mcpass-modernize
description: Task record for bringing MCPass up to the MCAgents layout, the MCEngine build and CI, MCAgents tools, and optional MCIdentity with account_type/account_uuid keys.
status: in-progress
---

# MCPass modernize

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
| 1 | Plan record | This file | `plan/mcpass-modernize` | `.agents/memory/tasks/`, `.gitignore` | |
| 2 | Shared build logic | Convention plugin 0.1.0, Minecraft 26.3, no shadow version | `build/gradle-plugin` | `settings.gradle`, `build.gradle`, `*/build.gradle` | |
| 3 | Release workflows | Publish + Release callers of `MCEngine/actions` | `ci/release-workflows` | `.github/workflows/` | |
| 4 | Account keys and optional MCIdentity | `Account` model, `(account_type, account_uuid)` keys, in-place migration, softdepend | `feat/account-keys` | `api`, `common/db`, `common/central`, `bukkit`, `plugin.yml` | |
| 5 | MCAgents tools | `tools` module, reflective adapter, softdepend | `feat/mcagents-tools` | `tools/`, `bukkit`, engine build, `plugin.yml` | |
| 6 | Release | Version, changelog, record close | `release/0.6.0` | `gradle.properties`, `wiki/logs/0/6/0/` | |

Task 4 comes before task 5 (the user listed them the other way round) because the
tools read passes by account and need the account model first.

## Decisions

- Version `0.6.0`: the `api` contract changes (UUID parameters become `Account`), which
  is a minor bump below 1.0.0.
- MCIdentity installed but unbindable: passes fall back to `player` accounts and a
  warning is logged, as MCStory 0.2.x does.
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
