---
name: Host Bridges
description: How MCPass reaches the optional MCAgents and MCEconomy plugins, and how each degrades when absent.
tags:
  - agents/domain
  - area/bukkit
related:
  - "[Add an AI Tool](../skills/add-ai-tool/SKILL.md)"
  - "[[0006-shared-code-from-mclibs]]"
source-paths:
  - bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/agents/
  - bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/
  - tools/
  - common/src/main/java/io/github/mcbelith/mcpass/common/level/
updated: 2026-12-22
---

# Host Bridges

MCAgents and MCEconomy are optional. Both appear only under `softdepend:` in
`plugin.yml` (with MCMultiverse and MCRealm).

## MCAgents

* `tools` defines the AI tools on the `AgentTool` contract of MCLibs.
  `MCPassPlugin` registers them through the MCLibs `AgentServices`, which finds
  the service a running MCAgents provides, and `BukkitPassToolPort` gives them
  live data. Without MCAgents no tool is registered.
* Every tool has a permission node `mcpass.tool.<tool name>`, all default `true`
  under `mcpass.tool.*`. A new tool needs its node in `plugin.yml`.

## MCEconomy

* `bukkit/economy/MCEconomyBridge` implements `PassEconomy` by resolving
  `io.github.mcclauneck.mceconomy.common.MCEconomyProvider` and its models by
  reflection.
* An unbound or disabled MCEconomy reads as unavailable (`PassEconomy.NONE`); a
  failed call fails only that payment and is logged once.
* Levels are bought in a per-pass currency through `PassLevelService`. A
  currency in `PassCurrencies.RESERVED` (`coin`, `copper`, `silver`, `gold`,
  `credit`) is never sold.
