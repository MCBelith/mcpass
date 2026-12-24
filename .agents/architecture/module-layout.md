---
name: Module Layout
description: The Gradle modules of MCPass, what each one holds, and the import boundaries between them.
tags:
  - agents/domain
  - area/architecture
related:
  - "[[gradle-build]]"
  - "[[account-model]]"
  - "[[host-bridges]]"
source-paths:
  - settings.gradle
  - api/
  - common/
  - tools/
  - bukkit/
  - platforms/
updated: 2026-12-24
---

# Module Layout

MCPass is a pass plugin for SpigotMC, PaperMC and Folia, shipped as one universal jar (`MCPass-{version}.jar`). All Java packages sit under `io.github.mcbelith.mcpass`.

## Structure

`settings.gradle` (`rootProject.name = 'mcpass'`) includes these modules:

| Module | What it holds | Published |
|---|---|---|
| `api` | Contracts and models: `api/model` (`MCPass`, `MCPassDefinition`, `PassCurrencies`), `api/db/IMCPassDB`. | Yes, `mcpass-api` |
| `common` | `MCPassProvider` (the whole API, see [[0008-one-api-file]]), `PassCodes`, `PassActivation`, `PassCurrencySaver`, `MCPassManager` (backend factory), `level/`, `cache/PassPageMemory`, `db/` (`SqlRunner` runs JDBC work, `SqlDialect` holds each server's statements, `AbstractSqlDB`, `MongoDB`), `central/MCPassCentralServer`. | Yes, `mcpass-common` |
| `tools` | MCAgents AI tools: `PassTools`, the base class `PassTool`, `PassToolPort`. `compileOnly` on `api`. | Yes, `mcpass-tools` |
| `bukkit` | `MCPassLifecycle`, which the plugin class starts on every server; `storage/StorageBootstrap`, `commands/`, `tabcompleter/`, `gui/`, `listeners/`, `agents/`, `economy/`, `util/`. | Yes, `mcpass-bukkit` |
| `platforms:engine` | `plugin.yml`, `config.yml` and their test. No Java of its own. Shades every module into the one jar. | No |

In `gui/`, `PassGuiService` is the player's menu, `PassSelectionMenu` and `PassItemEditor` are the editor, `PassDefinitionActions` creates passes and sets heads, and `MenuLayout` is the layout all of them share. In `commands/`, `MCPassCommand` routes, `PassAdminCommands` and `PassLevelCommands` hold the larger subcommands, and `PassPermissions` the nodes.

Other root paths: `DESIGN.md` (human design-system reference, "Silver Glass"), `.devcontainer/` (Java 25 dev container), `.github/workflows/` (see [[release-workflows]]), `wiki/` (human docs, see [[wiki-sync-rules]]).

## Rules and Invariants

- `common/.../MCPassProvider.java` is the only API file: each function makes one call, and work lives in the class it calls. Commands, menus, listeners, AI tools and other plugins go through it; it is registered with Bukkit's services manager and has no static instance. `MCPassProviderTest.apiFileOnly` guards it. `PassHeadResolver` and the editor use it too; only `StorageBootstrap`, `PassLevelService` and the provider touch `IMCPassDB`. ^one-api-file
- `api`, `common` and `tools` are pure Java. Never import a Bukkit, platform, MCEconomy or MCAgents type there. Platform code lives only in `bukkit`. ^module-boundaries
- MCLibs supplies the account key, the shared `accounts` table, the agent contract, the central client, head textures and the scheduler. It is a hard dependency, compiled against as `compileOnly` and never shaded or copied; see [[0006-shared-code-from-mclibs]].
- MCAgents and MCEconomy are optional; see [[host-bridges]]. MCIdentity is not used at all.
- All pass data is keyed by `(account_type, account_uuid)`; see [[account-model]].
- Player work goes through the MCLibs `PlatformScheduler` that `MCPassLifecycle` creates and passes on. Never call the Bukkit scheduler directly (Folia). Messages sent from a storage callback go through `Replies`.
- A storage call that did not work fails its future; it never answers "empty" or "saved". Every caller reports the failure, in `bukkit` with `Replies.reportFailure`. A backend's `shutdown` waits up to ten seconds, or the central timeout, for the work already asked for.
- Only `platforms:engine` produces a distributed jar.

## Related

- [[gradle-build|Gradle Build]]: how the modules are built and tested.
- [[plugin-descriptors|Plugin Descriptors]]: the `plugin.yml` and `config.yml`.
