---
name: Host Bridges
description: How MCPass binds the optional MCAgents and MCEconomy plugins by reflection, and how each degrades when absent.
tags:
  - agents/domain
  - area/bukkit
related:
  - "[Add an AI Tool](../skills/add-ai-tool/SKILL.md)"
  - "[[0003-bind-optional-hosts-by-reflection]]"
source-paths:
  - bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/agents/
  - bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/
  - tools/
  - common/src/main/java/io/github/mcbelith/mcpass/common/level/
updated: 2026-12-04
---

# Host Bridges

MCAgents and MCEconomy are optional. Both appear only under `softdepend:` in
every `plugin.yml` (with MCMultiverse and MCRealm), and neither is a build
dependency. Each is bound through its own plugin classloader.

## MCAgents

* `tools` defines the AI tools in pure Java. `bukkit/agents/MCAgentsBridge`
  registers them reflectively and `BukkitPassToolPort` gives them live data.
* Every tool has a permission node `mcpass.tool.<tool name>`, all default `true`
  under `mcpass.tool.*`. A new tool needs its node in all four `plugin.yml` files ([[plugin-descriptors#^four-descriptors]]).

## MCEconomy

* `bukkit/economy/MCEconomyBridge` implements `PassEconomy` by resolving
  `io.github.mcclauneck.mceconomy.common.MCEconomyProvider` and its models by
  reflection.
* An unbound or disabled MCEconomy reads as unavailable (`PassEconomy.NONE`); a
  failed call fails only that payment and is logged once.
* Levels are bought in a per-pass currency through `PassLevelService`. A
  currency in `PassCurrencies.RESERVED` (`coin`, `copper`, `silver`, `gold`,
  `credit`) is never sold.
