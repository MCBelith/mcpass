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
updated: 2027-01-02
---

# Module Layout

MCPass is a pass plugin for SpigotMC, PaperMC and Folia, shipped as one universal jar (`MCPass-{version}.jar`). All Java packages sit under `io.github.mcbelith.mcpass`.

## Structure

`settings.gradle` (`rootProject.name = 'mcpass'`) includes these modules:

| Module | What it holds | Published |
|---|---|---|
| `api` | Contracts and models: `api/model` (`MCPass`, `MCPassDefinition`, `PassCurrencies`, `PassSeason`, `RewardSlot`), `api/db/IMCPassDB` and `PassRewardStore`. | Yes, `mcpass-api` |
| `common` | `MCPassProvider` (the whole API, see [[0008-one-api-file]]), `PassCodes`, `PassActivation`, `PassCurrencySaver`, `MCPassManager` (backend factory), `PassServices` (builds what the provider calls), `level/`, `reward/` (costs, tasks, unlocking, see [[0012-rewards-with-costs]]), `cache/PassPageMemory`, `db/` (`SqlRunner` runs JDBC work, `SqlDialect` holds each server's statements, `AbstractSqlDB`, `MongoDB`), `central/MCPassCentralServer`. | Yes, `mcpass-common` |
| `tools` | MCAgents AI tools: `PassTools`, the base class `PassTool`, `PassToolPort`, `PassRewardTools`, `PassRewardPort`. `compileOnly` on `api`. | Yes, `mcpass-tools` |
| `bukkit` | `MCPassLifecycle`, which the plugin class starts on every server; `storage/StorageBootstrap`, `commands/`, `tabcompleter/`, `gui/`, `listeners/`, `agents/`, `economy/`, `reward/` (items, events and what commands and tools do with rewards), `util/`. Holds `plugin.yml`, and builds the server jar. | Yes, `mcpass-bukkit` |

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
- Only `bukkit` produces a distributed jar.

## Related

- [[gradle-build|Gradle Build]]: how the modules are built and tested.
- [[plugin-descriptors|Plugin Descriptors]]: the `plugin.yml` and the setting defaults.
