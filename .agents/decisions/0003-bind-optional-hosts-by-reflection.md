---
name: 0003 Bind Optional Host Plugins by Reflection
description: MCAgents and MCEconomy are soft dependencies reached only by reflection through their plugin classloaders, never at build time.
tags:
  - agents/decision
date: 2026-11-08
status: superseded
related:
  - "[[host-bridges]]"
---

# 0003 Bind Optional Host Plugins by Reflection

> [!note] Superseded
> [[0006-shared-code-from-mclibs]] replaces this decision for MCAgents, and [[0007-compile-against-mceconomy]] for MCEconomy.

## Context

MCPass must run without MCAgents or MCEconomy installed, and their packages are not on this build's classpath.

## Decision

Both are listed only under `softdepend:`. `bukkit/agents/MCAgentsBridge` (since 0.6.0) and `bukkit/economy/MCEconomyBridge` (since 0.8.0) bind them by reflection; the pure-Java `tools` module and the `PassEconomy` port keep `common` free of host types.

## Consequences

- An absent or disabled host degrades to "unavailable" instead of failing the plugin.
- Signature changes in a host are found at runtime, not at compile time.

## Evidence

- `bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/agents/`, `bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/`
- [[2026-11-08-mcpass-modernize]] (task 5), [[2026-11-13-pass-levels]] (decisions table)
