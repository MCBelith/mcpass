---
name: 2026-11-13 Pass Levels
description: Task record for pass levels bought with a per-pass MCEconomy currency, the /pass alias, and the reserved base-currency check; closes with release 0.8.0.
tags:
  - agents/history
  - area/release
date: 2026-11-13
---

# 2026-11-13 Pass Levels

**Status:** done

*Opened on project version 0.7.0; closed on 0.8.0.*

## Goal

A server sells pass levels for a currency, and each pass picks its own MCEconomy currency:
several passes may share one, or each may have its own. The server's own money (coin,
copper, silver, gold) and the top-up currency credit are never used for it. Players reach
the commands as `/pass` as well as `/mcpass`.

## Already done (not redone)

* Many passes per account with one active at a time: `setActivePass` deactivates the others
  in one transaction (since 0.5.x).

## Objective

* A pass definition carries `currency`, `level_cost` and `max_level`; an owned pass carries
  `level`, starting at 0. Every backend stores them and migrates older tables in place.
* `PassCurrencies.RESERVED` (coin, copper, silver, gold, credit) is refused as a pass
  currency, when it is set and when a level is bought.
* `/mcpass unlock` buys the next level of the active pass through MCEconomy; the level is
  claimed with a compare-and-set first and given back when the payment fails, so a double
  click never charges twice.
* `/mcpass currency <passId> <currency> <costPerLevel> <maxLevel>` and
  `/mcpass currency <passId> none` (`mcpass.admin`).
* `/mcpass level` shows the active pass's level, its cap, and the next level's price.
* `pass` is an alias of `mcpass` in all four `plugin.yml`.
* The read-only AI tools report level, currency and cost; their nodes are unchanged.
* `./gradlew build` passes; Publish and Release are green on 0.8.0.

## Decisions taken while the owner was away

| Question | Choice |
|---|---|
| MCEconomy access | Reflection through the MCEconomy plugin's classloader (as Market does), `softdepend: [MCEconomy]`. Its packages live in another org's registry. |
| Level price | One flat `level_cost` per level, per pass. `max_level` 0 means the pass sells no levels. |
| Pass without a currency | Sells no levels; `/mcpass unlock` says so. |
| Log reference on MCEconomy | `SPEND`, reference type `mcpass_level`, reference id `{passId}:{level}`. |
| Version | `0.8.0`: new API members are default methods, nothing breaks. |

## Tasks

| # | Title | Branch | PR |
|---|---|---|---|
| 1 | Record the plan | `plan/pass-levels` | #17 |
| 2 | Levels and currency in the API and every backend | `feat/pass-level-storage` | #18 |
| 3 | MCEconomy bridge, `/pass` alias, commands, tools, docs | `feat/pass-level-unlock` | #19 |
| 4 | Release 0.8.0 | `release/0.8.0` | #20 |

## Progress

### Task 1 — plan/pass-levels

Record opened. Nothing built yet.

### Task 2 — feat/pass-level-storage

* API: `MCPass#getLevel`, `MCPassDefinition#getCurrency/getLevelCost/getMaxLevel/sellsLevels`,
  `PassCurrencies` (`RESERVED`, `isReserved`, `isAllowed`, `normalize`),
  `IMCPassDB#savePassCurrency/compareAndSetLevel`, `PassProvider#compareAndSetLevel`. All new
  interface members are default methods.
* `MCPassProvider#savePassCurrency` refuses reserved or malformed codes and a price or cap
  below 1.
* SQL backends add the four columns in place when missing; MongoDB reads a missing `level`
  as 0; the central client gains `PUT /v1/definitions/{id}/currency` and
  `POST .../passes/{id}/level`.
* `wiki/system.md` and `wiki/api.md` describe the columns and the API.
* Next task depends on: `compareAndSetLevel` to claim a level before charging.

### Task 3 — feat/pass-level-unlock

* `common/level`: `PassEconomy` port, `LevelPurchase` outcome, `PassLevelService`
  (describe, buy: claim with compare-and-set, pay, give back on failure; reserved
  currencies never charged).
* `bukkit/economy/MCEconomyBridge`: reflective `getProvider`/`getCurrency`/`removeBalance`
  (`SPEND`), bound lazily the first time MCEconomy is found enabled.
* `/mcpass level`, `/mcpass unlock`, `/mcpass currency ...` (`mcpass.admin`), tab completion,
  help; `aliases: [pass]` and `softdepend` MCEconomy in all four `plugin.yml`.
* Tools report level and level prices; nodes unchanged.
* `wiki/levels.md` added; README, `wiki/requirements.md`, `wiki/ai-tools.md`,
  `wiki/editor.md`, `wiki/system.md`, `INDEX.md` updated.
* Not done: MCEconomy's transaction/wallet events are not fired for level payments
  (MCEconomy's `removeBalance` is called directly); no live server test (the sandbox
  blocks accepting the Minecraft EULA).

### Task 4 — release/0.8.0

`project-version` 0.8.0, `wiki/logs/0/8/0/CHANGELOG.md`, `INDEX.md` rows, record closed.
