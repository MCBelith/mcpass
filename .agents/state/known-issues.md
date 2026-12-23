---
name: Known Issues
description: Known bugs, limitations, and technical debt currently present in the MCPass repository.
tags:
  - agents/state
updated: 2026-12-22
---

# Known Issues

## Level Payments Fire No MCEconomy Events ^no-economy-events

- **Where:** `bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/MCEconomyBridge.java`
- **Symptom:** a level purchase calls MCEconomy's `removeBalance` directly by reflection, so MCEconomy's transaction and wallet events are not fired for it.
- **Workaround:** none.
- **Evidence:** [[2026-11-13-pass-levels]] (task 3, "Not done").

## No Live Server Test ^no-live-server-test

- **Where:** `bukkit/`, `platforms/engine/`
- **Symptom:** the plugin is covered only by unit tests in `common` and `tools`; `bukkit` and the platform module have no tests and no recorded run on a live server.
- **Workaround:** none.
- **Evidence:** [[2026-11-13-pass-levels]]; [[gradle-build#Tests]].
