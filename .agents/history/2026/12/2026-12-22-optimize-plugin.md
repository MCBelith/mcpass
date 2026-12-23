---
name: 2026-12-22 Optimize Plugin
description: Task record for building MCPass with build-logic 0.3.0 from one platform module, taking shared code from MCLibs, splitting the large classes, and fixing lost writes and level purchases; closes with release 0.11.0.
tags:
  - agents/history
  - area/build
date: 2026-12-22
---

# Optimize Plugin

**Status:** done

## Goal

Less code to maintain with the same behaviour: the build comes from the convention plugin, one platform module is left, code other MCEngine family plugins also carry comes from the MCLibs plugin, and every class has one responsibility.

## Tasks

| # | Title | Branch | Scope |
|---|---|---|---|
| 1 | Build with the convention plugin only | `build/convention-plugin` | Gradle files, `platforms/` |
| 2 | Use MCLibs for shared code, remove dead code and split large classes | `refactor/single-responsibility` | every module, `plugin.yml` |
| 3 | Report failed storage calls and never lose a write | `fix/storage-failures` | `common`, `bukkit` |
| 4 | Never take money without a level, nor give a level without money | `fix/level-purchase` | `common`, `bukkit` |
| 5 | Release 0.11.0 | `release/0.11.0` | version, changelog, human docs |

## Progress

### Task 1: build/convention-plugin

- `io.github.mcengine.build-logic` 0.3.0 comes from the Gradle Plugin Portal and supplies what `api`, `bukkit` and `platforms/engine` configured before; those build files are gone, with the unused version catalog.
- `platforms/spigotmc`, `platforms/papermc` and `platforms/foliamc` are gone. Only the engine jar was ever shipped. `FoliaPlatformScheduler` moved to `platforms/engine`.
- `./gradlew build` passes, and the engine jar holds the same `plugin.yml`, `config.yml`, resources and classes as before apart from the removed entry points.
- `.agents/build/gradle-build.md` and the `build-and-test` skill were linked but never committed, because `.gitignore` ignores every `build/` folder. They now exist as [[gradle-build]] and [Build and Test](../../../skills/build-and-test/SKILL.md).

### Task 2: refactor/single-responsibility

- The account key, the `accounts` statements, the agent contract, the central HTTP client, head textures and the scheduler come from MCLibs ([[0006-shared-code-from-mclibs]]). The copies, `AccountResolver`, the reflective MCAgents bridge and the per-server entry points are gone; `MCPassPlugin` is the entry point on every server.
- Removed: the in-place upgrade of tables written before 0.8.0 (`SqlDialect` now creates the level columns), the active-pass memory cache nothing read, and the "still starting up" replies no code path could reach.
- Split: the SQL backends into `SqlRunner`, `SqlDialect` and `AbstractSqlDB`; the editor service into `PassSelectionMenu`, `PassItemEditor` and `PassDefinitionActions`; the command into a router and two groups; storage start-up out of the plugin class.
- `MCEconomyBridge` compiles against `mceconomy-common` 3.0.0 and finds the provider through the services manager ([[0007-compile-against-mceconomy]]).

### Task 3: fix/storage-failures

Each fix has a test that failed before it.

- A storage call that did not work now fails its future. Before, MongoDB and the central server reported a lost item page (and the central server a lost pass) as saved, and every failed read looked like "nothing there", so the editor opened a stored page as empty and Save overwrote it. Every command and menu now tells the sender.
- An item page that cannot be written or read is refused instead of taken for an empty one.
- Closing the storage waits for the writes already asked for. MongoDB closed its client while they were running.
- Right-clicking a pass head in the air activates the pass: the listener skipped it because Bukkit reports that click as cancelled.
- A pass head that does not fit the inventory drops at the player's feet instead of vanishing.
- Pass ids and subcommands are lower-cased the same way whatever language the server runs in.

### Task 4: fix/level-purchase

Each fix has a test that failed before it.

- One purchase runs at a time per account. Before, a second purchase could build on a level the first had claimed but not paid; when the first payment then failed, the player kept both levels for one price.
- A purchase that failed because storage or MCEconomy did not work says so. Before, the player read "You need 0  for the next level", and the cause of a failed payment was not logged.
- Disabling the plugin waits up to ten seconds for running purchases before the storage closes, so none ends with a level or a payment only.

### Task 5: release/0.11.0

- Version 0.11.0, its changelog, and the human docs for MCLibs, the published `tools` library, failing storage calls and the new class layout.
- Not run on a live server; see [[known-issues#^no-live-server-test]].
