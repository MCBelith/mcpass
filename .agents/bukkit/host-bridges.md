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

MCAgents and MCEconomy are optional. Both appear only under `softdepend:` in
`plugin.yml` (with MCMultiverse and MCRealm).

## MCAgents

* `tools` defines the AI tools on the `AgentTool` contract of MCLibs.
  `MCPassLifecycle` registers them through the MCLibs `AgentServices`, which finds
  the service a running MCAgents provides, and `BukkitPassToolPort` gives them
  live data. Without MCAgents no tool is registered.
* Every tool has a permission node `mcpass.tool.<tool name>`, all default `true`
  under `mcpass.tool.*`. A new tool needs its node in `plugin.yml`.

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
