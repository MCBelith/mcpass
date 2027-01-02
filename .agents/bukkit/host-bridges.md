---
name: Host Bridges
description: How MCPass reaches the optional MCAgents and MCEconomy plugins, and how each degrades when absent.
tags:
  - agents/domain
  - area/bukkit
related:
  - "[Add an AI Tool](../skills/add-ai-tool/SKILL.md)"
  - "[[0006-shared-code-from-mclibs]]"
  - "[[0007-compile-against-mceconomy]]"
source-paths:
  - bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/agents/
  - bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/
  - tools/
  - common/src/main/java/io/github/mcbelith/mcpass/common/level/
updated: 2026-12-24
---

# Host Bridges

Items of other plugins, such as `mcbackpack:backpack_27`, come from `PluginItemLookup` of MCLibs in `WantedItems`. MCPass knows no plugin by name there, and refuses an item its plugin calls unique.

MCAgents and MCEconomy are optional. Both appear only under `softdepend:` in
`plugin.yml` (with MCMultiverse and MCRealm).

## MCAgents

* `tools` defines the AI tools on the `AgentTool` contract of MCLibs.
  `MCPassLifecycle` registers them through the MCLibs `AgentServices`, which finds
  the service a running MCAgents provides, and `BukkitPassToolPort` gives them
  live data. Without MCAgents no tool is registered.
* Every tool has a permission node `mcpass.tool.<tool name>` in `plugin.yml`. A
  node of a tool every player may use defaults to `true` under `mcpass.tool.*`;
  an operator tool defaults to `op` and is not a child.
* `commands/PassOrders` makes the changes both the commands and the tools offer.
  Giving a pass or points is also a reward (`AgentTool.REWARD_CATEGORY`).

## MCEconomy

* `bukkit/economy/MCEconomyBridge` implements `PassEconomy` with the
  `MCEconomyProvider` that MCEconomy 3.0.0 and newer registers with Bukkit's
  services manager. It compiles against `mceconomy-common` as `compileOnly`.
* The bridge touches an MCEconomy class only after it finds the plugin enabled.
  Keep it that way, or MCPass stops loading without MCEconomy.
* A missing, disabled or older MCEconomy reads as unavailable; the older one is
  logged once. A failed call fails only that payment.
* Levels are bought in a per-pass currency through `MCPassProvider.buyNextLevel`, which calls `PassLevelService`: one
  purchase at a time per account, the level claimed first, given back when the
  payment fails or the storage does not answer the claim (three tries). A payment is
  never repeated: a transaction UUID does not stop a second `removeBalance`. An `IllegalStateException` without a cause means a short wallet;
  any other failure is logged. `MCPassLifecycle` closes the service before the
  storage, so a running purchase ends first. A
  currency in `PassCurrencies.RESERVED` (`coin`, `copper`, `silver`, `gold`,
  `credit`) is never sold.
