---
name: Known Issues
description: Known bugs, limitations, and technical debt currently present in the MCPass repository.
tags:
  - agents/state
updated: 2026-12-25
---

# Known Issues

## Level Payments Fire No MCEconomy Events ^no-economy-events

- **Where:** `bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/MCEconomyBridge.java`
- **Symptom:** a level purchase calls MCEconomy's `removeBalance` directly, so MCEconomy's transaction and wallet events are not fired for it.
- **Workaround:** none.
- **Evidence:** [[2026-11-13-pass-levels]] (task 3, "Not done").

## No Live Server Test ^no-live-server-test

- **Where:** `bukkit/`
- **Symptom:** the plugin is covered only by unit tests; MySQL, PostgreSQL, MongoDB and the central server are not tested against a real one, and there is no recorded run on a live server.
- **Workaround:** none.
- **Evidence:** [[2026-11-13-pass-levels]]; [[gradle-build#Tests]].

## Purchases Race Across Servers ^cross-server-purchases

- **Where:** `common/src/main/java/io/github/mcbelith/mcpass/common/level/PassLevelService.java`
- **Symptom:** one purchase runs at a time per account on one server only. An account buying on two servers at the same moment can keep a level when the first of the two payments fails, and the server logs that the level could not be set back.
- **Workaround:** none; a player is normally on one server at a time.
- **Evidence:** [[2026-12-22-optimize-plugin]] (task 4).

## A Pass Called active Cannot Be Read From the Central Server ^central-active-id

- **Where:** `common/src/main/java/io/github/mcbelith/mcpass/common/central/MCPassCentralServer.java`
- **Symptom:** `passes/active` is the route of the active pass, so a pass whose id is `active` cannot be reached with `database.type: central`.
- **Workaround:** give the pass another id.
- **Evidence:** [[0009-central-routes-under-api-mcpass]].

## MySQL Item Pages Are Limited to 64 KB ^mysql-page-size

- **Where:** `common/src/main/java/io/github/mcbelith/mcpass/common/db/SqlDialect.java`
- **Symptom:** `mcpass_items.contents` is a `TEXT` column, so MySQL refuses a page of items larger than 64 KB. The operator is told that the page could not be saved.
- **Workaround:** spread the items over more pages.
- **Evidence:** [[2026-12-22-optimize-plugin]].

## A Payment Without an Answer Can Be Lost ^lost-payment-answer

- **Where:** `common/src/main/java/io/github/mcbelith/mcpass/common/level/PassLevelService.java`
- **Symptom:** when MCEconomy takes the money but reports a failure, MCPass sets the level back and the money is gone. MCEconomy newer than 3.4.0 looks its receipt up before it reports a failure, so there it is rare.
- **Workaround:** the server log names the account and the level; give the money back by hand. MCPass does not repeat the payment, because MCEconomy would take it twice.
- **Evidence:** [[2026-12-25-security-audit]].

## A Head From give Works for Everybody ^bearer-heads

- **Where:** `bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/util/PassHeadItem.java`
- **Symptom:** a head from `/mcpass give`, or from `/mcpass get` with `mcpass.get.any`, gives the pass to each player who right-clicks it, and is not used up. A player can hand it on.
- **Workaround:** give a paid pass with `MCPassProvider.createPass` from the shop plugin; the player then gets a bound head with `/mcpass get`.
- **Evidence:** [[2026-12-25-security-audit]].
