---
name: 0007 Compile Against MCEconomy
description: MCEconomy stays optional at runtime, but the payment bridge compiles against its published library instead of using reflection.
tags:
  - agents/decision
date: 2026-12-22
status: accepted
related:
  - "[[host-bridges]]"
---

# 0007 Compile Against MCEconomy

## Context

The payment bridge resolved MCEconomy's classes and methods by reflection, because MCEconomy published no library when it was written. Since 3.0.0 MCEconomy publishes `mceconomy-common` and registers its `MCEconomyProvider` with Bukkit's services manager.

## Decision

`bukkit` compiles against `io.github.mcclauneck:mceconomy-common` as `compileOnly`, and `MCEconomyBridge` loads the provider from the services manager after it finds the plugin enabled. MCEconomy stays under `softdepend`. With [[0006-shared-code-from-mclibs]] this supersedes [[0003-bind-optional-hosts-by-reflection]].

## Consequences

- The bridge is a third of its former size and has unit tests, and a changed method fails the build.
- Pass levels need MCEconomy 3.0.0 or newer. An older one is reported once and reads as unavailable.
- A build reads the packages of `MCClauneck/mceconomy` too.

## Evidence

- `bukkit/build.gradle`, `bukkit/src/main/java/io/github/mcbelith/mcpass/bukkit/economy/MCEconomyBridge.java`, `bukkit/src/test/java/io/github/mcbelith/mcpass/bukkit/economy/MCEconomyBridgeTest.java`
