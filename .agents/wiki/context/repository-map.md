---
name: Repository Map
description: Orientation for an agent opening the MCPass repository, covering modules, packages, commands, tests and where each concern lives.
---

# Repository Map

**MCPass** is a pass plugin for SpigotMC, PaperMC and Folia, shipped as one
universal jar (`MCPass-{version}.jar`). Players own passes with points, an active
pass, and levels bought with MCEconomy currency. All packages sit under
`io.github.mcbelith.mcpass`.

## Modules

`settings.gradle` (`rootProject.name = mcpass`) includes:

| Module | What it holds | Published |
|---|---|---|
| `api` | Contracts and models: `PassProvider`, `api/model` (`MCPass`, `MCPassDefinition`, `Account`, `PassCurrencies`), `api/db/IMCPassDB`. | Yes |
| `common` | `MCPassProvider` (facade and RAM active-pass cache), `MCPassManager` (backend factory), `account/`, `level/`, `cache/PassPageMemory`, `db/` backends, `central/MCPassCentralServer`, and `resources/schema/accounts/`. | Yes |
| `tools` | MCAgents tools (`PassTools`, `PluginTool`, `MCAgentsToolAdapter`, `PassToolPort`). Pure Java, `compileOnly` on `api`. | Yes, as `mcpass-tools` |
| `bukkit` | `AbstractMCPassPlugin`, `commands/`, `tabcompleter/`, `gui/`, `listeners/`, `scheduler/`, `agents/` (MCAgents bridge), `economy/` (MCEconomy bridge), `util/` (head items, `InventorySerialization`). | Yes |
| `platforms:spigotmc`, `papermc`, `foliamc` | Entry points with their own `plugin.yml` and `config.yml`. Folia adds `FoliaPlatformScheduler`. | No |
| `platforms:engine` | `MCPassEnginePlugin`, which detects the server and installs the matching scheduler. Shades everything into the one jar. | No |

The root `build.gradle` applies the `io.github.mcengine.build-logic` convention
plugin and adds `tools` to its `publishedModules`. Other root files: `DESIGN.md`
(the "Silver Glass" design system reference), `.devcontainer/` (Java 25), and
`.github/workflows/` (see below).

## Commands

Use the committed wrapper. The toolchain is Java 25, provisioned by the Foojay
resolver in `settings.gradle`.

| Command | What it does |
|---|---|
| `./gradlew build` | Compiles every module, runs all tests, builds the engine jar. |
| `./gradlew test` | Runs the unit tests. |
| `./gradlew :platforms:engine:shadowJar` | Builds `MCPass-{version}.jar`. |

Tests live in `common` (10 classes, including `SharedAccountsTest`, which pins
the canonical `accounts` SQL by SHA-256) and `tools` (4). `api`, `bukkit` and the
platform modules have none.

## Workflows

| File | What it does |
|---|---|
| `.github/workflows/publish.yml` | On a merged `release/{version}` pull request: tests, publishes the libraries, tags `v{version}`. Calls `MCEngine/actions`. |
| `.github/workflows/release.yml` | After Publish: attaches `MCPass-{version}.jar` to the GitHub release. |

No workflow runs on an ordinary push or pull request.

## Config

`config.yml` keys: `enable` (default `false`), `pass.success_points`,
`GUI.in_memory_count_down`, `database.type` (`sqlite`, `mysql`, `postgresql`,
`mongodb`, `central`) with one block per backend, and `central_server.url`,
`.token`, `.timeout_seconds`.

## Version

The version is `project-version` in `gradle.properties`. Every `plugin.yml`
resolves it as `${version}`. Release notes live in
`wiki/logs/{Major}/{Minor}/{Patch}/CHANGELOG.md`.
