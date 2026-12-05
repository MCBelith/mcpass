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
updated: 2026-12-04
---

# Module Layout

MCPass is a pass plugin for SpigotMC, PaperMC and Folia, shipped as one universal jar (`MCPass-{version}.jar`). All Java packages sit under `io.github.mcbelith.mcpass`.

## Structure

`settings.gradle` (`rootProject.name = 'mcpass'`) includes these modules:

| Module | What it holds | Published |
|---|---|---|
| `api` | Contracts and models: `PassProvider`, `api/model` (`MCPass`, `MCPassDefinition`, `Account`, `PassCurrencies`), `api/db/IMCPassDB`. | Yes, `mcpass-api` |
| `common` | `MCPassProvider` (facade and RAM active-pass cache), `MCPassManager` (backend factory), `account/`, `level/`, `cache/PassPageMemory`, `db/` backends, `central/MCPassCentralServer`, `resources/schema/accounts/`. | Yes, `mcpass-common` |
| `tools` | MCAgents AI tools (`PassTools`, `PluginTool`, `MCAgentsToolAdapter`, `PassToolPort`). `compileOnly` on `api`. | Yes, `mcpass-tools` |
| `bukkit` | `AbstractMCPassPlugin`, `commands/`, `tabcompleter/`, `gui/`, `listeners/`, `scheduler/`, `agents/` (MCAgents bridge), `economy/` (MCEconomy bridge), `util/` (head items, `InventorySerialization`). | Yes, `mcpass-bukkit` |
| `platforms:spigotmc`, `platforms:papermc`, `platforms:foliamc` | Thin entry points with their own `plugin.yml` and `config.yml`. Folia adds `FoliaPlatformScheduler`. | No |
| `platforms:engine` | `MCPassEnginePlugin`, which detects the server and installs the matching scheduler. Shades every module into the one jar. | No |

Other root paths: `DESIGN.md` (human design-system reference, "Silver Glass"), `.devcontainer/` (Java 25 dev container), `.github/workflows/` (see [[release-workflows]]), `wiki/` (human docs, see [[wiki-sync-rules]]).

## Rules and Invariants

- `api`, `common` and `tools` are pure Java. Never import a Bukkit, platform, MCEconomy or MCAgents type there. Platform code lives only in `bukkit` and `platforms:*`. ^module-boundaries
- MCAgents and MCEconomy are reached only through the reflective bridges in `bukkit`; see [[host-bridges]]. MCIdentity is not used at all.
- All pass data is keyed by `(account_type, account_uuid)` through `AccountResolver`; see [[account-model]].
- World and player work goes through `PlatformScheduler` from the `Schedulers` registry. Never call the Bukkit scheduler directly (Folia).
- Only `platforms:engine` produces a distributed jar, with one `plugin.yml`. The platform modules declare `api`, `common` and `bukkit` as `compileOnly` so the engine shades them once.

## Related

- [[gradle-build|Gradle Build]]: how the modules are built and tested.
- [[plugin-descriptors|Plugin Descriptors]]: the per-platform `plugin.yml` and `config.yml`.
